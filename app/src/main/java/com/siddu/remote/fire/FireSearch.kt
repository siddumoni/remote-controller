package com.siddu.remote.fire

import java.net.URLEncoder

/**
 * Shell commands that open a search on the Fire TV. They go over ADB because the official remote
 * protocol has no search call. Nothing here is verified on real hardware.
 */
object FireSearch {
    private const val YOUTUBE = "com.amazon.firetv.youtube"
    const val MAX_QUERY = 100

    fun sanitize(query: String): String =
        query.filter { it >= ' ' && it != '\u007f' }.trim().take(MAX_QUERY)

    private fun quote(text: String) = "'" + text.replace("'", "'\\''") + "'"

    /**
     * Commands that open [packageName]'s own search for [query]. Apps that declare the standard
     * search action get it with the query as an extra; this is a best guess per app, not a
     * guarantee, because the Fire TV apps don't document a search entry point.
     */
    fun commands(packageName: String, query: String): List<String> {
        val q = sanitize(query)
        if (q.isEmpty() || !FireApps.isValidPackage(packageName)) return emptyList()
        if (packageName == YOUTUBE) {
            return listOf(
                // The deep link Alexa's Fire TV voice search sends to the YouTube app.
                "am start -a android.intent.action.VIEW " +
                    "-d ${quote("youtube://search?query=" + URLEncoder.encode(q, "UTF-8") + "&isVoice=true")} -p $packageName",
                "am start -a android.media.action.MEDIA_PLAY_FROM_SEARCH -e query ${quote(q)} -p $packageName",
                "am start -a android.intent.action.SEARCH -e query ${quote(q)} -p $packageName",
            )
        }
        return listOf("am start -a android.intent.action.SEARCH -e query ${quote(q)} -p $packageName")
    }

    /** `am start` prints "Error:" or "Exception" and may still exit 0, so judge by its output too. */
    fun started(output: String): Boolean =
        !output.contains("Error", ignoreCase = true) && !output.contains("Exception", ignoreCase = true)
}
