package com.siddu.remote.fire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FireSearchTest {
    @Test
    fun `an app search uses the search action with the quoted query and the package`() {
        assertEquals(
            listOf("am start -a android.intent.action.SEARCH -e query 'it'\\''s' -p in.startv.hotstar"),
            FireSearch.commands("in.startv.hotstar", "it's"),
        )
    }

    @Test
    fun `youtube tries the alexa deep link first, then media search, then search`() {
        val c = FireSearch.commands("com.amazon.firetv.youtube", "lo-fi & chill")
        assertEquals(3, c.size)
        assertEquals(
            "am start -a android.intent.action.VIEW -d 'youtube://search?query=lo-fi+%26+chill&isVoice=true' -p com.amazon.firetv.youtube",
            c[0],
        )
        assertTrue(c[1].contains("MEDIA_PLAY_FROM_SEARCH") && c[2].contains("action.SEARCH"))
    }

    @Test
    fun `blank queries and bad packages produce nothing`() {
        assertTrue(FireSearch.commands("in.startv.hotstar", "  ").isEmpty())
        assertTrue(FireSearch.commands("bad pkg; rm -rf", "x").isEmpty())
    }

    @Test
    fun `control characters are dropped and length is capped`() {
        assertEquals("ab", FireSearch.sanitize("a\nb\u0000"))
        assertEquals(FireSearch.MAX_QUERY, FireSearch.sanitize("x".repeat(500)).length)
    }

    @Test
    fun `error output means the activity did not start`() {
        assertFalse(FireSearch.started("Error: Activity not started, unable to resolve Intent"))
        assertTrue(FireSearch.started("Starting: Intent { act=android.intent.action.SEARCH }"))
    }
}
