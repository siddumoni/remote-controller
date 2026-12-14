package com.siddu.remote.ui

/** Only accepts a changed keyboard state once enough polls in a row agree on it. */
object KeyboardDebounce {
    const val SHOW_AFTER = 2
    const val HIDE_AFTER = 3

    /** Returns the state to use and how many polls in a row have disagreed with [current]. */
    fun next(current: Boolean, polled: Boolean, disagreeing: Int): Pair<Boolean, Int> {
        if (polled == current) return current to 0
        val count = disagreeing + 1
        val needed = if (polled) SHOW_AFTER else HIDE_AFTER
        return if (count >= needed) polled to 0 else current to count
    }
}
