package com.siddu.remote.ui.components

import kotlin.math.abs

/** Pure gesture rules for the swipe pad, kept apart from Compose so they can be unit tested. */
object SwipeMath {
    const val TAP_MAX_MS = 280L
    /** Touches that begin this soon after the pad moved (keyboard opening, page scrolling) are ignored. */
    const val SETTLE_MS = 450L

    fun keyFor(dx: Float, dy: Float, step: Float): DpadKey? {
        if (abs(dx) < step && abs(dy) < step) return null
        return if (abs(dx) >= abs(dy)) {
            if (dx > 0) DpadKey.RIGHT else DpadKey.LEFT
        } else {
            if (dy > 0) DpadKey.DOWN else DpadKey.UP
        }
    }

    fun isTap(movedPx: Float, slopPx: Float, pressMs: Long, pointers: Int): Boolean =
        pointers == 1 && movedPx <= slopPx && pressMs in 0..TAP_MAX_MS

    fun settled(nowMs: Long, lastMovedMs: Long): Boolean = nowMs - lastMovedMs >= SETTLE_MS
}
