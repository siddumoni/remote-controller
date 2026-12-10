package com.siddu.remote.fire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FireGridTest {

    private fun layoutOf(vararg entries: FireEntry) = FireLayout(entries.toList())
    private fun button(b: FireButton, enabled: Boolean = true) = FireEntry(FireEntryKind.BUTTON, b.name, enabled)
    private val pad = FireEntry(FireEntryKind.PAD, FireLayout.PAD_KEY)

    @Test
    fun `fire button key codes match Android key events`() {
        val expected = mapOf(
            FireButton.HOME to 3, FireButton.BACK to 4, FireButton.UP to 19, FireButton.DOWN to 20,
            FireButton.LEFT to 21, FireButton.RIGHT to 22, FireButton.OK to 23, FireButton.VOLUME_UP to 24,
            FireButton.VOLUME_DOWN to 25, FireButton.MENU to 82, FireButton.PLAY_PAUSE to 85,
            FireButton.REWIND to 89, FireButton.FAST_FORWARD to 90, FireButton.MUTE to 164,
            FireButton.SLEEP to 223, FireButton.WAKE to 224,
        )
        expected.forEach { (button, code) -> assertEquals(button.name, code, button.keyCode) }
        assertEquals(FireButton.entries.size, FireButton.entries.map { it.keyCode }.toSet().size)
    }

    @Test
    fun `navigation keys are excluded from the individually configurable keys`() {
        assertTrue(FireButton.CONFIGURABLE.none { it.isNavigation })
        assertEquals(setOf(FireButton.UP, FireButton.DOWN, FireButton.LEFT, FireButton.RIGHT, FireButton.OK), FireButton.NAVIGATION)
    }

    @Test
    fun `buttons are chunked into rows of three and padded with blanks`() {
        val blocks = FireGrid.blocks(
            layoutOf(button(FireButton.HOME), button(FireButton.BACK), button(FireButton.MENU), button(FireButton.MUTE)),
        )
        assertEquals(2, blocks.size)
        val first = blocks[0] as FireBlock.Row
        val second = blocks[1] as FireBlock.Row
        assertEquals(3, first.cells.count { it != null })
        assertEquals(1, second.cells.count { it != null })
        assertEquals(3, second.cells.size)
        assertNull(second.cells[2])
    }

    @Test
    fun `disabled entries are skipped`() {
        val blocks = FireGrid.blocks(layoutOf(button(FireButton.HOME), button(FireButton.BACK, enabled = false)))
        val row = blocks.single() as FireBlock.Row
        assertEquals(1, row.cells.count { it != null })
    }

    @Test
    fun `the pad splits button runs and keeps the user's order`() {
        val blocks = FireGrid.blocks(layoutOf(button(FireButton.HOME), pad, button(FireButton.BACK)))
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is FireBlock.Row)
        assertEquals(FireBlock.Pad, blocks[1])
        assertTrue(blocks[2] is FireBlock.Row)
    }

    @Test
    fun `the swipe pad is a block in the app but absent from widgets`() {
        val swipe = FireEntry(FireEntryKind.SWIPE, FireLayout.SWIPE_KEY)
        val layout = layoutOf(button(FireButton.HOME), swipe, button(FireButton.BACK))
        assertEquals(listOf(true, true, true), FireGrid.blocks(layout).mapIndexed { i, b -> if (i == 1) b == FireBlock.Swipe else b is FireBlock.Row })
        // Two key rows, plus the D-pad every widget carries.
        assertEquals(2 + 3, FireGrid.widgetRows(layout).size)
    }

    @Test
    fun `widgets always get a d-pad, in front when the layout has none`() {
        val swipeOnly = layoutOf(FireEntry(FireEntryKind.SWIPE, FireLayout.SWIPE_KEY), button(FireButton.HOME))
        val rows = FireGrid.widgetRows(swipeOnly)
        val keys = rows.take(3).flatten().filterNotNull().map { (it.action as FireCellAction.Key).button }
        assertEquals(setOf(FireButton.UP, FireButton.DOWN, FireButton.LEFT, FireButton.RIGHT, FireButton.OK), keys.toSet())
        assertEquals(4, rows.size)
        // A layout with its own pad is not given a second one.
        assertEquals(3 + 1, FireGrid.widgetRows(layoutOf(FireEntry(FireEntryKind.PAD, FireLayout.PAD_KEY), button(FireButton.HOME))).size)
    }

    @Test
    fun `an empty or fully disabled layout produces no blocks`() {
        assertTrue(FireGrid.blocks(layoutOf()).isEmpty())
        assertTrue(FireGrid.blocks(layoutOf(button(FireButton.HOME, enabled = false))).isEmpty())
    }

    @Test
    fun `app hotkeys become app cells with their label`() {
        val blocks = FireGrid.blocks(layoutOf(FireEntry(FireEntryKind.APP, "com.netflix.ninja", true, "Netflix")))
        val cell = (blocks.single() as FireBlock.Row).cells[0]!!
        assertEquals(FireCellAction.App("com.netflix.ninja", "Netflix"), cell.action)
        assertEquals("Netflix", cell.label)
    }

    @Test
    fun `widget rows expand the pad into three rows with the five navigation keys`() {
        val rows = FireGrid.widgetRows(layoutOf(pad))
        assertEquals(3, rows.size)
        val keys = rows.flatten().filterNotNull().map { (it.action as FireCellAction.Key).button }
        assertEquals(setOf(FireButton.UP, FireButton.DOWN, FireButton.LEFT, FireButton.RIGHT, FireButton.OK), keys.toSet())
        assertEquals(FireButton.OK, ((rows[1][1])!!.action as FireCellAction.Key).button)
        rows.forEach { assertEquals(FireGrid.COLUMNS, it.size) }
    }

    @Test
    fun `the default layout renders every enabled entry exactly once`() {
        val rows = FireGrid.widgetRows(FireLayout.DEFAULT)
        val cells = rows.flatten().filterNotNull()
        val nonPad = FireLayout.DEFAULT.visible.count { it.kind != FireEntryKind.PAD && it.kind != FireEntryKind.SWIPE }
        assertEquals(nonPad + 5, cells.size)
        rows.forEach { assertEquals(FireGrid.COLUMNS, it.size) }
    }
}
