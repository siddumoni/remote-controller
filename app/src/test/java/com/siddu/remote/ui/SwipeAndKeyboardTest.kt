package com.siddu.remote.ui

import com.siddu.remote.ui.components.DpadKey
import com.siddu.remote.ui.components.SwipeMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeAndKeyboardTest {
    @Test
    fun `a swipe needs a full step and picks the dominant axis`() {
        assertNull(SwipeMath.keyFor(30f, 10f, 52f))
        assertEquals(DpadKey.RIGHT, SwipeMath.keyFor(60f, 20f, 52f))
        assertEquals(DpadKey.UP, SwipeMath.keyFor(-10f, -70f, 52f))
        assertEquals(DpadKey.DOWN, SwipeMath.keyFor(5f, 90f, 52f))
        assertEquals(DpadKey.LEFT, SwipeMath.keyFor(-80f, 79f, 52f))
    }

    @Test
    fun `only a short single finger press that did not move is a tap`() {
        assertTrue(SwipeMath.isTap(3f, 8f, 120, 1))
        assertFalse(SwipeMath.isTap(3f, 8f, 600, 1))
        assertFalse(SwipeMath.isTap(20f, 8f, 120, 1))
        assertFalse(SwipeMath.isTap(3f, 8f, 120, 2))
    }

    @Test
    fun `touches right after the pad moved are ignored`() {
        assertFalse(SwipeMath.settled(1_000, 800))
        assertTrue(SwipeMath.settled(1_000, 400))
    }

    @Test
    fun `the keyboard state only changes after several polls agree`() {
        var state = false
        var n = 0
        fun poll(v: Boolean) { val r = KeyboardDebounce.next(state, v, n); state = r.first; n = r.second }
        poll(true); assertFalse(state)
        poll(false); assertFalse(state)
        poll(true); poll(true); assertTrue(state)
        poll(false); poll(false); assertTrue(state)
        poll(true); assertTrue(state)
        poll(false); poll(false); poll(false); assertFalse(state)
    }
}
