package com.siddu.remote.remote

import com.siddu.remote.ir.profiles.SharpProfiles
import com.siddu.remote.ir.protocol.NecCode
import com.siddu.remote.ir.protocol.SharpCode
import com.siddu.remote.remote.RemoteCommand.BACK
import com.siddu.remote.remote.RemoteCommand.DOWN
import com.siddu.remote.remote.RemoteCommand.LEFT
import com.siddu.remote.remote.RemoteCommand.MENU
import com.siddu.remote.remote.RemoteCommand.OK
import com.siddu.remote.remote.RemoteCommand.PLAY_PAUSE
import com.siddu.remote.remote.RemoteCommand.POWER
import com.siddu.remote.remote.RemoteCommand.RIGHT
import com.siddu.remote.remote.RemoteCommand.SETTINGS
import com.siddu.remote.remote.RemoteCommand.SOURCE
import com.siddu.remote.remote.RemoteCommand.UP
import com.siddu.remote.remote.RemoteCommand.VOLUME_DOWN
import com.siddu.remote.remote.RemoteCommand.VOLUME_UP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandRegistryTest {

    private val registry = CommandRegistry(SharpProfiles.all, SharpProfiles.DEFAULT)

    @Test
    fun `the remote has the thirteen required buttons plus mute`() {
        assertEquals(
            setOf(POWER, VOLUME_UP, VOLUME_DOWN, RemoteCommand.MUTE, MENU, SETTINGS, SOURCE, BACK, OK, PLAY_PAUSE, UP, DOWN, LEFT, RIGHT),
            RemoteCommand.entries.toSet(),
        )
        assertEquals(14, RemoteCommand.entries.size)
    }

    @Test
    fun `only volume and direction keys repeat when held`() {
        val repeating = RemoteCommand.entries.filter { it.repeatable }.toSet()
        assertEquals(setOf(VOLUME_UP, VOLUME_DOWN, UP, DOWN, LEFT, RIGHT), repeating)
    }

    @Test
    fun `fromName resolves names and rejects unknown ones`() {
        RemoteCommand.entries.forEach { assertSame(it, RemoteCommand.fromName(it.name)) }
        assertNull(RemoteCommand.fromName("CHANNEL_UP"))
        assertNull(RemoteCommand.fromName(null))
    }

    @Test
    fun `default profile is the legacy Sharp 15-bit set confirmed on the owner's TV`() {
        assertSame(SharpProfiles.LEGACY_SHARP_15BIT, SharpProfiles.DEFAULT)
        assertSame(SharpProfiles.LEGACY_SHARP_15BIT, SharpProfiles.all.first())
    }

    @Test
    fun `unknown or missing profile ids fall back to the default profile`() {
        assertSame(SharpProfiles.DEFAULT, registry.profile(null))
        assertSame(SharpProfiles.DEFAULT, registry.profile("does_not_exist"))
    }

    @Test
    fun `known profile ids select that profile`() {
        SharpProfiles.all.forEach { assertSame(it, registry.profile(it.id)) }
    }

    @Test
    fun `registry rejects duplicate ids and an unregistered default`() {
        assertThrows(IllegalArgumentException::class.java) {
            CommandRegistry(listOf(SharpProfiles.CUSTOM, SharpProfiles.CUSTOM), SharpProfiles.CUSTOM)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CommandRegistry(listOf(SharpProfiles.CUSTOM), SharpProfiles.ROKU_NEC)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CommandRegistry(emptyList(), SharpProfiles.CUSTOM)
        }
    }

    @Test
    fun `profile ids are unique`() {
        assertEquals(SharpProfiles.all.size, SharpProfiles.all.map { it.id }.toSet().size)
    }

    @Test
    fun `within a profile no two buttons share a code`() {
        for (profile in SharpProfiles.all) {
            val duplicates = profile.codes.entries.groupBy { it.value }.filter { it.value.size > 1 }
            assertTrue("${profile.id} reuses a code for ${duplicates.values}", duplicates.isEmpty())
        }
    }

    @Test
    fun `menu and settings are mapped independently and so are OK and play-pause`() {
        for (profile in SharpProfiles.all) {
            val menu = profile.codes[MENU]
            val settings = profile.codes[SETTINGS]
            if (menu != null && settings != null) assertNotEquals(menu, settings)
            val ok = profile.codes[OK]
            val play = profile.codes[PLAY_PAUSE]
            if (ok != null && play != null) assertNotEquals(ok, play)
        }
    }

    @Test
    fun `every built-in code encodes without error`() {
        for (profile in SharpProfiles.all) {
            profile.codes.values.forEach { assertTrue(it.encode().pattern.isNotEmpty()) }
        }
    }

    @Test
    fun `aquos profile carries the published NEC extended codes and leaves unknown keys unmapped`() {
        val codes = SharpProfiles.AQUOS_NEC_EXT.codes
        assertEquals(NecCode(0x007F, 0x0A, true), codes[POWER])
        assertEquals(NecCode(0x007F, 0x1E, true), codes[VOLUME_UP])
        assertEquals(NecCode(0x007F, 0x5F, true), codes[VOLUME_DOWN])
        assertEquals(NecCode(0x007F, 0x57, true), codes[MENU])
        assertEquals(NecCode(0x007F, 0x53, true), codes[SOURCE])
        assertEquals(NecCode(0x007F, 0x5A, true), codes[OK])
        assertEquals(NecCode(0x007F, 0x5E, true), codes[UP])
        assertEquals(NecCode(0x007F, 0x56, true), codes[DOWN])
        assertEquals(NecCode(0x007F, 0x5B, true), codes[LEFT])
        assertEquals(NecCode(0x007F, 0x58, true), codes[RIGHT])
        assertEquals(NecCode(0x007F, 0x4E, true), codes[BACK])
        // No public code exists for these, so they must stay unmapped rather than guessed.
        assertNull(codes[RemoteCommand.MUTE])
        assertNull(codes[SETTINGS])
        assertNull(codes[PLAY_PAUSE])
        assertEquals(listOf(RemoteCommand.MUTE, SETTINGS, PLAY_PAUSE), SharpProfiles.AQUOS_NEC_EXT.unmappedCommands)
        assertTrue(BACK in SharpProfiles.AQUOS_NEC_EXT.approximations)
    }

    @Test
    fun `legacy profile carries the published Sharp 15-bit codes`() {
        val codes = SharpProfiles.LEGACY_SHARP_15BIT.codes
        assertEquals(SharpCode(1, 22), codes[POWER])
        assertEquals(SharpCode(1, 20), codes[VOLUME_UP])
        assertEquals(SharpCode(1, 21), codes[VOLUME_DOWN])
        assertEquals(SharpCode(1, 32), codes[MENU])
        assertEquals(SharpCode(1, 19), codes[SOURCE])
        assertEquals(5, codes.size)
    }

    @Test
    fun `roku profile maps navigation and play-pause but not menu, settings or source`() {
        val codes = SharpProfiles.ROKU_NEC.codes
        assertEquals(NecCode(0x04, 0x08, false), codes[POWER])
        assertEquals(NecCode(0x04, 0x42, false), codes[PLAY_PAUSE])
        assertNull(codes[MENU])
        assertNull(codes[SETTINGS])
        assertNull(codes[SOURCE])
    }

    @Test
    fun `custom profile starts completely empty`() {
        assertTrue(SharpProfiles.CUSTOM.codes.isEmpty())
        assertEquals(14, SharpProfiles.CUSTOM.unmappedCommands.size)
    }

    @Test
    fun `a user override always wins over the profile code`() {
        val override = NecCode(0x007F, 0x11, true)
        assertEquals(override, registry.resolve(SharpProfiles.AQUOS_NEC_EXT, SETTINGS, override))
        assertEquals(override, registry.resolve(SharpProfiles.AQUOS_NEC_EXT, POWER, override))
    }

    @Test
    fun `without an override the profile code is used and unmapped stays null`() {
        assertEquals(NecCode(0x007F, 0x0A, true), registry.resolve(SharpProfiles.AQUOS_NEC_EXT, POWER, null))
        assertNull(registry.resolve(SharpProfiles.AQUOS_NEC_EXT, SETTINGS, null))
        assertFalse(registry.resolve(SharpProfiles.CUSTOM, POWER, null) != null)
    }
}
