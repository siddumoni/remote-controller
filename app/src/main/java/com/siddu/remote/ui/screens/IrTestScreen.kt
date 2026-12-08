package com.siddu.remote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.siddu.remote.ir.profiles.IrProfile
import com.siddu.remote.ir.protocol.CodeProtocol
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.ui.CalibrationState
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Indigo
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted

@Composable
fun IrTestScreen(
    profile: IrProfile,
    state: CalibrationState,
    onBack: () -> Unit,
    onSelectCommand: (RemoteCommand) -> Unit,
    onSelectProtocol: (CodeProtocol) -> Unit,
    onAddressChange: (String) -> Unit,
    onCommandChange: (String) -> Unit,
    onSendCurrent: () -> Unit,
    onSendEditor: () -> Unit,
    onStep: (Int) -> Unit,
    onToggleScan: () -> Unit,
    onStopScan: () -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
) {
    // Never keep transmitting in the background after leaving this screen.
    DisposableEffect(Unit) { onDispose { onStopScan() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("IR test", onBack)

        Text(
            "Point the phone's IR window (usually the top edge) at the TV from 1 to 2 metres. " +
                "A button is only confirmed once the TV actually reacts.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )

        SectionCard("1. Pick a button") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RemoteCommand.entries.forEach { command ->
                    FilterChip(
                        selected = command == state.command,
                        onClick = { onSelectCommand(command) },
                        label = { Text(command.label) },
                    )
                }
            }
            Text("Profile: ${profile.name}", style = MaterialTheme.typography.labelLarge, color = Ink)
            Text("Current mapping: ${state.current}", style = MaterialTheme.typography.bodyMedium, color = Ink)
            Button(onClick = onSendCurrent, modifier = Modifier.fillMaxWidth()) {
                Text("Send ${state.command.label} (current mapping)")
            }
        }

        SectionCard("2. Try another code") {
            Text(
                "Change the protocol, address or command and send it. Use the arrows to step through commands one at a time until the TV reacts.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CodeProtocol.entries.forEach { protocol ->
                    FilterChip(
                        selected = protocol == state.protocol,
                        onClick = { onSelectProtocol(protocol) },
                        label = { Text(protocol.label) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.address,
                    onValueChange = onAddressChange,
                    label = { Text("Address (hex)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.commandHex,
                    onValueChange = onCommandChange,
                    label = { Text("Command (hex)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = { onStep(-1) }) { Text("Prev") }
                Button(onClick = onSendEditor, modifier = Modifier.weight(1f)) { Text("Send this code") }
                OutlinedButton(onClick = { onStep(1) }) { Text("Next") }
            }
            OutlinedButton(onClick = onToggleScan, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.scanning) "Stop scan" else "Auto-scan from this command (1 every 1.5 s)")
            }
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                Text("Save as ${state.command.label}")
            }
            TextButton(onClick = onClear, enabled = state.hasOverride, modifier = Modifier.fillMaxWidth()) {
                Text("Clear my override for ${state.command.label}", color = if (state.hasOverride) Indigo else Muted)
            }
        }

        state.message?.takeIf { it.isNotEmpty() }?.let { message ->
            Text(message, style = MaterialTheme.typography.bodyMedium, color = Ink, modifier = Modifier.fillMaxWidth())
        }
    }
}
