package com.siddu.remote.fire

import com.siddu.remote.data.InMemoryFireSettings
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.remote.SendResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

class FireControllerTest {

    private val direct = Executor { it.run() }

    private fun controller(
        shell: MockFireShell,
        endpoint: String? = "192.168.1.20",
        executor: Executor = direct,
    ) = FireController(shell, InMemoryFireSettings(endpoint = endpoint), executor)

    private fun FireController.pressNow(button: FireButton): FireResult {
        var result: FireResult? = null
        press(button) { result = it }
        return requireNotNull(result)
    }

    private fun FireController.launchNow(pkg: String, label: String = "App"): FireResult {
        var result: FireResult? = null
        launch(pkg, label) { result = it }
        return requireNotNull(result)
    }

    @Test
    fun `pressing a key sends the matching input keyevent`() {
        val shell = MockFireShell()
        val result = controller(shell).pressNow(FireButton.HOME)

        assertEquals(FireResult.Done("Sent Home"), result)
        assertEquals(listOf("input keyevent 3"), shell.commands)
    }

    @Test
    fun `every key sends its own key code`() {
        val shell = MockFireShell()
        val c = controller(shell)
        val keys = FireButton.entries.filter { it != FireButton.SETTINGS }
        keys.forEach { c.pressNow(it) }
        assertEquals(keys.map { "input keyevent ${it.keyCode}" }, shell.commands)
    }

    private fun withIr(shell: MockFireShell, sent: MutableList<RemoteCommand>, result: (RemoteCommand) -> SendResult) =
        FireController(
            shell, InMemoryFireSettings(endpoint = "192.168.1.20"), direct,
            ir = IrSender { c, cb -> sent += c; cb(result(c)) },
        )

    @Test
    fun `volume and mute go to the sharp tv by IR and never touch the stick`() {
        val shell = MockFireShell()
        val sent = mutableListOf<RemoteCommand>()
        val c = withIr(shell, sent) { SendResult.Sent(it, "x", 0) }
        listOf(FireButton.VOLUME_UP, FireButton.VOLUME_DOWN, FireButton.MUTE).forEach { c.pressNow(it) }
        assertEquals(listOf(RemoteCommand.VOLUME_UP, RemoteCommand.VOLUME_DOWN, RemoteCommand.MUTE), sent)
        assertTrue(shell.commands.isEmpty())
    }

    @Test
    fun `power sends the sharp ir power code and also puts the stick to sleep`() {
        val shell = MockFireShell()
        val sent = mutableListOf<RemoteCommand>()
        val c = withIr(shell, sent) { SendResult.Sent(it, "x", 0) }
        c.pressNow(FireButton.POWER)
        assertEquals(listOf(RemoteCommand.POWER), sent)
        assertEquals(listOf("input keyevent 223"), shell.commands)
    }

    @Test
    fun `a button with no ir code says so instead of doing nothing`() {
        val sent = mutableListOf<RemoteCommand>()
        val c = withIr(MockFireShell(), sent) { SendResult.Unmapped(it, "Sharp legacy") }
        val result = c.pressNow(FireButton.MUTE)
        assertTrue(result is FireResult.Failed && (result as FireResult.Failed).message.contains("no code"))
    }

    @Test
    fun `settings opens the settings screen`() {
        val shell = MockFireShell { ShellOutcome.Ok("Starting: Intent { act=android.settings.SETTINGS }", 0) }
        assertEquals(FireResult.Done("Sent Settings"), controller(shell).pressNow(FireButton.SETTINGS))
        assertEquals(listOf("am start -a android.settings.SETTINGS"), shell.commands)
    }

    @Test
    fun `settings falls back to the settings key when the intent is refused`() {
        val shell = MockFireShell { cmd ->
            if (cmd.startsWith("am start")) ShellOutcome.Ok("Error: Activity not started", 0) else ShellOutcome.Ok("", 0)
        }
        assertEquals(FireResult.Done("Sent Settings"), controller(shell).pressNow(FireButton.SETTINGS))
        assertEquals("input keyevent 176", shell.commands.last())
    }

    @Test
    fun `without an address nothing is sent`() {
        val shell = MockFireShell()
        assertEquals(FireResult.NotConfigured, controller(shell, endpoint = null).pressNow(FireButton.HOME))
        assertEquals(FireResult.NotConfigured, controller(shell, endpoint = "not an address").pressNow(FireButton.HOME))
        assertTrue(shell.commands.isEmpty())
        assertTrue(FireResult.NotConfigured.userMessage().isNotBlank())
    }

    @Test
    fun `an unreachable Fire TV is reported with its address`() {
        val unreachable = FireResult.Unreachable("192.168.1.20", "timed out")
        val shell = MockFireShell { ShellOutcome.Error(unreachable) }
        val result = controller(shell).pressNow(FireButton.HOME)

        assertEquals(unreachable, result)
        assertTrue(result.userMessage().contains("192.168.1.20"))
    }

    @Test
    fun `a non-zero exit code becomes a failure`() {
        val shell = MockFireShell { ShellOutcome.Ok("Exception occurred", 1) }
        val result = controller(shell).pressNow(FireButton.HOME)

        assertTrue(result is FireResult.Failed)
        assertTrue((result as FireResult.Failed).message.contains("Exception occurred"))
    }

    @Test
    fun `an exception from the shell becomes a failure instead of a crash`() {
        val shell = MockFireShell { throw IllegalStateException("boom") }
        assertEquals(FireResult.Failed("boom"), controller(shell).pressNow(FireButton.HOME))
    }

