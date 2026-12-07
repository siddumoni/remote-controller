package com.siddu.remote.ui.components

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.ui.theme.ShadowTint
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val REPEAT_DELAY_MS = 400L
private const val REPEAT_INTERVAL_MS = 130L

/**
 * A remote button with a soft shadow, press animation, subtle haptic tick and, for volume and
 * direction keys, hold-to-repeat (first repeat after 400 ms, then every 130 ms).
 */
@Composable
fun RemoteKey(
    command: RemoteCommand,
    onKey: (RemoteCommand) -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    containerColor: Color = Color.White,
    elevation: Dp = 6.dp,
    repeat: Boolean = command.repeatable,
    content: @Composable BoxScope.() -> Unit,
) {
    val view = LocalView.current
    val currentOnKey by rememberUpdatedState(onKey)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "keyScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (pressed) minOf(elevation, 2.dp) else elevation,
                shape = shape,
                ambientColor = ShadowTint,
                spotColor = ShadowTint,
            )
            .clip(shape)
            .background(containerColor)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = command.label
                onClick(label = command.label) {
                    currentOnKey(command)
                    true
                }
            }
            .pointerInput(command, repeat) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        currentOnKey(command)
                        try {
                            coroutineScope {
                                val repeater = if (repeat) {
                                    launch {
                                        delay(REPEAT_DELAY_MS)
                                        while (isActive) {
                                            currentOnKey(command)
                                            delay(REPEAT_INTERVAL_MS)
                                        }
                                    }
                                } else {
                                    null
                                }
                                tryAwaitRelease()
                                repeater?.cancel()
                            }
                        } finally {
                            pressed = false
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun KeyIcon(@DrawableRes id: Int, tint: Color, size: Dp = 24.dp) {
    Icon(
        painter = painterResource(id),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(size),
    )
}
