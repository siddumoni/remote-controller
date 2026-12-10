package com.siddu.remote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.siddu.remote.R
import com.siddu.remote.remote.TvItem
import com.siddu.remote.remote.TvLayout
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted

@Composable
fun TvCustomizeScreen(
    layout: TvLayout,
    onToggle: (TvItem) -> Unit,
    onMove: (TvItem, Int) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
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
        ScreenHeader("Customize Sharp TV", onBack)
        Text(
            "Switch buttons on or off and use the arrows to reorder them. The home-screen widget keeps its fixed layout.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        SectionCard("Buttons") {
            layout.entries.forEachIndexed { index, entry ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            entry.item.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (entry.enabled) Ink else Muted,
                        )
                        entry.item.subtitle?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                    ArrowButton(R.drawable.ic_chevron_up, "Move ${entry.item.label} up", index > 0) { onMove(entry.item, -1) }
                    ArrowButton(R.drawable.ic_chevron_down, "Move ${entry.item.label} down", index < layout.entries.lastIndex) {
                        onMove(entry.item, 1)
                    }
                    Switch(checked = entry.enabled, onCheckedChange = { onToggle(entry.item) })
                }
            }
        }
        OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("Reset to default layout") }
    }
}
