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
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.widget.WidgetButtons

/** Choose which buttons the Sharp TV home-screen widget shows. */
@Composable
fun WidgetButtonsScreen(
    hidden: Set<String>,
    onToggle: (RemoteCommand) -> Unit,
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
        ScreenHeader("Customize Sharp TV widget", onBack)
        Text(
            "Switch buttons off to remove them from the home-screen widget. The widget keeps its fixed " +
                "layout, so hidden buttons leave their space to the others.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        SectionCard("Widget buttons") {
            WidgetButtons.all.forEach { entry ->
                val shown = entry.command.name !in hidden
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.command.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (shown) Ink else Muted,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = shown, onCheckedChange = { onToggle(entry.command) })
                }
            }
        }
        OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("Show all buttons") }
    }
}
