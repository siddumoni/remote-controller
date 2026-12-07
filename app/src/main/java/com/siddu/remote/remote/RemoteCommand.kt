package com.siddu.remote.remote

/**
 * The complete set of remote buttons. Intentionally limited to the 13 required controls:
 * no channel keys, number pad or mute. OK and Play/Pause are distinct, as are Menu and Settings.
 */
enum class RemoteCommand(val label: String, val repeatable: Boolean = false) {
    POWER("Power"),
    VOLUME_UP("Volume +", repeatable = true),
    VOLUME_DOWN("Volume -", repeatable = true),
    MENU("Menu"),
    SETTINGS("Settings"),
    SOURCE("Source"),
    BACK("Back"),
    OK("OK"),
    PLAY_PAUSE("Play/Pause"),
    UP("Up", repeatable = true),
    DOWN("Down", repeatable = true),
    LEFT("Left", repeatable = true),
    RIGHT("Right", repeatable = true);

    companion object {
        fun fromName(name: String?): RemoteCommand? = entries.firstOrNull { it.name == name }
    }
}
