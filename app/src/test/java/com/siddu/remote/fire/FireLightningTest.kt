package com.siddu.remote.fire

import com.siddu.remote.data.InMemoryFireSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

class FireLightningTest {

    private val direct = Executor { it.run() }

    private fun controller(
        api: MockLightningApi,
        shell: MockFireShell = MockFireShell(),
        token: String? = "tok",
    ): FireController {
        val settings = InMemoryFireSettings(endpoint = "192.168.1.20")
        settings.setToken(token)
        return FireController(shell, settings, direct, api)
    }

    private fun FireController.pressNow(button: FireButton): FireResult {
        var result: FireResult? = null
        press(button) { result = it }
        return requireNotNull(result)
    }

    @Test
    fun `navigation keys map to the official action names`() {
        fun path(b: FireButton) = FireLightning.commandFor(b)!!.requests.single().path
        assertEquals("/v1/FireTV?action=dpad_up", path(FireButton.UP))
        assertEquals("/v1/FireTV?action=select", path(FireButton.OK))
        assertEquals("/v1/FireTV?action=back", path(FireButton.BACK))
        assertEquals("/v1/FireTV?action=home", path(FireButton.HOME))
        assertEquals("/v1/FireTV?action=menu", path(FireButton.MENU))
        assertEquals("/v1/media?action=play", path(FireButton.PLAY_PAUSE))
    }

    @Test
    fun `rewind and fast forward press and release the scan key`() {
        val ff = FireLightning.commandFor(FireButton.FAST_FORWARD)!!.requests
        assertEquals(2, ff.size)
        assertTrue(ff[0].body!!.contains("\"forward\"") && ff[0].body!!.contains("keyDown"))
        assertTrue(ff[1].body!!.contains("keyUp"))
        assertTrue(FireLightning.commandFor(FireButton.REWIND)!!.requests[0].body!!.contains("\"back\""))
    }

    @Test
    fun `power and sleep use the official sleep action`() {
        listOf(FireButton.POWER, FireButton.SLEEP).forEach {
            assertEquals("/v1/FireTV?action=sleep", FireLightning.commandFor(it)!!.requests[0].path)
        }
    }

    @Test
    fun `keys without an official call have none`() {
        listOf(FireButton.VOLUME_UP, FireButton.MUTE, FireButton.SETTINGS)
            .forEach { assertNull(it.name, FireLightning.commandFor(it)) }
    }

    @Test
    fun `token and pin parsing`() {
        assertEquals("abc-123", FireLightning.parseToken("""{"description": "abc-123"}"""))
        assertNull(FireLightning.parseToken("{}"))
        assertTrue(FireLightning.isValidPin("0427"))
        assertFalse(FireLightning.isValidPin("12a4"))
        assertFalse(FireLightning.isValidPin("123"))
        assertTrue(FireLightning.friendlyNameBody("My \"Phone\"").contains("My Phone"))
    }

    @Test
    fun `a paired phone sends keys over the official API and never touches ADB`() {
        val api = MockLightningApi()
        val shell = MockFireShell()
        val result = controller(api, shell).pressNow(FireButton.HOME)
        assertEquals(FireResult.Done("Sent Home"), result)
        assertEquals(1, api.commands.size)
        assertTrue(shell.commands.isEmpty())
    }

    @Test
    fun `an unpaired phone uses ADB`() {
        val api = MockLightningApi()
        val shell = MockFireShell()
        controller(api, shell, token = null).pressNow(FireButton.HOME)
        assertTrue(api.commands.isEmpty())
        assertEquals(listOf("input keyevent 3"), shell.commands)
    }

    @Test
    fun `keys the official API lacks still go over ADB`() {
        val api = MockLightningApi()
        val shell = MockFireShell()
        controller(api, shell).pressNow(FireButton.VOLUME_UP)
        assertTrue(api.commands.isEmpty())
        assertEquals(listOf("input keyevent 24"), shell.commands)
    }

    @Test
    fun `an expired pairing is dropped and ADB takes over`() {
        val api = MockLightningApi(respond = { LightningResult.Unauthorized })
        val shell = MockFireShell()
        val c = controller(api, shell)
        assertEquals(FireResult.Done("Sent Home"), c.pressNow(FireButton.HOME))
        assertFalse(c.isPaired())
        assertEquals(listOf("input keyevent 3"), shell.commands)
    }

