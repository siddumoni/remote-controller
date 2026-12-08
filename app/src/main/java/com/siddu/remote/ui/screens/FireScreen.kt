package com.siddu.remote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.siddu.remote.fire.FireBlock
import com.siddu.remote.fire.FireButton
import com.siddu.remote.fire.FireCell
import com.siddu.remote.fire.FireCellAction
import com.siddu.remote.fire.FireEvent
import com.siddu.remote.fire.FireGrid
import com.siddu.remote.fire.FireLayout
import com.siddu.remote.fire.FireResult
import com.siddu.remote.fire.userMessage
import com.siddu.remote.ui.components.Dpad
import com.siddu.remote.ui.components.DpadKey
import com.siddu.remote.ui.components.KeySurface
import com.siddu.remote.ui.components.ModeSwitch
import com.siddu.remote.ui.components.RemoteHeader
import com.siddu.remote.ui.components.RemoteMode
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Caution
import com.siddu.remote.ui.theme.Indigo
import com.siddu.remote.ui.theme.IndigoSoft
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.ui.theme.Positive

@Composable
fun FireScreen(
    layout: FireLayout,
    endpoint: String,
    event: FireEvent?,
    mode: RemoteMode,
    onModeChange: (RemoteMode) -> Unit,
    onPress: (FireButton) -> Unit,
    onLaunch: (packageName: String, label: String) -> Unit,
    onOpenSetup: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.White, Canvas)))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RemoteHeader("Fire TV Stick", onOpenSetup)
        Spacer(Modifier.height(8.dp))
        ModeSwitch(mode, onModeChange)
        Spacer(Modifier.height(14.dp))
        FireStatusPanel(endpoint, event)
        Spacer(Modifier.height(22.dp))

        val blocks = FireGrid.blocks(layout)
        if (blocks.isEmpty()) {
            Text(
                "No buttons are enabled. Open Setup, then Customize, to choose your buttons.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 32.dp),
            )
        }
        for (block in blocks) {
            when (block) {
                FireBlock.Pad -> {
                    Dpad(onKey = { key ->
                        onPress(
                            when (key) {
                                DpadKey.UP -> FireButton.UP
                                DpadKey.DOWN -> FireButton.DOWN
                                DpadKey.LEFT -> FireButton.LEFT
                                DpadKey.RIGHT -> FireButton.RIGHT
                                DpadKey.OK -> FireButton.OK
                            },
                        )
                    })
                    Spacer(Modifier.height(18.dp))
                }

                is FireBlock.Row -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (cell in block.cells) {
                            if (cell == null) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                FireKeyCell(cell, onPress, onLaunch, Modifier.weight(1f))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FireKeyCell(
    cell: FireCell,
    onPress: (FireButton) -> Unit,
    onLaunch: (String, String) -> Unit,
    modifier: Modifier,
) {
    val action = cell.action
    val isApp = action is FireCellAction.App
    KeySurface(
        label = cell.description,
        repeat = (action as? FireCellAction.Key)?.button?.repeatable == true,
        onPress = {
            when (action) {
                is FireCellAction.Key -> onPress(action.button)
                is FireCellAction.App -> onLaunch(action.packageName, action.label)
            }
        },
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(29.dp),
        containerColor = if (isApp) IndigoSoft else Color.White,
        elevation = 4.dp,
    ) {
        Text(
            cell.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (isApp) Indigo else Ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun FireStatusPanel(endpoint: String, event: FireEvent?) {
    val result = event?.result
    val statusText = result?.userMessage()?.ifEmpty { null }
        ?: if (endpoint.isEmpty()) "Open Setup and enter your Fire TV's IP address" else "Ready"
    val statusColor = when (result) {
        is FireResult.Done -> Positive
        null -> Ink
        else -> Caution
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            StatusRow("Fire TV", endpoint.ifEmpty { "Not set up" }, Ink)
            Spacer(Modifier.height(6.dp))
            StatusRow("Status", statusText, statusColor)
            Spacer(Modifier.height(10.dp))
            Text(
                "Sends keys over your Wi-Fi using ADB. It cannot see what is on the TV screen.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}
