package com.siddu.remote.fire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FireTextTest {

    @Test
    fun `text becomes a quoted input text command with %s for spaces`() {
        assertEquals("input text 'hello%sworld'", FireText.textCommand("hello world"))
        assertEquals("input text 'it'\\''s'", FireText.textCommand("it's"))
    }

    @Test
    fun `unsupported characters are dropped and empty text sends nothing`() {
        assertNull(FireText.textCommand(""))
        assertNull(FireText.textCommand("é€"))
        assertEquals("input text 'ab'", FireText.textCommand("a%é b".replace(" ", "")))
    }

    @Test
    fun `shell metacharacters stay inside the quotes`() {
        assertEquals("input text 'a;reboot'", FireText.textCommand("a;reboot"))
    }

    @Test
    fun `backspace and enter use the right key codes`() {
        assertEquals("input keyevent 67 67 67", FireText.backspaceCommand(3))
        assertNull(FireText.backspaceCommand(0))
        assertEquals("input keyevent 66", FireText.enterCommand())
    }

    @Test
    fun `diff finds what to delete and what to type`() {
        assertEquals(FireText.Diff(0, "c"), FireText.diff("ab", "abc"))
        assertEquals(FireText.Diff(1, ""), FireText.diff("abc", "ab"))
        assertEquals(FireText.Diff(2, "xy"), FireText.diff("abc", "axy"))
        assertEquals(FireText.Diff(0, ""), FireText.diff("same", "same"))
    }
}
