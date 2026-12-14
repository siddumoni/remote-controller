package com.siddu.remote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.siddu.remote.R
import com.siddu.remote.fire.FireEntry
import com.siddu.remote.fire.FireEntryKind
import com.siddu.remote.fire.FireLayout
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.ui.theme.PowerRed

@Composable
fun FireCustomizeScreen(
    layout: FireLayout,
    onToggle: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
    onAddApp: (() -> Unit)?,
    onReset: () -> Unit,
    onBack: () -> Unit,
    title: String = "Customize Fire TV",
    description: String = "Switch buttons on or off and use the arrows to reorder. Changes apply to the app screen.",
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader(title, onBack)
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )

        SectionCard("Buttons and hotkeys") {
            layout.entries.forEachIndexed { index, entry ->
                EntryRow(
                    entry = entry,
                    canMoveUp = index > 0,
                    canMoveDown = index < layout.entries.lastIndex,
                    onToggle = { onToggle(entry.id) },
                    onMove = { delta -> onMove(entry.id, delta) },
                    onRemove = { onRemove(entry.id) },
                )
            }
        }

        if (onAddApp != null) {
            Button(onClick = onAddApp, modifier = Modifier.fillMaxWidth()) { Text("Add app hotkey") }
        }
        OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("Reset to default layout") }
    }
}

@Composable
private fun EntryRow(
    entry: FireEntry,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (entry.enabled) Ink else Muted,
            )
            val sub = when (entry.kind) {
                FireEntryKind.PAD -> "Up, down, left, right and OK"
                FireEntryKind.SWIPE -> "Touch pad: swipe to move, tap for OK"
                FireEntryKind.APP -> "App hotkey: ${entry.key}"
                FireEntryKind.BUTTON -> null
            }
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (entry.kind == FireEntryKind.APP) {
            TextButton(onClick = onRemove) { Text("Remove", color = PowerRed) }
        }
        ArrowButton(R.drawable.ic_chevron_up, "Move ${entry.title} up", canMoveUp) { onMove(-1) }
        ArrowButton(R.drawable.ic_chevron_down, "Move ${entry.title} down", canMoveDown) { onMove(1) }
        Switch(checked = entry.enabled, onCheckedChange = { onToggle() })
    }
}

@Composable
internal fun ArrowButton(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = description,
            tint = if (enabled) Ink else Muted.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp),
        )
    }
}
