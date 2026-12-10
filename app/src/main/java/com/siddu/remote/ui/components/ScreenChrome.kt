package com.siddu.remote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import com.siddu.remote.ui.theme.FireOrange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.siddu.remote.ui.theme.Hairline
import com.siddu.remote.ui.theme.Indigo
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted

/** Which remote the main screen is showing. */
enum class RemoteMode { TV, FIRE }

/**
 * The header shared by both remotes. It sits outside the pager, so only the remote content slides;
 * [progress] (0 = Sharp TV, 1 = Fire TV) drives the subtitle, accent colour and tab indicator live.
 */
@Composable
fun RemoteHeader(
    progress: () -> Float,
    onOpenSetup: () -> Unit,
    onModeChange: (RemoteMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = lerp(Indigo, FireOrange, progress().coerceIn(0f, 1f))
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("SIDDU REMOTE", style = MaterialTheme.typography.titleLarge, color = Ink)
                Box {
                    val fire = progress() >= 0.5f
                    Text(
                        if (fire) "Fire TV Stick" else "Sharp TV",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                }
            }
            TextButton(onClick = onOpenSetup) {
                Text("Setup", style = MaterialTheme.typography.labelLarge, color = accent)
            }
        }
        Spacer(Modifier.height(8.dp))
        ModeSwitch(progress, onModeChange)
    }
}

/** Two-segment switch whose indicator follows the pager's swipe position. */
@Composable
fun ModeSwitch(progress: () -> Float, onModeChange: (RemoteMode) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Color.White)
            .border(1.dp, Hairline, shape)
            .padding(4.dp),
    ) {
        val segment = maxWidth / 2
        Box(
            Modifier
                .offset { IntOffset((segment.roundToPx() * progress().coerceIn(0f, 1f)).toInt(), 0) }
                .width(segment)
                .fillMaxHeight()
                .clip(RoundedCornerShape(20.dp))
                .background(lerp(Indigo, FireOrange, progress().coerceIn(0f, 1f))),
        )
        Row(Modifier.fillMaxSize()) {
            Segment("Sharp TV (IR)", 1f - progress().coerceIn(0f, 1f), Modifier.weight(1f)) { onModeChange(RemoteMode.TV) }
            Segment("Fire TV (Wi-Fi)", progress().coerceIn(0f, 1f), Modifier.weight(1f)) { onModeChange(RemoteMode.FIRE) }
        }
    }
}

@Composable
private fun Segment(label: String, selection: Float, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .selectable(selected = selection > 0.5f, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = lerp(Ink, Color.White, selection),
        )
    }
}
