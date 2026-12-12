package com.siddu.remote.fire

import java.net.URLEncoder

/**
 * Shell commands that open a search on the Fire TV. They go over ADB because the official remote
 * protocol has no search call. Nothing here is verified on real hardware; each target tries its
 * commands in order until one starts an activity.
 */
object FireSearch {
    const val MAX_QUERY = 100
    private const val YOUTUBE = "com.amazon.firetv.youtube"

    fun sanitize(query: String): String =
        query.filter { it >= ' ' && it != '\u007f' }.trim().take(MAX_QUERY)

    private fun quote(text: String) = "'" + text.replace("'", "'\\''") + "'"

    /** Commands to try, most specific first. [packageName] null means the Fire TV's own search. */
    fun commands(packageName: String?, query: String): List<String> {
        val q = sanitize(query)
        if (q.isEmpty()) return emptyList()
        return when {
            packageName == null -> listOf(
                "am start -a android.search.action.GLOBAL_SEARCH -e query ${quote(q)}",
                "am start -a android.intent.action.SEARCH -e query ${quote(q)}",
            )
            !FireApps.isValidPackage(packageName) -> emptyList()
            packageName == YOUTUBE -> listOf(
                "am start -a android.intent.action.VIEW " +
                    "-d ${quote("https://www.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8"))} -p $packageName",
            )
            else -> listOf("am start -a android.intent.action.SEARCH -e query ${quote(q)} -p $packageName")
        }
    }

    /** `am start` prints "Error:" or "Exception" and may still exit 0, so judge by its output too. */
    fun started(output: String): Boolean =
        !output.contains("Error", ignoreCase = true) && !output.contains("Exception", ignoreCase = true)
}
