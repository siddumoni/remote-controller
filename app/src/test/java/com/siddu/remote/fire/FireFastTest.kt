package com.siddu.remote.fire

import com.siddu.remote.data.InMemoryFireSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

class FireFastTest {

    private val sample = """
        add device 1: /dev/input/event1
          name:     "gpio-keys"
          events:
            KEY (0001): 0074
        add device 2: /dev/input/event3
          name:     "Amazon Fire TV Remote"
          events:
            KEY (0001): 0066  0067  0069  006a  006c  001c  009e  008b
                        00a4  0161
            MSC (0004): 0004
          input props:
            <none>
    """.trimIndent()

    @Test
    fun `parses devices, names and key codes across continuation lines`() {
        val devices = FireFast.parseDevices(sample)
        assertEquals(2, devices.size)
        assertEquals("Amazon Fire TV Remote", devices[1].name)
        assertTrue(devices[1].keys.containsAll(setOf(0x67, 0x6c, 0x69, 0x6a, 0x161, 0xa4)))
        assertEquals(setOf(0x74), devices[0].keys)
    }

    @Test
    fun `picks the device with the arrow keys`() {
        val profile = FireFast.pick(FireFast.parseDevices(sample))
        assertEquals("/dev/input/event3", profile?.devicePath)
        assertNull(FireFast.pick(FireFast.parseDevices("add device 1: /dev/input/event1\n  KEY (0001): 0074")))
        assertNull(FireFast.pick(emptyList()))
    }

    @Test
    fun `builds a chained sendevent press and release`() {
        val profile = FireFast.pick(FireFast.parseDevices(sample))!!
        val up = profile.commandFor(FireButton.UP)!!
        assertTrue(
            up.contains(
                "sendevent /dev/input/event3 1 103 1;sendevent /dev/input/event3 0 0 0;" +
                    "sendevent /dev/input/event3 1 103 0;sendevent /dev/input/event3 0 0 0",
            ),
        )
        // If the node vanished or was renumbered, the same command falls back to the normal key press.
        assertTrue(up.startsWith("if [ -c /dev/input/event3 ]"))
        assertTrue(up.contains("/sys/class/input/event3/device/name"))
        assertTrue(up.endsWith("else input keyevent 19; fi"))
        assertTrue(profile.commandFor(FireButton.OK)!!.contains(" 1 353 1"))
        assertNull(profile.commandFor(FireButton.MUTE))
        assertNull(profile.commandFor(FireButton.SLEEP))
    }

    @Test
    fun `profile round trips and rejects bad data`() {
        val profile = FireFastProfile("/dev/input/event3", setOf(103, 108))
        assertEquals(profile, FireFastProfile.deserialize(profile.serialize()))
        assertNull(FireFastProfile.deserialize(null))
        assertNull(FireFastProfile.deserialize("/dev/input/event3; reboot|103"))
        assertNull(FireFastProfile.deserialize("/dev/input/event3|"))
    }

    @Test
    fun `controller uses the fast command only when enabled and supported`() {
        val shell = MockFireShell { ShellOutcome.Ok(sample, 0) }
        val settings = InMemoryFireSettings(endpoint = "192.168.1.20")
        val c = FireController(shell, settings, Executor { it.run() })

        c.press(FireButton.UP)
        assertEquals("input keyevent 19", shell.commands.last())

        var result: FireResult? = null
        c.enableFast { result = it }
        assertTrue(result is FireResult.Done)
        assertNotNull(settings.fast())

        c.press(FireButton.UP)
        assertTrue(shell.commands.any { it.contains("sendevent /dev/input/event3 1 103 1") })
        c.press(FireButton.MUTE)
        assertEquals("input keyevent 164", shell.commands.last())

        c.disableFast()
        c.press(FireButton.UP)
        assertEquals("input keyevent 19", shell.commands.last())
    }

    @Test
    fun `enabling fast mode fails cleanly when no device fits`() {
        val shell = MockFireShell { ShellOutcome.Ok("add device 1: /dev/input/event1\n  KEY (0001): 0074", 0) }
        val settings = InMemoryFireSettings(endpoint = "192.168.1.20")
        var result: FireResult? = null
        FireController(shell, settings, Executor { it.run() }).enableFast { result = it }
        assertTrue(result is FireResult.Failed)
        assertNull(settings.fast())
    }

    @Test
    fun `the remembered device is found again after its node number changes`() {
        val old = FireFast.pick(FireFast.parseDevices(sample))!!
        val renumbered = FireFast.parseDevices(sample.replace("event3", "event7"))
        val refreshed = FireFast.refresh(renumbered, old)
        assertEquals("/dev/input/event7", refreshed?.devicePath)
        assertNull(FireFast.refresh(FireFast.parseDevices("add device 1: /dev/input/event1\n  name: \"x\"\n  KEY (0001): 0074"), old))
    }

    @Test
    fun `power maps to the linux power key`() {
        val profile = FireFastProfile("/dev/input/event3", setOf(103, 108, 105, 106, 116), "Remote")
        assertTrue(profile.commandFor(FireButton.POWER)!!.contains(" 1 116 1"))
    }
}
