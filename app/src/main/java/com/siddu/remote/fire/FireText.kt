package com.siddu.remote.fire

/** Builds shell commands for typing on the Fire TV. Only printable ASCII can be typed this way. */
object FireText {
    const val MAX_CHUNK = 120
    const val KEY_BACKSPACE = 67
    const val KEY_ENTER = 66

    fun sanitize(text: String): String = text.filter { it in ' '..'~' && it != '%' }.take(MAX_CHUNK)

    /** `input text '...'` with spaces as %s and single quotes escaped; null if nothing typeable. */
    fun textCommand(text: String): String? {
        val clean = sanitize(text)
        if (clean.isEmpty()) return null
        return "input text '" + clean.replace("'", "'\\''").replace(" ", "%s") + "'"
    }

    fun backspaceCommand(count: Int): String? {
        if (count <= 0) return null
        return "input keyevent " + List(count.coerceAtMost(40)) { KEY_BACKSPACE }.joinToString(" ")
    }

    fun enterCommand(): String = "input keyevent $KEY_ENTER"

    /** What to send so a field that shows [sent] ends up showing [current]. */
    data class Diff(val backspaces: Int, val text: String)

    fun diff(sent: String, current: String): Diff {
        var p = 0
        while (p < sent.length && p < current.length && sent[p] == current[p]) p++
        return Diff(sent.length - p, current.substring(p))
    }
}
