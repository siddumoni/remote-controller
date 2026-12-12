package com.siddu.remote.fire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FireLayoutTest {

    private val default = FireLayout.DEFAULT

    @Test
    fun `default layout has the pad, the common keys and the app hotkeys`() {
        val ids = default.entries.map { it.id }
        assertEquals("SWIPE:swipe", ids.first())
        assertTrue("PAD:pad" in ids)
        assertTrue("BUTTON:HOME" in ids && "BUTTON:BACK" in ids && "BUTTON:VOLUME_UP" in ids)
        assertTrue("APP:com.amazon.firetv.youtube" in ids)
        assertTrue(default.entries.any { it.kind == FireEntryKind.APP && it.label == "Hotstar" })
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `only the chosen buttons are on by default, in order`() {
        assertEquals(
            listOf(
                "SWIPE:swipe", "BUTTON:BACK", "BUTTON:HOME", "BUTTON:SETTINGS",
                "APP:com.amazon.firetv.youtube", "APP:in.startv.hotstar",
                "BUTTON:SLEEP", "BUTTON:REWIND", "BUTTON:PLAY_PAUSE", "BUTTON:FAST_FORWARD",
            ),
            default.visible.map { it.id },
        )
    }

    @Test
    fun `power, mute, volume, wake, menu, the d-pad and Prime Video are off by default`() {
        val off = default.entries.filter { !it.enabled }.map { it.id }.toSet()
        assertEquals(
            setOf(
                "PAD:pad", "APP:com.amazon.avod", "BUTTON:POWER", "BUTTON:MUTE", "BUTTON:VOLUME_UP",
                "BUTTON:VOLUME_DOWN", "BUTTON:WAKE", "BUTTON:MENU",
            ),
            off,
        )
    }

    @Test
    fun `the swipe pad is on by default and the d-pad is off, prime video is off`() {
        val visible = default.visible.map { it.id }
        assertTrue("SWIPE:swipe" in visible && "PAD:pad" !in visible)
        assertFalse("APP:com.amazon.avod" in visible)
        assertTrue(default.entries.any { it.id == "APP:com.amazon.avod" })
    }

    @Test
    fun `settings replaces menu, and there is no netflix hotkey`() {
        val visible = default.visible.map { it.id }
        assertTrue("BUTTON:SETTINGS" in visible)
        assertFalse("BUTTON:MENU" in visible)
        assertFalse(default.entries.any { it.key.contains("netflix") })
        assertTrue("APP:com.amazon.firetv.youtube" in visible && "APP:in.startv.hotstar" in visible)
    }

    @Test
    fun `swipe pad can be turned on and survives a round trip`() {
        assertTrue(default.visible.any { it.kind == FireEntryKind.SWIPE })
        assertFalse(default.toggled("SWIPE:swipe").visible.any { it.kind == FireEntryKind.SWIPE })
        val on = default.toggled("SWIPE:swipe").toggled("SWIPE:swipe")
        assertTrue(on.visible.any { it.kind == FireEntryKind.SWIPE })
        assertEquals(on, FireLayout.deserialize(on.serialize()))
        assertEquals("Swipe pad", on.entries.first { it.kind == FireEntryKind.SWIPE }.title)
    }

    @Test
    fun `brands are recognised from the package name`() {
        assertEquals(FireApps.Brand.YOUTUBE, FireApps.brandOf("com.amazon.firetv.youtube"))
        assertEquals(FireApps.Brand.HOTSTAR, FireApps.brandOf("in.startv.hotstar"))
        assertEquals(FireApps.Brand.OTHER, FireApps.brandOf("com.amazon.avod"))
    }

    @Test
    fun `serialize then deserialize returns the same layout`() {
        assertEquals(default, FireLayout.deserialize(default.serialize()))
        val edited = default.toggled("BUTTON:HOME").moved("BUTTON:BACK", -1).withApp("com.example.player", "My Player")
        assertEquals(edited, FireLayout.deserialize(edited.serialize()))
    }

    @Test
    fun `missing or damaged data falls back to the default`() {
        assertSame(default, FireLayout.deserialize(null))
        assertSame(default, FireLayout.deserialize(""))
        assertSame(default, FireLayout.deserialize("   "))
        assertSame(default, FireLayout.deserialize("garbage\nmore garbage"))
    }

    @Test
    fun `bad lines are skipped and good ones kept`() {
        val text = listOf(
            "BUTTON\tHOME\t1\t",
            "BUTTON\tUP\t1\t", // navigation keys are only valid inside the pad
            "BUTTON\tNOPE\t1\t",
            "APP\tnot a package\t1\tX",
            "PAD\twrong\t1\t",
            "APP\tcom.example.good\t0\t",
            "BUTTON\tHOME\t1\t", // duplicate
            "short",
        ).joinToString("\n")

        val layout = FireLayout.deserialize(text)

        // Power is added in front of the first key for layouts saved without it.
        assertEquals(listOf("BUTTON:POWER", "BUTTON:HOME", "APP:com.example.good"), layout.entries.map { it.id })
        assertFalse(layout.entries[2].enabled)
        assertEquals("Good", layout.entries[2].label)
    }

    @Test
    fun `toggling flips only the chosen entry`() {
        val toggled = default.toggled("BUTTON:HOME")
        assertFalse(toggled.entries.first { it.id == "BUTTON:HOME" }.enabled)
        assertEquals(default.entries.size, toggled.entries.size)
        assertEquals(default, toggled.toggled("BUTTON:HOME"))
        assertEquals(default, default.toggled("BUTTON:DOES_NOT_EXIST"))
    }

    @Test
    fun `visible lists only enabled entries in order`() {
        val layout = default.toggled("BUTTON:HOME").toggled("BUTTON:WAKE")
        assertFalse(layout.visible.any { it.id == "BUTTON:HOME" })
        assertTrue(layout.visible.any { it.id == "BUTTON:WAKE" })
    }

    @Test
    fun `moving swaps with the neighbour and ignores out of range moves`() {
        val first = default.entries.first().id
        val second = default.entries[1].id

        val down = default.moved(first, 1)
        assertEquals(listOf(second, first), down.entries.take(2).map { it.id })

        assertEquals(default, default.moved(first, -1))
        assertEquals(default, default.moved(default.entries.last().id, 1))
        assertEquals(default, default.moved("BUTTON:NOPE", 1))
        assertEquals(default, default.moved(first, 1).moved(first, -1))
    }

    @Test
    fun `adding an app appends it enabled with a derived label`() {
        val layout = default.withApp("com.example.player", "")
        val added = layout.entries.last()
        assertEquals(FireEntryKind.APP, added.kind)
        assertTrue(added.enabled)
        assertEquals("Player", added.label)
        assertEquals("Custom", default.withApp("com.x.y", "Custom").entries.last().label)
    }

    @Test
    fun `duplicate and invalid apps are ignored`() {
        assertEquals(default, default.withApp("com.amazon.firetv.youtube", "Again"))
        assertEquals(default, default.withApp("rm -rf /", "bad"))
        assertEquals(default, default.withApp("com.example.x; reboot", "bad"))
        assertEquals(default, default.withApp("", "empty"))
    }

    @Test
    fun `only apps can be removed`() {
        val removed = default.without("APP:com.amazon.avod")
        assertEquals(default.entries.size - 1, removed.entries.size)
        assertFalse(removed.entries.any { it.key == "com.amazon.avod" })
        assertEquals(default, default.without("BUTTON:HOME"))
        assertEquals(default, default.without("PAD:pad"))
    }

    @Test
    fun `app labels with tabs and newlines survive a round trip`() {
        val layout = default.withApp("com.example.odd", "Odd\tName\nHere")
        val restored = FireLayout.deserialize(layout.serialize())
        assertEquals("Odd Name Here", restored.entries.last().label)
        assertNotEquals(default, restored)
    }

    @Test
    fun `package validation accepts real packages and rejects shell metacharacters`() {
        assertTrue(FireApps.isValidPackage("com.amazon.firetv.youtube"))
        assertTrue(FireApps.isValidPackage("in.startv.hotstar"))
        assertFalse(FireApps.isValidPackage("single"))
        assertFalse(FireApps.isValidPackage("com.x; reboot"))
        assertFalse(FireApps.isValidPackage("com.x y"))
        assertFalse(FireApps.isValidPackage("com..x"))
        assertFalse(FireApps.isValidPackage("1com.x"))
    }

    @Test
    fun `power is off by default and old layouts gain it`() {
        assertFalse("BUTTON:POWER" in default.visible.map { it.id })
        val old = "PAD\tpad\t1\t\nBUTTON\tHOME\t1\t\nBUTTON\tBACK\t0\t"
        val migrated = FireLayout.deserialize(old)
        assertEquals(listOf("PAD:pad", "BUTTON:POWER", "BUTTON:HOME", "BUTTON:BACK"), migrated.entries.map { it.id })
        assertTrue(migrated.entries[1].enabled)
    }
}
