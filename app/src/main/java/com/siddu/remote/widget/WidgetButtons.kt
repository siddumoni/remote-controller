package com.siddu.remote.widget

import com.siddu.remote.R
import com.siddu.remote.remote.RemoteCommand

/** Maps every button view in the widget layout to the command it transmits. */
object WidgetButtons {
    data class Entry(val viewId: Int, val command: RemoteCommand)

    val all: List<Entry> = listOf(
        Entry(R.id.w_power, RemoteCommand.POWER),
        Entry(R.id.w_volume_up, RemoteCommand.VOLUME_UP),
        Entry(R.id.w_volume_down, RemoteCommand.VOLUME_DOWN),
        Entry(R.id.w_mute, RemoteCommand.MUTE),
        Entry(R.id.w_up, RemoteCommand.UP),
        Entry(R.id.w_down, RemoteCommand.DOWN),
        Entry(R.id.w_left, RemoteCommand.LEFT),
        Entry(R.id.w_right, RemoteCommand.RIGHT),
        Entry(R.id.w_ok, RemoteCommand.OK),
        Entry(R.id.w_menu, RemoteCommand.MENU),
        Entry(R.id.w_settings, RemoteCommand.SETTINGS),
        Entry(R.id.w_source, RemoteCommand.SOURCE),
        Entry(R.id.w_back, RemoteCommand.BACK),
        Entry(R.id.w_play_pause, RemoteCommand.PLAY_PAUSE),
    )
}
