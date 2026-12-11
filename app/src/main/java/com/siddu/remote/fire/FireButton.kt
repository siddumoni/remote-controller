package com.siddu.remote.fire

/**
 * Fire TV keys sent as Android key events (`input keyevent <code>`).
 * [glyph] is the short text used on widget buttons.
 */
enum class FireButton(
    val label: String,
    val glyph: String,
    val keyCode: Int,
    val repeatable: Boolean = false,
) {
    POWER("Power", "Power", 26),
    SLEEP("Sleep", "Sleep", 223),
    WAKE("Wake", "Wake", 224),
    HOME("Home", "Home", 3),
    BACK("Back", "Back", 4),
    MENU("Menu", "Menu", 82),
    SETTINGS("Settings", "Settings", 176),
    PLAY_PAUSE("Play/Pause", "Play", 85),
    REWIND("Rewind", "<<", 89, repeatable = true),
    FAST_FORWARD("Fast forward", ">>", 90, repeatable = true),
    VOLUME_UP("Volume +", "Vol +", 24, repeatable = true),
    VOLUME_DOWN("Volume -", "Vol -", 25, repeatable = true),
    MUTE("Mute", "Mute", 164),
    /** Sharp TV input select, sent by IR (178 is only the stick-side fallback). */
    SOURCE("Source", "Source", 178),
    UP("Up", "▲", 19, repeatable = true),
    DOWN("Down", "▼", 20, repeatable = true),
    LEFT("Left", "◀", 21, repeatable = true),
    RIGHT("Right", "▶", 22, repeatable = true),
    OK("OK", "OK", 23);

    val isNavigation: Boolean get() = this in NAVIGATION

    companion object {
        /** The five keys that make up the navigation pad. */
        val NAVIGATION: Set<FireButton> = setOf(UP, DOWN, LEFT, RIGHT, OK)

        /** Keys that can be shown, hidden and reordered individually. */
        val CONFIGURABLE: List<FireButton> = entries.filter { it !in NAVIGATION }

        fun fromName(name: String?): FireButton? = entries.firstOrNull { it.name == name }
    }
}
