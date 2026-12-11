package com.siddu.remote.ui

import androidx.annotation.DrawableRes
import com.siddu.remote.R
import com.siddu.remote.fire.FireButton

/** Icons for the Fire TV keys. The navigation keys have none (they use arrows and OK). */
object FireIcons {
    @DrawableRes
    fun forButton(button: FireButton): Int? = when (button) {
        FireButton.POWER -> R.drawable.ic_power
        FireButton.HOME -> R.drawable.ic_home
        FireButton.BACK -> R.drawable.ic_back
        FireButton.MENU -> R.drawable.ic_menu
        FireButton.SETTINGS -> R.drawable.ic_settings
        FireButton.PLAY_PAUSE -> R.drawable.ic_play_pause
        FireButton.REWIND -> R.drawable.ic_rewind
        FireButton.FAST_FORWARD -> R.drawable.ic_fast_forward
        FireButton.VOLUME_UP -> R.drawable.ic_volume_up
        FireButton.VOLUME_DOWN -> R.drawable.ic_volume_down
        FireButton.MUTE -> R.drawable.ic_volume_off
        FireButton.SOURCE -> R.drawable.ic_input
        FireButton.SLEEP -> R.drawable.ic_sleep
        FireButton.WAKE -> R.drawable.ic_wake
        FireButton.UP, FireButton.DOWN, FireButton.LEFT, FireButton.RIGHT, FireButton.OK -> null
    }
}
