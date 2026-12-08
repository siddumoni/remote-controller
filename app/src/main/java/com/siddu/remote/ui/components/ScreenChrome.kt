package com.siddu.remote.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.siddu.remote.ui.theme.Hairline
import com.siddu.remote.ui.theme.Indigo
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted

/** Which remote the main screen is showing. */
enum class RemoteMode { TV, FIRE }

@Composable
fun RemoteHeader(subtitle: String, onOpenSetup: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("SIDDU REMOTE", style = MaterialTheme.typography.titleLarge, color = Ink)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        TextButton(onClick = onOpenSetup) {
            Text("Setup", style = MaterialTheme.typography.labelLarge, color = com.siddu.remote.ui.theme.LocalAccent.current)
        }
    }
}

/** Two-segment switch between the Sharp TV (IR) remote and the Fire TV (Wi-Fi) remote. */
@Composable
fun ModeSwitch(mode: RemoteMode, onModeChange: (RemoteMode) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Color.White)
            .border(1.dp, Hairline, shape)
            .padding(4.dp),
    ) {
        Segment("Sharp TV (IR)", mode == RemoteMode.TV, Modifier.weight(1f)) { onModeChange(RemoteMode.TV) }
        Segment("Fire TV (Wi-Fi)", mode == RemoteMode.FIRE, Modifier.weight(1f)) { onModeChange(RemoteMode.FIRE) }
    }
}

@Composable
private fun Segment(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val background by animateColorAsState(if (selected) com.siddu.remote.ui.theme.LocalAccent.current else Color.Transparent, label = "segment")
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else Ink,
        )
    }
}
