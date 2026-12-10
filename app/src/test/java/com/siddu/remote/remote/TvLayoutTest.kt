package com.siddu.remote.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TvLayoutTest {

    private val default = TvLayout.DEFAULT

    @Test
    fun `default layout is the original remote plus Mute`() {
        assertEquals(
            listOf(
                TvBlock.PowerVolume(power = true, volume = true),
                TvBlock.Buttons(listOf(TvItem.MENU, TvItem.SETTINGS, TvItem.SOURCE)),
                TvBlock.Pad,
                TvBlock.Buttons(listOf(TvItem.BACK, TvItem.PLAY_PAUSE, TvItem.MUTE)),
            ),
            default.blocks(),
        )
    }

    @Test
    fun `hidden items disappear and the swipe pad can be turned on`() {
        val layout = default.toggled(TvItem.MENU).toggled(TvItem.SWIPE)
        assertEquals(TvBlock.Buttons(listOf(TvItem.SETTINGS, TvItem.SOURCE)), layout.blocks()[1])
        assertTrue(TvBlock.Swipe in layout.blocks())
    }

    @Test
    fun `power or volume alone get their own block`() {
        val noVolume = default.toggled(TvItem.VOLUME).blocks().first()
        assertEquals(TvBlock.PowerVolume(power = true, volume = false), noVolume)
        val noPower = default.toggled(TvItem.POWER).blocks().first()
        assertEquals(TvBlock.PowerVolume(power = false, volume = true), noPower)
    }

    @Test
    fun `power and volume that are not neighbours are shown separately`() {
        val layout = default.moved(TvItem.VOLUME, 2)
        val firsts = layout.blocks().filterIsInstance<TvBlock.PowerVolume>()
        assertEquals(listOf(TvBlock.PowerVolume(true, false), TvBlock.PowerVolume(false, true)), firsts)
    }

    @Test
    fun `more than three buttons wrap into rows`() {
        val layout = TvLayout(TvItem.BUTTONS.map { TvEntry(it) })
        val rows = layout.blocks().filterIsInstance<TvBlock.Buttons>()
        assertEquals(listOf(3, 3), rows.map { it.items.size })
    }

    @Test
    fun `moving swaps neighbours and ignores out of range moves`() {
        val moved = default.moved(TvItem.MENU, 1)
        assertEquals(TvItem.SETTINGS, moved.entries[2].item)
        assertEquals(default, default.moved(TvItem.POWER, -1))
        assertEquals(default, default.moved(default.entries.last().item, 1))
    }

    @Test
    fun `serialize round trips and bad data falls back`() {
        val edited = default.toggled(TvItem.SOURCE).moved(TvItem.BACK, -2)
        assertEquals(edited, TvLayout.deserialize(edited.serialize()))
        assertSame(default, TvLayout.deserialize(null))
        assertSame(default, TvLayout.deserialize("junk"))
    }

    @Test
    fun `items missing from old data are added back`() {
        val restored = TvLayout.deserialize("POWER\t1\nMENU\t0")
        assertEquals(TvItem.entries.size, restored.entries.size)
        assertFalse(restored.entries.first { it.item == TvItem.MENU }.enabled)
        assertTrue(restored.entries.first { it.item == TvItem.PAD }.enabled)
    }
}
