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
    private val discover: () -> List<String> = { emptyList() },
) {
    /** One serial queue. Official-API keys and ADB work use separate lanes so slow ADB never delays a key press. */
    private class Lane(val executor: Executor) {
        val pending = AtomicInteger(0)
    }

    private val adbLane = Lane(executor)
    private val lightningLane = Lane(lightningExecutor)
    @Volatile private var lastAdbFailure = 0L
    @Volatile private var lastRelocate = 0L

    /** Called with the new address when the Fire TV was found again under a different IP. */
    @Volatile var onEndpointChanged: ((String) -> Unit)? = null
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

    /** Opens a search for [query] inside [packageName]. */
    fun search(query: String, packageName: String, label: String, onResult: (FireResult) -> Unit = {}) {
        val commands = FireSearch.commands(packageName, query)
        if (commands.isEmpty()) {
            onResult(FireResult.Failed("Type something to search for."))
            return
        }
        submit(onResult) { endpoint ->
            var last: FireResult = FireResult.Failed("The Fire TV could not open a search.")
            for (command in commands) {
                when (val outcome = shell.run(endpoint, command)) {
                    is ShellOutcome.Error -> return@submit outcome.result
                    is ShellOutcome.Ok ->
                        if (outcome.exitCode == 0 && FireSearch.started(outcome.output)) {
                            return@submit FireResult.Done("Searching $label for \"${FireSearch.sanitize(query)}\"")
                        } else {
                            last = FireResult.Failed("$label has no search that opens this way: ${outcome.output.trim().take(120)}")
                        }
                }
            }
            last
        }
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
                if (endpoint == null) {
                    FireResult.NotConfigured
                } else {
                    val first = work(endpoint)
                    if (first is FireResult.Unreachable && lane === adbLane) {
                        val moved = relocate(endpoint)
                        if (moved != null) work(moved) else first
                    } else {
                        first
                    }
                }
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

    /**
     * The router can hand the Fire TV a new address (reboot, lease expiry), so the saved IP goes stale
     * and every press fails. Scan the Wi-Fi, pick the device that still accepts our pairing (or the
     * only candidate), save its address and return it. Rate limited so a TV that is simply off does
     * not trigger scan after scan.
     */
    private fun relocate(old: FireEndpoint): FireEndpoint? {
        val now = System.currentTimeMillis()
        if (now - lastRelocate < RELOCATE_COOLDOWN_MS) return null
        lastRelocate = now
        val candidates = try {
            discover().filter { it != old.host }
        } catch (_: Throwable) {
            emptyList()
        }
        if (candidates.isEmpty()) return null
        val token = settings.token()
        val host = when {
            candidates.size == 1 -> candidates[0]
            token != null -> candidates.firstOrNull { lightning.awaitReady(it, 1_500) } ?: return null
            else -> return null
        }
        val moved = FireEndpoint.parse(host) ?: return null
        settings.setEndpoint(moved.toString())
        lightning.reset()
        try {
            onEndpointChanged?.invoke(moved.toString())
        } catch (_: Throwable) {
        }
        return moved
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
                    if (!lightning.warm(endpoint.host, token)) {
                        // Keep the TV's remote service awake so the first press after a break works.
                        lightning.reset()
                        lightning.wake(endpoint.host)
                    }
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

    private fun sendKey(endpoint: FireEndpoint, button: FireButton): FireResult {
        if (button == FireButton.SETTINGS) return openSettings(endpoint)
        lightningKey(endpoint, button)?.let { return it }
        val fast = settings.fast()
        val command = fast?.commandFor(button) ?: "input keyevent ${button.keyCode}"
        val result = when (val outcome = shell.send(endpoint, command)) {
            is ShellOutcome.Error -> outcome.result
            is ShellOutcome.Ok ->
                if (outcome.exitCode == 0) {
                    FireResult.Done("Sent ${button.label}")
                } else {
                    FireResult.Failed("Fire TV rejected ${button.label}: ${outcome.output.trim()}")
                }
        }
        if (fast != null) refreshFastIfDue(endpoint, fast)
        return result
    }

    /**
     * Sends the key the way the official Fire TV app does (HTTPS, no ADB) when the phone is paired.
     * Returns null when this key has no such call or pairing is missing/expired, so ADB handles it.
     */
    private fun lightningKey(endpoint: FireEndpoint, button: FireButton): FireResult? {
        val token = settings.token() ?: return null
        val command = FireLightning.commandFor(button) ?: return null
        var result = lightning.send(endpoint.host, token, command)
        if (result is LightningResult.Unreachable) {
            // The remote service sleeps when idle and pooled connections go stale when the phone changes
            // network: drop them, wake the service and wait for it before one retry.
            lightning.reset()
            lightning.wake(endpoint.host)
            lightning.awaitReady(endpoint.host, READY_WAIT_MS)
            result = lightning.send(endpoint.host, token, command)
        }
        return when (result) {
            is LightningResult.Ok -> FireResult.Done("Sent ${button.label}")
            LightningResult.Unauthorized -> {
                settings.setToken(null)
                null
            }
            is LightningResult.Failed -> FireResult.Failed("Fire TV answered ${result.code}")
            is LightningResult.Unreachable -> {
                // The saved address may be stale: look for the TV again and retry once.
                val moved = relocate(endpoint)
                if (moved != null) {
                    lightning.wake(moved.host)
                    lightning.awaitReady(moved.host, READY_WAIT_MS)
                    val again = lightning.send(moved.host, token, command)
                    if (again is LightningResult.Ok) return FireResult.Done("Sent ${button.label} (Fire TV found at ${moved.host})")
                }
                // Last resort: ADB, if it happens to be set up.
                val fallback = shell.send(endpoint, "input keyevent ${button.keyCode}")
                if (fallback is ShellOutcome.Ok && fallback.exitCode == 0) {
                    FireResult.Done("Sent ${button.label}")
                } else {
                    FireResult.Failed(
                        "The Fire TV's remote service didn't answer (${result.detail}). " +
                            "Wake the TV, check the phone is on the same Wi-Fi, or pair again in Setup.",
                    )
                }
            }
        }
    }

    /** Step 1 of pairing: makes the Fire TV show a 4-digit PIN on screen. */
    fun showPin(onResult: (FireResult) -> Unit) {
        submit(onResult) { endpoint ->
            lightning.wake(endpoint.host)
            when (val r = lightning.pinDisplay(endpoint.host, "Siddu Remote")) {
                is LightningResult.Ok -> FireResult.Done("Enter the 4-digit PIN shown on your TV")
                is LightningResult.Unreachable -> FireResult.Unreachable(endpoint.toString(), r.detail)
                LightningResult.Unauthorized -> FireResult.Failed("The Fire TV refused the request")
                is LightningResult.Failed -> FireResult.Failed("Fire TV answered ${r.code}")
            }
        }
    }

    /** Step 2 of pairing: checks the PIN and keeps the token the Fire TV hands out. */
    fun pair(pin: String, onResult: (FireResult) -> Unit) {
        if (!FireLightning.isValidPin(pin)) {
            safeCall(onResult, FireResult.Failed("The PIN is 4 digits"))
            return
        }
        submit(onResult) { endpoint ->
            when (val r = lightning.pinVerify(endpoint.host, pin)) {
                is LightningResult.Ok -> {
                    val token = FireLightning.parseToken(r.body)
                    if (token == null) {
                        FireResult.Failed("Pairing answered without a token")
                    } else {
                        settings.setToken(token)
                        FireResult.Done("Paired with your Fire TV")
                    }
                }
                is LightningResult.Unreachable -> FireResult.Unreachable(endpoint.toString(), r.detail)
                LightningResult.Unauthorized -> FireResult.Failed("Wrong PIN. Show a new one and try again.")
                is LightningResult.Failed -> FireResult.Failed("Wrong PIN or Fire TV answered ${r.code}")
            }
        }
    }

    fun isPaired(): Boolean = settings.token() != null

    fun unpair() = settings.setToken(null)

    /** Re-finds the fast-mode input node about once a minute, because its number changes on reconnects. */
    private fun refreshFastIfDue(endpoint: FireEndpoint, old: FireFastProfile) {
        val now = System.currentTimeMillis()
        if (now - lastFastCheck < FAST_CHECK_MS) return
        lastFastCheck = now
        val outcome = shell.run(endpoint, "getevent -p") as? ShellOutcome.Ok ?: return
        val found = FireFast.refresh(FireFast.parseDevices(outcome.output), old) ?: return
        if (found != old) settings.setFast(found)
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
        settings.token()?.let { token ->
            if (lightning.send(endpoint.host, token, FireLightning.launchCommand(packageName)) is LightningResult.Ok) {
                return FireResult.Done("Opened $label")
            }
        }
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
        private const val FAST_CHECK_MS = 60_000L
        private const val ADB_RETRY_MS = 60_000L
        private const val READY_WAIT_MS = 5_000L
        private const val RELOCATE_COOLDOWN_MS = 20_000L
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
