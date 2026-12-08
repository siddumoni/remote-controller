package com.siddu.remote.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.siddu.remote.R
import com.siddu.remote.ir.profiles.IrProfile
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.remote.SendEvent
import com.siddu.remote.remote.userMessage
import com.siddu.remote.ui.HardwareInfo
import com.siddu.remote.ui.components.KeyIcon
import com.siddu.remote.ui.components.RemoteKey
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Caution
import com.siddu.remote.ui.theme.Indigo
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.ui.theme.Positive
import com.siddu.remote.ui.theme.PowerRed
import com.siddu.remote.ui.theme.ShadowTint

@Composable
fun RemoteScreen(
    hardware: HardwareInfo,
    profile: IrProfile,
    event: SendEvent?,
    onKey: (RemoteCommand) -> Unit,
    onOpenSettings: () -> Unit,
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
        Header(onOpenSettings)
        Spacer(Modifier.height(12.dp))
        StatusPanel(hardware, profile, event)
        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RemoteKey(
                command = RemoteCommand.POWER,
                onKey = onKey,
                modifier = Modifier.size(88.dp),
                containerColor = PowerRed,
                elevation = 10.dp,
            ) { KeyIcon(R.drawable.ic_power, Color.White, 38.dp) }
            VolumePill(onKey)
        }

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillKey(RemoteCommand.MENU, R.drawable.ic_menu, "Menu", onKey, Modifier.weight(1f))
            PillKey(RemoteCommand.SETTINGS, R.drawable.ic_tune, "Settings", onKey, Modifier.weight(1f))
            PillKey(RemoteCommand.SOURCE, R.drawable.ic_input, "Source", onKey, Modifier.weight(1f))
        }

        Spacer(Modifier.height(22.dp))
        DirectionalPad(onKey)

        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillKey(RemoteCommand.BACK, R.drawable.ic_back, "Back", onKey, Modifier.weight(1f))
            PillKey(RemoteCommand.PLAY_PAUSE, R.drawable.ic_play_pause, "Play/Pause", onKey, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("SIDDU REMOTE", style = MaterialTheme.typography.titleLarge, color = Ink)
            Text("Sharp TV", style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        TextButton(onClick = onOpenSettings) {
            Text("Setup", style = MaterialTheme.typography.labelLarge, color = Indigo)
        }
    }
}

@Composable
private fun StatusPanel(hardware: HardwareInfo, profile: IrProfile, event: SendEvent?) {
    val (hardwareText, hardwareColor) = when (hardware.available) {
        null -> "Checking" to Muted
        true -> "Available" to Positive
        false -> "Not available" to PowerRed
    }
    val eventText = event?.result?.userMessage().orEmpty()
    val statusText = eventText.ifEmpty {
        when (hardware.available) {
            null -> "Checking IR hardware"
            true -> "Ready to transmit"
            false -> "No IR transmitter found"
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            StatusRow("IR hardware", hardwareText, hardwareColor)
            Spacer(Modifier.height(6.dp))
            StatusRow("IR status", statusText, if (hardware.available == false) Caution else Ink)
            Spacer(Modifier.height(6.dp))
            StatusRow("TV profile", profile.name, Ink)
            Spacer(Modifier.height(10.dp))
            Text(
                "Infrared is one-way, so this app cannot tell whether the TV received a button.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = Muted,
            modifier = Modifier.padding(end = 12.dp).size(width = 86.dp, height = 20.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun VolumePill(onKey: (RemoteCommand) -> Unit) {
    Surface(
        shape = RoundedCornerShape(44.dp),
        color = Color.White,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RemoteKey(
                command = RemoteCommand.VOLUME_DOWN,
                onKey = onKey,
                modifier = Modifier.size(64.dp),
                containerColor = Color.Transparent,
                elevation = 0.dp,
            ) { KeyIcon(R.drawable.ic_minus, Ink, 26.dp) }
            Text(
                "VOL",
                style = MaterialTheme.typography.labelLarge,
                color = Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            RemoteKey(
                command = RemoteCommand.VOLUME_UP,
                onKey = onKey,
                modifier = Modifier.size(64.dp),
                containerColor = Color.Transparent,
                elevation = 0.dp,
            ) { KeyIcon(R.drawable.ic_plus, Ink, 26.dp) }
        }
    }
}

@Composable
private fun PillKey(
    command: RemoteCommand,
    @DrawableRes icon: Int,
    label: String,
    onKey: (RemoteCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    RemoteKey(
        command = command,
        onKey = onKey,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(29.dp),
        elevation = 4.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KeyIcon(icon, Ink, 20.dp)
            Text(label, style = MaterialTheme.typography.labelLarge, color = Ink, maxLines = 1)
        }
    }
}

@Composable
private fun DirectionalPad(onKey: (RemoteCommand) -> Unit) {
    Box(
        modifier = Modifier
            .size(272.dp)
            .shadow(12.dp, CircleShape, ambientColor = ShadowTint, spotColor = ShadowTint)
            .background(
                Brush.radialGradient(listOf(Color.White, Color(0xFFEEF0F7))),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        RemoteKey(
            command = RemoteCommand.UP,
            onKey = onKey,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(72.dp),
            containerColor = Color.Transparent,
            elevation = 0.dp,
        ) { KeyIcon(R.drawable.ic_chevron_up, Ink, 34.dp) }
        RemoteKey(
            command = RemoteCommand.DOWN,
            onKey = onKey,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).size(72.dp),
            containerColor = Color.Transparent,
            elevation = 0.dp,
        ) { KeyIcon(R.drawable.ic_chevron_down, Ink, 34.dp) }
        RemoteKey(
            command = RemoteCommand.LEFT,
            onKey = onKey,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(72.dp),
            containerColor = Color.Transparent,
            elevation = 0.dp,
        ) { KeyIcon(R.drawable.ic_chevron_left, Ink, 34.dp) }
        RemoteKey(
            command = RemoteCommand.RIGHT,
            onKey = onKey,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).size(72.dp),
            containerColor = Color.Transparent,
            elevation = 0.dp,
        ) { KeyIcon(R.drawable.ic_chevron_right, Ink, 34.dp) }
        RemoteKey(
            command = RemoteCommand.OK,
            onKey = onKey,
            modifier = Modifier.size(96.dp),
            containerColor = Indigo,
            elevation = 8.dp,
        ) {
            Text("OK", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}
