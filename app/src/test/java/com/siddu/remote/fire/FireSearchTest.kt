package com.siddu.remote.fire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FireSearchTest {
    @Test
    fun `youtube opens its results page with an encoded query`() {
        val c = FireSearch.commands("com.amazon.firetv.youtube", "lo-fi & chill")
        assertEquals(
            listOf("am start -a android.intent.action.VIEW -d 'https://www.youtube.com/results?search_query=lo-fi+%26+chill' -p com.amazon.firetv.youtube"),
            c,
        )
    }

    @Test
    fun `global search tries two actions and quotes the query`() {
        val c = FireSearch.commands(null, "it's")
        assertEquals(2, c.size)
        assertTrue(c.all { it.contains("-e query 'it'\\''s'") })
    }

    @Test
    fun `other apps use the search action with their package`() {
        assertEquals(
            listOf("am start -a android.intent.action.SEARCH -e query 'news' -p in.startv.hotstar"),
            FireSearch.commands("in.startv.hotstar", "news"),
        )
    }

    @Test
    fun `blank queries and bad packages produce nothing`() {
        assertTrue(FireSearch.commands(null, "  ").isEmpty())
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
