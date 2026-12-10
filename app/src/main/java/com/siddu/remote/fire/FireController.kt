package com.siddu.remote.fire

import com.siddu.remote.data.FireSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger

data class FireEvent(val seq: Long, val result: FireResult)

/**
 * Sends keys and app launches to the Fire TV over ADB. Shared by the app and the Fire TV widget.
 * Every call runs on [executor] (one background thread) so commands stay in tap order and the main
 * thread never touches the network. Held repeat keys are dropped when the queue is already backed up.
 */
class FireController(
    private val shell: FireShell,
    private val settings: FireSettings,
    private val executor: Executor,
    private val lightning: LightningApi = LightningApi.None,
    lightningExecutor: Executor = executor,
) {
    /** One serial queue. Official-API keys and ADB work use separate lanes so slow ADB never delays a key press. */
    private class Lane(val executor: Executor) {
        val pending = AtomicInteger(0)
    }

    private val adbLane = Lane(executor)
    private val lightningLane = Lane(lightningExecutor)
    @Volatile private var lastAdbFailure = 0L
    @Volatile private var lastFastCheck = 0L
    private val lock = Any()
    private var seq = 0L

    private val _events = MutableStateFlow<FireEvent?>(null)
    val events: StateFlow<FireEvent?> = _events.asStateFlow()

    fun press(button: FireButton, onResult: (FireResult) -> Unit = {}) {
        val lane = if (viaLightning(button)) lightningLane else adbLane
        if (button.repeatable && lane.pending.get() >= MAX_QUEUED_REPEATS) {
            safeCall(onResult, FireResult.Dropped)
            return
        }
        submit(onResult, lane) { endpoint -> sendKey(endpoint, button) }
    }

    private fun viaLightning(button: FireButton): Boolean =
        settings.token() != null && FireLightning.commandFor(button) != null

    fun launch(packageName: String, label: String, onResult: (FireResult) -> Unit = {}) {
        val lane = if (settings.token() != null) lightningLane else adbLane
        submit(onResult, lane) { endpoint -> launchApp(endpoint, packageName, label) }
    }

    /** Runs a harmless command to prove the connection (and ADB authorization) works. */
    fun testConnection(onResult: (FireResult) -> Unit) {
        submit(onResult) { endpoint ->
            when (val outcome = shell.run(endpoint, "echo $PING")) {
                is ShellOutcome.Error -> outcome.result
                is ShellOutcome.Ok ->
                    if (outcome.output.contains(PING)) {
                        FireResult.Done("Connected to Fire TV at $endpoint")
                    } else {
                        FireResult.Failed("Fire TV answered unexpectedly: ${outcome.output.trim()}")
                    }
            }
        }
    }

    /** Looks for an input device that accepts fast `sendevent` keys and turns fast mode on if one is found. */
    fun enableFast(onResult: (FireResult) -> Unit) {
        submit(onResult) { endpoint ->
            when (val outcome = shell.run(endpoint, "getevent -p")) {
                is ShellOutcome.Error -> outcome.result
                is ShellOutcome.Ok -> {
                    val profile = FireFast.pick(FireFast.parseDevices(outcome.output))
                    if (profile == null) {
                        FireResult.Failed("Fast mode isn't available on this Fire TV. Standard mode stays on.")
                    } else {
                        settings.setFast(profile)
                        FireResult.Done("Fast mode on. Try the buttons; if any misbehave, turn it off.")
                    }
                }
            }
        }
    }

    /** Types [text] into the focused field on the TV (printable ASCII only). Runs in order, not in the background. */
    fun typeText(text: String, onResult: (FireResult) -> Unit = {}) {
        val command = FireText.textCommand(text) ?: return
        submit(onResult) { endpoint -> runTyping(endpoint, command, "Typed") }
    }

    fun backspace(count: Int, onResult: (FireResult) -> Unit = {}) {
        val command = FireText.backspaceCommand(count) ?: return
        submit(onResult) { endpoint -> runTyping(endpoint, command, "Deleted") }
    }

    fun enter(onResult: (FireResult) -> Unit = {}) {
        submit(onResult) { endpoint -> runTyping(endpoint, FireText.enterCommand(), "Sent Enter") }
    }

    private fun runTyping(endpoint: FireEndpoint, command: String, done: String): FireResult =
        when (val outcome = shell.run(endpoint, command)) {
            is ShellOutcome.Error -> outcome.result
            is ShellOutcome.Ok ->
                if (outcome.exitCode == 0) FireResult.Done(done) else FireResult.Failed("Typing failed: ${outcome.output.trim()}")
        }

    /**
     * Asks the Fire TV whether its on-screen keyboard is showing. [onResult] gets null when the check
     * was skipped (commands are queued, no address) or could not tell. Never publishes status events.
     */
    fun keyboardShown(onResult: (Boolean?) -> Unit) {
        val endpoint = FireEndpoint.parse(settings.endpoint())
        val adbDown = System.currentTimeMillis() - lastAdbFailure < ADB_RETRY_MS
        if (endpoint == null || adbDown || adbLane.pending.get() > 0) {
            safeBool(onResult, null)
            return
        }
        adbLane.pending.incrementAndGet()
        try {
            adbLane.executor.execute {
                val answer: Boolean? = try {
                    when (val outcome = shell.run(endpoint, "dumpsys input_method | grep -iE 'mInputShown|InputViewShown'")) {
                        is ShellOutcome.Ok -> outcome.output.let { out ->
                            when {
                                out.contains("InputShown=true", true) || out.contains("InputViewShown=true", true) -> true
                                out.contains("InputShown=false", true) || out.contains("InputViewShown=false", true) -> false
                                else -> null
                            }
                        }
                        is ShellOutcome.Error -> {
                            if (outcome.result is FireResult.Unreachable) lastAdbFailure = System.currentTimeMillis()
                            null
                        }
                    }
                } catch (_: Throwable) {
                    null
                } finally {
                    adbLane.pending.decrementAndGet()
                }
                safeBool(onResult, answer)
            }
        } catch (_: RejectedExecutionException) {
            adbLane.pending.decrementAndGet()
            safeBool(onResult, null)
        }
    }

    private fun safeBool(onResult: (Boolean?) -> Unit, value: Boolean?) {
        try {
            onResult(value)
        } catch (_: Throwable) {
            // Callback errors must not break the command thread.
        }
    }

    fun disableFast() = settings.setFast(null)

    fun isFastOn(): Boolean = settings.fast() != null

    /** Lists every package installed on the Fire TV. [onResult] is always called once. */
    fun listApps(onResult: (AppListResult) -> Unit) {
        adbLane.pending.incrementAndGet()
        val task = Runnable {
            val result: AppListResult = try {
                val endpoint = FireEndpoint.parse(settings.endpoint())
                if (endpoint == null) {
                    AppListResult.Error(FireResult.NotConfigured.userMessage())
                } else {
                    when (val outcome = shell.run(endpoint, "pm list packages")) {
                        is ShellOutcome.Error -> AppListResult.Error(outcome.result.userMessage())
                        is ShellOutcome.Ok -> AppListResult.Apps(parsePackages(outcome.output))
                    }
                }
            } catch (t: Throwable) {
                AppListResult.Error(t.message ?: t.javaClass.simpleName)
            } finally {
                adbLane.pending.decrementAndGet()
            }
            try {
                onResult(result)
            } catch (_: Throwable) {
                // Callback errors must not break the command thread.
            }
        }
        try {
            adbLane.executor.execute(task)
        } catch (e: RejectedExecutionException) {
            adbLane.pending.decrementAndGet()
            onResult(AppListResult.Error("Fire TV connection busy"))
        }
    }

    private fun submit(onResult: (FireResult) -> Unit, lane: Lane = adbLane, work: (FireEndpoint) -> FireResult) {
        lane.pending.incrementAndGet()
        val task = Runnable {
            val result: FireResult = try {
                val endpoint = FireEndpoint.parse(settings.endpoint())
                if (endpoint == null) FireResult.NotConfigured else work(endpoint)
            } catch (t: Throwable) {
                FireResult.Failed(t.message ?: t.javaClass.simpleName)
            } finally {
                lane.pending.decrementAndGet()
            }
            if (result is FireResult.Unreachable && lane === adbLane) lastAdbFailure = System.currentTimeMillis()
            publish(result)
            safeCall(onResult, result)
        }
        try {
            lane.executor.execute(task)
        } catch (e: RejectedExecutionException) {
            lane.pending.decrementAndGet()
            val result = FireResult.Failed("Fire TV connection busy")
            publish(result)
            safeCall(onResult, result)
        }
    }

    /** Keeps the secure connection to the Fire TV open so the next key press needs no new handshake. */
    fun warmUp() {
        val token = settings.token() ?: return
        val endpoint = FireEndpoint.parse(settings.endpoint()) ?: return
        if (lightningLane.pending.get() > 0) return
        lightningLane.pending.incrementAndGet()
        try {
            lightningLane.executor.execute {
                try {
                    lightning.warm(endpoint.host, token)
                } catch (_: Throwable) {
                    // Warming is best effort.
                } finally {
                    lightningLane.pending.decrementAndGet()
                }
            }
        } catch (_: RejectedExecutionException) {
            lightningLane.pending.decrementAndGet()
        }
    }

    fun isPairedNow(): Boolean = settings.token() != null

    private fun publish(result: FireResult) {
        if (result is FireResult.Dropped) return
        synchronized(lock) {
            seq += 1
            _events.value = FireEvent(seq, result)
        }
    }

    private fun safeCall(onResult: (FireResult) -> Unit, result: FireResult) {
        try {
            onResult(result)
        } catch (_: Throwable) {
            // Callback errors must not break the command thread.
        }
    }

    companion object {
        /** Up to this many repeat presses may wait in the queue; further ones are dropped. */
        private const val FAST_CHECK_MS = 60_000L
        private const val ADB_RETRY_MS = 60_000L
        private const val WAKE_WAIT_MS = 800L
        const val MAX_QUEUED_REPEATS = 3
        private const val PING = "siddu-remote-ok"
        private val LAUNCH_CATEGORIES = listOf("android.intent.category.LAUNCHER", "android.intent.category.LEANBACK_LAUNCHER")

        fun parsePackages(output: String): List<String> = output.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }
            .filter { FireApps.isValidPackage(it) }
            .distinct()
            .sorted()
            .toList()
    }
}