    @Test
    fun `a rejected executor reports the connection as busy`() {
        val rejecting = Executor { throw RejectedExecutionException() }
        val result = controller(MockFireShell(), executor = rejecting).pressNow(FireButton.HOME)
        assertEquals(FireResult.Failed("Fire TV connection busy"), result)
    }

    @Test
    fun `a throwing callback does not break the controller`() {
        val shell = MockFireShell()
        val c = controller(shell)
        c.press(FireButton.HOME) { throw IllegalStateException("callback bug") }
        assertEquals(FireResult.Done("Sent Back"), c.pressNow(FireButton.BACK))
    }

    @Test
    fun `launching an app uses monkey with the launcher category`() {
        val shell = MockFireShell { ShellOutcome.Ok("Events injected: 1\n## Network stats: elapsed time=1ms", 0) }
        val result = controller(shell).launchNow("com.amazon.firetv.youtube", "YouTube")

        assertEquals(FireResult.Done("Opened YouTube"), result)
        assertEquals(listOf("monkey -p com.amazon.firetv.youtube -c android.intent.category.LAUNCHER 1"), shell.commands)
    }

    @Test
    fun `launch falls back to the leanback category`() {
        val shell = MockFireShell { cmd ->
            if (cmd.contains("LEANBACK_LAUNCHER")) {
                ShellOutcome.Ok("Events injected: 1", 0)
            } else {
                ShellOutcome.Ok("** No activities found to run, monkey aborted.", 0)
            }
        }
        val result = controller(shell).launchNow("in.startv.hotstar", "Hotstar")

        assertEquals(FireResult.Done("Opened Hotstar"), result)
        assertEquals(2, shell.commands.size)
        assertTrue(shell.commands[1].contains("LEANBACK_LAUNCHER"))
    }

    @Test
    fun `launching an app that is not installed explains why`() {
        val shell = MockFireShell { ShellOutcome.Ok("** No activities found to run, monkey aborted.", 0) }
        val result = controller(shell).launchNow("com.example.missing", "Missing")

        assertTrue(result is FireResult.Failed)
        assertTrue((result as FireResult.Failed).message.contains("Missing"))
    }

    @Test
    fun `a package containing shell metacharacters is never sent`() {
        val shell = MockFireShell()
        val result = controller(shell).launchNow("com.example.x; reboot")

        assertTrue(result is FireResult.Failed)
        assertTrue(shell.commands.isEmpty())
    }

    @Test
    fun `connection test succeeds only when the echo comes back`() {
        val ok = MockFireShell { ShellOutcome.Ok("siddu-remote-ok\n", 0) }
        var good: FireResult? = null
        controller(ok).testConnection { good = it }
        assertTrue(good is FireResult.Done)

        val wrong = MockFireShell { ShellOutcome.Ok("something else", 0) }
        var bad: FireResult? = null
        controller(wrong).testConnection { bad = it }
        assertTrue(bad is FireResult.Failed)
    }

    @Test
    fun `installed apps are parsed, validated, de-duplicated and sorted`() {
        val output = """
            package:com.netflix.ninja
            package:com.amazon.avod
            package:com.netflix.ninja
            not a package line
            package:bad package
            package:com.amazon.firetv.youtube
        """.trimIndent()
        assertEquals(
            listOf("com.amazon.avod", "com.amazon.firetv.youtube", "com.netflix.ninja"),
            FireController.parsePackages(output),
        )

        val shell = MockFireShell { ShellOutcome.Ok(output, 0) }
        var listed: AppListResult? = null
        controller(shell).listApps { listed = it }
        assertTrue(listed is AppListResult.Apps)
        assertEquals(listOf("pm list packages"), shell.commands)
    }

    @Test
    fun `listing apps without an address reports the problem`() {
        var listed: AppListResult? = null
        controller(MockFireShell(), endpoint = null).listApps { listed = it }
        assertTrue(listed is AppListResult.Error)
    }

    @Test
    fun `held repeat keys are dropped once the queue backs up`() {
        val shell = MockFireShell()
        val queued = ArrayDeque<Runnable>()
        val c = controller(shell, executor = { queued.addLast(it) })
        val results = mutableListOf<FireResult>()

        repeat(5) { c.press(FireButton.VOLUME_UP) { results.add(it) } }
        assertEquals(2, results.count { it is FireResult.Dropped })

        while (queued.isNotEmpty()) queued.removeFirst().run()
        assertEquals(FireController.MAX_QUEUED_REPEATS, shell.commands.size)
        assertEquals(5, results.size)
    }

    @Test
    fun `non-repeating keys are never dropped`() {
        val shell = MockFireShell()
        val queued = ArrayDeque<Runnable>()
        val c = controller(shell, executor = { queued.addLast(it) })
        val results = mutableListOf<FireResult>()

        repeat(6) { c.press(FireButton.HOME) { results.add(it) } }
        while (queued.isNotEmpty()) queued.removeFirst().run()

        assertTrue(results.none { it is FireResult.Dropped })
        assertEquals(6, shell.commands.size)
    }

    @Test
    fun `events publish results with a growing sequence but skip dropped keys`() {
        val c = controller(MockFireShell())
        assertNull(c.events.value)

        c.pressNow(FireButton.HOME)
        val first = c.events.value
        assertNotNull(first)
        c.pressNow(FireButton.BACK)
        assertEquals(first!!.seq + 1, c.events.value!!.seq)
    }

    @Test
    fun `user messages are readable for every outcome`() {
        listOf(
            FireResult.Done("Sent Home"),
            FireResult.NotConfigured,
            FireResult.Unreachable("1.2.3.4", "x"),
            FireResult.Failed("nope"),
        ).forEach { assertTrue(it.userMessage().isNotBlank()) }
        assertEquals("", FireResult.Dropped.userMessage())
    }
}
