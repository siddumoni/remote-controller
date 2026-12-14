package com.siddu.remote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.siddu.remote.BuildConfig
import com.siddu.remote.R
import com.siddu.remote.ir.profiles.IrProfile
import com.siddu.remote.ui.HardwareInfo
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Caution
import com.siddu.remote.ui.theme.Hairline
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.ui.theme.Positive
import com.siddu.remote.ui.theme.PowerRed
import androidx.compose.material3.Icon

@Composable
fun SettingsScreen(
    hardware: HardwareInfo,
    profiles: List<IrProfile>,
    selected: IrProfile,
    onSelectProfile: (IrProfile) -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenFireSetup: () -> Unit,
    onOpenTvCustomize: () -> Unit,
    onOpenWidgetCustomize: () -> Unit,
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
        ScreenHeader("Setup", onBack)

        SectionCard("IR hardware") {
            val (text, color) = when (hardware.available) {
                null -> "Checking" to Muted
                true -> "Detected" to Positive
                false -> "No IR transmitter detected" to PowerRed
            }
            InfoLine("Transmitter", text, color)
            InfoLine(
                "Carrier frequencies",
                if (hardware.ranges.isEmpty()) {
                    if (hardware.available == true) "Not reported by the phone" else "Unavailable"
                } else {
                    hardware.ranges.joinToString("\n")
                },
            )
            Text(
                "Both Sharp protocols here use a 38 kHz carrier. Codes outside the phone's range are rejected rather than sent wrong.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }

        SectionCard("Sharp IR profile") {
            Text(
                "Sharp TVs do not all share one code set. Pick a profile, test it on the IR test screen, and switch if the TV does not react.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            profiles.forEachIndexed { index, profile ->
                if (index > 0) HorizontalDivider(color = Hairline)
                ProfileRow(profile, profile.id == selected.id) { onSelectProfile(profile) }
            }
        }

        SectionCard("IR test and calibration") {
            Text(
                "Send any single button to your TV, change a code, or step through commands to find the ones your TV uses. Overrides apply to the app and the widget.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            Button(onClick = onOpenCalibration, modifier = Modifier.fillMaxWidth()) {
                Text("Open IR test")
            }
        }

        SectionCard("Sharp TV buttons") {
            Text(
                "Choose which buttons the Sharp TV remote shows, and their order.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            Button(onClick = onOpenTvCustomize, modifier = Modifier.fillMaxWidth()) {
                Text("Customize Sharp TV buttons")
            }
            OutlinedButton(onClick = onOpenWidgetCustomize, modifier = Modifier.fillMaxWidth()) {
                Text("Customize Sharp TV widget")
            }
        }

        SectionCard("Fire TV remote") {
            Text(
                "Control your Fire TV Stick over Wi-Fi: choose your buttons, add app hotkeys, and use a separate Fire TV widget.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            Button(onClick = onOpenFireSetup, modifier = Modifier.fillMaxWidth()) {
                Text("Open Fire TV setup")
            }
        }

        SectionCard("Home-screen widgets") {
            Text(
                "1. Touch and hold an empty spot on your home screen.\n" +
                    "2. Choose Widgets and find Siddu TV Remote (IR) or Siddu Fire TV Remote (Wi-Fi).\n" +
                    "3. Drag it to the home screen and resize it if you like.\n" +
                    "4. Tap any button: it transmits directly without opening the app.\n\n" +
                    "If a button shows a message instead of transmitting, that button has no code in the current profile yet; assign one on the IR test screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
            )
        }

        SectionCard("About") {
            InfoLine("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            Text(
                "Siddu Remote has no ads, no analytics and no account, and talks to no server on the internet. " +
                    "It uses your phone's infrared blaster for the Sharp TV and your home Wi-Fi for the Fire TV.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
            )
            Text(
                "Built-in codes come from public community databases and have not been verified on your television until you test them.",
                style = MaterialTheme.typography.bodySmall,
                color = Caution,
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = Ink, modifier = Modifier.size(24.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
internal fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, valueColor: Color = Ink) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = Muted,
            modifier = Modifier.size(width = 130.dp, height = 22.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ProfileRow(profile: IrProfile, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(end = 12.dp, top = 2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(profile.name, style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(profile.description, style = MaterialTheme.typography.bodySmall, color = Ink)
            Text("Source: ${profile.evidence}", style = MaterialTheme.typography.bodySmall, color = Muted)
            if (profile.unmappedCommands.isNotEmpty()) {
                Text(
                    "No code yet for: " + profile.unmappedCommands.joinToString { it.label },
                    style = MaterialTheme.typography.bodySmall,
                    color = Caution,
                )
            }
        }
    }
}
