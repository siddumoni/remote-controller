package com.siddu.remote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.siddu.remote.ui.theme.LocalAccent
import com.siddu.remote.ui.theme.LocalAccentSoft
import com.siddu.remote.ui.theme.Muted
import kotlin.math.abs

/**
 * Touch pad: swipe to move (a long swipe sends several moves), a short tap for OK.
 * It ignores touches that are probably not meant for it: a second finger, a press that lingered, a
 * touch that stopped a scrolling page, and anything that starts while the pad is still moving
 * because the keyboard opened or the page was scrolling.
 */
@Composable
fun SwipePad(onKey: (DpadKey) -> Unit, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(onKey)
    val haptic = LocalHapticFeedback.current
    val step = with(LocalDensity.current) { 52.dp.toPx() }
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(32.dp)
    val lastMoved = androidx.compose.runtime.remember { longArrayOf(0L) }
    val lastPos = androidx.compose.runtime.remember { floatArrayOf(Float.NaN, Float.NaN) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .onGloballyPositioned { c ->
                val p = c.positionInRoot()
                if (abs(p.x - lastPos[0]) > 0.5f || abs(p.y - lastPos[1]) > 0.5f || lastPos[0].isNaN()) {
                    lastMoved[0] = android.os.SystemClock.uptimeMillis()
                }
                lastPos[0] = p.x
                lastPos[1] = p.y
            }
            .background(LocalAccentSoft.current, shape)
            .border(2.dp, accent, shape)
            .semantics { contentDescription = "Swipe pad. Swipe to move, tap for OK" }
            .pointerInput(step) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val ignored = !SwipeMath.settled(down.uptimeMillis, lastMoved[0])
                    var origin = down.position
                    var swiped = false
                    var multi = false
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1) multi = true
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        if (!ignored && !multi) {
                            val d = change.position - origin
                            val key = SwipeMath.keyFor(d.x, d.y, step)
                            if (key != null) {
                                swiped = true
                                origin = change.position
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                current(key)
                            }
                            if (swiped || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                change.consume()
                            }
                        }
                        if (change.changedToUp()) {
                            val moved = (change.position - down.position).getDistance()
                            if (!ignored && !swiped &&
                                SwipeMath.isTap(moved, viewConfiguration.touchSlop, change.uptimeMillis - down.uptimeMillis, if (multi) 2 else 1)
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                current(DpadKey.OK)
                            }
                            break
                        }
                        if (!change.pressed) break
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("Swipe to move  ·  Tap for OK", style = MaterialTheme.typography.labelLarge, color = Muted)
    }
}
