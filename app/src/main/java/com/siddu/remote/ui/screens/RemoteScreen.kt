package com.siddu.remote.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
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
import com.siddu.remote.R
import com.siddu.remote.ir.profiles.IrProfile
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.remote.TvBlock
import com.siddu.remote.remote.TvItem
import com.siddu.remote.remote.TvLayout
import com.siddu.remote.ui.components.SwipePad
import com.siddu.remote.remote.SendEvent
import com.siddu.remote.remote.userMessage
import com.siddu.remote.ui.HardwareInfo
import com.siddu.remote.ui.components.Dpad
import com.siddu.remote.ui.components.DpadKey
import com.siddu.remote.ui.components.KeyIcon
import com.siddu.remote.ui.components.RemoteKey
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Caution
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.ui.theme.Positive
import com.siddu.remote.ui.theme.PowerRed

@Composable
fun RemoteScreen(
    hardware: HardwareInfo,
    profile: IrProfile,
    layout: TvLayout,
    event: SendEvent?,
    onKey: (RemoteCommand) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.White, Canvas)))
            .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal + androidx.compose.foundation.layout.WindowInsetsSides.Bottom))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(4.dp))
        StatusPanel(hardware, profile, event)
        Spacer(Modifier.height(22.dp))

        for (block in layout.blocks()) {
            when (block) {
                is TvBlock.PowerVolume -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (block.power && block.volume) Arrangement.SpaceBetween else Arrangement.Center,
                    ) {
                        if (block.power) {
                            RemoteKey(
                                command = RemoteCommand.POWER,
                                onKey = onKey,
                                modifier = Modifier.size(104.dp),
                                containerColor = PowerRed,
                                elevation = 10.dp,
                            ) { KeyIcon(R.drawable.ic_power, Color.White, 44.dp) }
                        }
                        if (block.volume) VolumePill(onKey)
                    }
                    Spacer(Modifier.height(18.dp))
                }

                is TvBlock.Buttons -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (item in block.items) {
                            val (command, icon) = tvButton(item)
                            PillKey(command, icon, item.label, onKey, Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }

                TvBlock.Pad -> {
                    Dpad(onKey = { onKey(it.toCommand()) })
                    Spacer(Modifier.height(22.dp))
                }

                TvBlock.Swipe -> {
                    SwipePad(onKey = { onKey(it.toCommand()) })
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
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
internal fun StatusRow(label: String, value: String, valueColor: Color) {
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

/** Volume as a tall vertical pill: + on top, - below. */
@Composable
private fun VolumePill(onKey: (RemoteCommand) -> Unit) {
    Surface(
        shape = RoundedCornerShape(48.dp),
        color = Color.White,
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RemoteKey(
                command = RemoteCommand.VOLUME_UP,
                onKey = onKey,
                modifier = Modifier.size(72.dp),
                containerColor = Color.Transparent,
                elevation = 0.dp,
            ) { KeyIcon(R.drawable.ic_plus, Ink, 28.dp) }
            Text(
                "VOL",
                style = MaterialTheme.typography.labelLarge,
                color = Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 2.dp),
            )
            RemoteKey(
                command = RemoteCommand.VOLUME_DOWN,
                onKey = onKey,
                modifier = Modifier.size(72.dp),
                containerColor = Color.Transparent,
                elevation = 0.dp,
            ) { KeyIcon(R.drawable.ic_minus, Ink, 28.dp) }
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

private fun DpadKey.toCommand(): RemoteCommand = when (this) {
    DpadKey.UP -> RemoteCommand.UP
    DpadKey.DOWN -> RemoteCommand.DOWN
    DpadKey.LEFT -> RemoteCommand.LEFT
    DpadKey.RIGHT -> RemoteCommand.RIGHT
    DpadKey.OK -> RemoteCommand.OK
}

private fun tvButton(item: TvItem): Pair<RemoteCommand, Int> = when (item) {
    TvItem.MUTE -> RemoteCommand.MUTE to R.drawable.ic_volume_off
    TvItem.MENU -> RemoteCommand.MENU to R.drawable.ic_menu
    TvItem.SETTINGS -> RemoteCommand.SETTINGS to R.drawable.ic_tune
    TvItem.SOURCE -> RemoteCommand.SOURCE to R.drawable.ic_input
    TvItem.BACK -> RemoteCommand.BACK to R.drawable.ic_back
    else -> RemoteCommand.PLAY_PAUSE to R.drawable.ic_play_pause
}
