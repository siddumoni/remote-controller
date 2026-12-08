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
) {
    private val pending = AtomicInteger(0)
    private val lock = Any()
    private var seq = 0L

    private val _events = MutableStateFlow<FireEvent?>(null)
    val events: StateFlow<FireEvent?> = _events.asStateFlow()

    fun press(button: FireButton, onResult: (FireResult) -> Unit = {}) {
        if (button.repeatable && pending.get() >= MAX_QUEUED_REPEATS) {
            safeCall(onResult, FireResult.Dropped)
            return
        }
        submit(onResult) { endpoint -> sendKey(endpoint, button) }
    }

    fun launch(packageName: String, label: String, onResult: (FireResult) -> Unit = {}) {
        submit(onResult) { endpoint -> launchApp(endpoint, packageName, label) }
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

    fun disableFast() = settings.setFast(null)

    fun isFastOn(): Boolean = settings.fast() != null

    /** Lists every package installed on the Fire TV. [onResult] is always called once. */
    fun listApps(onResult: (AppListResult) -> Unit) {
        pending.incrementAndGet()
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
                pending.decrementAndGet()
            }
            try {
                onResult(result)
            } catch (_: Throwable) {
                // Callback errors must not break the command thread.
            }
        }
        try {
            executor.execute(task)
        } catch (e: RejectedExecutionException) {
            pending.decrementAndGet()
            onResult(AppListResult.Error("Fire TV connection busy"))
        }
    }

    private fun submit(onResult: (FireResult) -> Unit, work: (FireEndpoint) -> FireResult) {
        pending.incrementAndGet()
        val task = Runnable {
            val result: FireResult = try {
                val endpoint = FireEndpoint.parse(settings.endpoint())
                if (endpoint == null) FireResult.NotConfigured else work(endpoint)
            } catch (t: Throwable) {
                FireResult.Failed(t.message ?: t.javaClass.simpleName)
            } finally {
                pending.decrementAndGet()
            }
            publish(result)
            safeCall(onResult, result)
        }
        try {
            executor.execute(task)
        } catch (e: RejectedExecutionException) {
            pending.decrementAndGet()
            val result = FireResult.Failed("Fire TV connection busy")
            publish(result)
            safeCall(onResult, result)
        }
    }

    private fun sendKey(endpoint: FireEndpoint, button: FireButton): FireResult {
        if (button == FireButton.SETTINGS) return openSettings(endpoint)
        val command = settings.fast()?.commandFor(button) ?: "input keyevent ${button.keyCode}"
        return when (val outcome = shell.send(endpoint, command)) {
            is ShellOutcome.Error -> outcome.result
            is ShellOutcome.Ok ->
                if (outcome.exitCode == 0) {
                    FireResult.Done("Sent ${button.label}")
                } else {
                    FireResult.Failed("Fire TV rejected ${button.label}: ${outcome.output.trim()}")
                }
        }
    }

    /** Opens the Fire TV settings; falls back to the settings key if the intent is refused. */
    private fun openSettings(endpoint: FireEndpoint): FireResult {
        when (val outcome = shell.run(endpoint, "am start -a android.settings.SETTINGS")) {
            is ShellOutcome.Error -> return outcome.result
            is ShellOutcome.Ok ->
                if (outcome.exitCode == 0 && !outcome.output.contains("Error")) return FireResult.Done("Sent Settings")
        }
        return when (val outcome = shell.send(endpoint, "input keyevent ${FireButton.SETTINGS.keyCode}")) {
            is ShellOutcome.Error -> outcome.result
            is ShellOutcome.Ok -> FireResult.Done("Sent Settings")
        }
    }

    private fun launchApp(endpoint: FireEndpoint, packageName: String, label: String): FireResult {
        if (!FireApps.isValidPackage(packageName)) return FireResult.Failed("Invalid app package: $packageName")
        for (category in LAUNCH_CATEGORIES) {
            when (val outcome = shell.run(endpoint, "monkey -p $packageName -c $category 1")) {
                is ShellOutcome.Error -> return outcome.result
                is ShellOutcome.Ok -> if (outcome.output.contains("Events injected: 1")) {
                    return FireResult.Done("Opened $label")
                }
            }
        }
        return FireResult.Failed("Could not open $label. Is it installed on the Fire TV?")
    }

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
