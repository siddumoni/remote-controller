package com.siddu.remote.fire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FireSearchTest {
    @Test
    fun `an app search uses the search action with the quoted query and the package`() {
        assertEquals(
            listOf("am start -a android.intent.action.SEARCH -e query 'it'\\''s' -p com.amazon.firetv.youtube"),
            FireSearch.commands("com.amazon.firetv.youtube", "it's"),
        )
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
