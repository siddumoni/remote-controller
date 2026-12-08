package com.siddu.remote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Offset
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

/** Touch pad: swipe to move (a long swipe sends several moves), tap for OK. */
@Composable
fun SwipePad(onKey: (DpadKey) -> Unit, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(onKey)
    val haptic = LocalHapticFeedback.current
    val step = with(LocalDensity.current) { 44.dp.toPx() }
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(LocalAccentSoft.current, shape)
            .border(2.dp, accent, shape)
            .semantics { contentDescription = "Swipe pad. Swipe to move, tap for OK" }
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    current(DpadKey.OK)
                })
            }
            .pointerInput(step) {
                var acc = Offset.Zero
                detectDragGestures(
                    onDragStart = { acc = Offset.Zero },
                    onDrag = { change, amount ->
                        change.consume()
                        acc += amount
                        if (abs(acc.x) >= step || abs(acc.y) >= step) {
                            val key = if (abs(acc.x) >= abs(acc.y)) {
                                if (acc.x > 0) DpadKey.RIGHT else DpadKey.LEFT
                            } else {
                                if (acc.y > 0) DpadKey.DOWN else DpadKey.UP
                            }
                            acc = Offset.Zero
                            current(key)
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("Swipe to move  ·  Tap for OK", style = MaterialTheme.typography.labelLarge, color = Muted)
    }
}
