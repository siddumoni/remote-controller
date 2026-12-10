package com.siddu.remote.widget

import com.siddu.remote.R
import com.siddu.remote.remote.RemoteCommand
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetButtonsTest {

    @Test
    fun `every widget button maps to the correct command`() {
        val expected = mapOf(
            R.id.w_power to RemoteCommand.POWER,
            R.id.w_volume_up to RemoteCommand.VOLUME_UP,
            R.id.w_volume_down to RemoteCommand.VOLUME_DOWN,
            R.id.w_mute to RemoteCommand.MUTE,
            R.id.w_up to RemoteCommand.UP,
            R.id.w_down to RemoteCommand.DOWN,
            R.id.w_left to RemoteCommand.LEFT,
            R.id.w_right to RemoteCommand.RIGHT,
            R.id.w_ok to RemoteCommand.OK,
            R.id.w_menu to RemoteCommand.MENU,
            R.id.w_settings to RemoteCommand.SETTINGS,
            R.id.w_source to RemoteCommand.SOURCE,
            R.id.w_back to RemoteCommand.BACK,
            R.id.w_play_pause to RemoteCommand.PLAY_PAUSE,
        )
        assertEquals(expected, WidgetButtons.all.associate { it.viewId to it.command })
    }

    @Test
    fun `each command appears exactly once and each view id is unique`() {
        assertEquals(RemoteCommand.entries.size, WidgetButtons.all.size)
        assertEquals(RemoteCommand.entries.toSet(), WidgetButtons.all.map { it.command }.toSet())
        assertEquals(WidgetButtons.all.size, WidgetButtons.all.map { it.viewId }.toSet().size)
    }

    @Test
    fun `command extra names round-trip through RemoteCommand`() {
        WidgetButtons.all.forEach {
            assertEquals(it.command, RemoteCommand.fromName(it.command.name))
        }
    }
}