    @Test
    fun `a sleeping Fire TV is woken and the key retried once`() {
        var calls = 0
        val api = MockLightningApi(respond = { if (calls++ == 0) LightningResult.Unreachable("refused") else LightningResult.Ok() })
        val result = controller(api).pressNow(FireButton.HOME)
        assertEquals(FireResult.Done("Sent Home"), result)
        assertEquals(1, api.wakes.get())
        assertEquals(2, api.commands.size)
    }

    @Test
    fun `an unreachable Fire TV is reported with the real reason`() {
        val api = MockLightningApi(respond = { LightningResult.Unreachable("refused") })
        val shell = MockFireShell { ShellOutcome.Error(FireResult.Unreachable("192.168.1.20", "no adb")) }
        val result = controller(api, shell).pressNow(FireButton.HOME)
        assertTrue(result is FireResult.Failed)
        assertTrue((result as FireResult.Failed).message.contains("refused"))
        assertEquals(2, api.commands.size)
    }

    @Test
    fun `ADB is the last resort when the remote service stays silent`() {
        val api = MockLightningApi(respond = { LightningResult.Unreachable("refused") })
        val shell = MockFireShell()
        assertEquals(FireResult.Done("Sent Home"), controller(api, shell).pressNow(FireButton.HOME))
        assertEquals(listOf("input keyevent 3"), shell.commands)
    }

    @Test
    fun `apps launch through the official API when paired`() {
        val api = MockLightningApi()
        val shell = MockFireShell()
        var result: FireResult? = null
        controller(api, shell).launch("com.amazon.firetv.youtube", "YouTube") { result = it }
        assertEquals(FireResult.Done("Opened YouTube"), result)
        assertEquals("/v1/FireTV/app/com.amazon.firetv.youtube", api.commands.single().requests.single().path)
        assertTrue(shell.commands.isEmpty())
    }

    @Test
    fun `pairing shows a PIN and stores the token`() {
        val api = MockLightningApi()
        val c = controller(api, token = null)
        var shown: FireResult? = null
        c.showPin { shown = it }
        assertTrue(shown is FireResult.Done)
        assertEquals(1, api.pinsShown.size)

        var bad: FireResult? = null
        c.pair("12") { bad = it }
        assertTrue(bad is FireResult.Failed)
        assertFalse(c.isPaired())

        var paired: FireResult? = null
        c.pair("1234") { paired = it }
        assertEquals(FireResult.Done("Paired with your Fire TV"), paired)
        assertTrue(c.isPaired())
        c.unpair()
        assertFalse(c.isPaired())
    }

    @Test
    fun `a wrong PIN pairs nothing`() {
        val api = MockLightningApi(verifyResult = LightningResult.Unauthorized)
        val c = controller(api, token = null)
        var result: FireResult? = null
        c.pair("0000") { result = it }
        assertTrue(result is FireResult.Failed)
        assertFalse(c.isPaired())
    }

    @Test
    fun `discovery scans the other 253 hosts of the subnet`() {
        val hosts = FireDiscovery.hostsAround("192.168.1.20")
        assertEquals(253, hosts.size)
        assertFalse("192.168.1.20" in hosts)
        assertTrue(FireDiscovery.hostsAround("nonsense").isEmpty())
        val big = FireDiscovery.hostsIn("192.168.2.20", 23)
        assertEquals(510, big.size)
        assertTrue("192.168.3.7" in big && "192.168.2.20" !in big && "192.168.2.0" !in big)
        assertEquals(1022, FireDiscovery.hostsIn("10.0.5.9", 16).size)
        assertTrue(FireDiscovery.hostsIn("x.y", 24).isEmpty())
    }

    @Test
    fun `official API keys are not stuck behind queued ADB work`() {
        val stuck = ArrayDeque<Runnable>()
        val settings = InMemoryFireSettings(endpoint = "192.168.1.20")
        settings.setToken("tok")
        val c = FireController(MockFireShell(), settings, { stuck.addLast(it) }, MockLightningApi(), direct)

        c.press(FireButton.VOLUME_UP)
        c.keyboardShown { }
        var result: FireResult? = null
        c.press(FireButton.HOME) { result = it }

        assertEquals(FireResult.Done("Sent Home"), result)
    }

    @Test
    fun `warming up does nothing without a pairing`() {
        val api = MockLightningApi()
        controller(api, token = null).warmUp()
        assertTrue(api.commands.isEmpty())
    }
}
