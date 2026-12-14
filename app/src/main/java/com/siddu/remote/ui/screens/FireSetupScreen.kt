package com.siddu.remote.ui.screens

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Caution
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.ui.theme.Positive

private const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
private const val LOCAL_NETWORK_MIN_SDK = 37

@Composable
fun FireSetupScreen(
    savedEndpoint: String,
    message: String?,
    onSaveAndTest: (String) -> Unit,
    onCustomize: () -> Unit,
    onCustomizeWidget: () -> Unit,
    found: List<String>,
    scanning: Boolean,
    paired: Boolean,
    onScan: () -> Unit,
    onChooseHost: (String) -> Unit,
    onShowPin: () -> Unit,
    onPair: (String) -> Unit,
    onUnpair: () -> Unit,
    fastOn: Boolean,
    onEnableFast: () -> Unit,
    onDisableFast: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val permissionRequired = Build.VERSION.SDK_INT >= LOCAL_NETWORK_MIN_SDK
    var granted by rememberSaveable { mutableStateOf(!permissionRequired) }
    LifecycleResumeEffect(Unit) {
        granted = !permissionRequired ||
            ContextCompat.checkSelfPermission(context, LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    var field by rememberSaveable(savedEndpoint) { mutableStateOf(savedEndpoint) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("Fire TV setup", onBack)

        androidx.compose.runtime.LaunchedEffect(granted) {
            if (granted && savedEndpoint.isEmpty()) onScan()
        }
        var pin by rememberSaveable { mutableStateOf("") }
        SectionCard("Pair like the Fire TV app (recommended)") {
            Text(
                if (paired) "Paired. Buttons use the Fire TV's own remote service, with no ADB." else
                    "No debugging needed: find your Fire TV, show a PIN on the TV, and type it here.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (paired) Positive else Ink,
            )
            OutlinedButton(onClick = onScan, enabled = !scanning, modifier = Modifier.fillMaxWidth()) {
                Text(if (scanning) "Looking..." else "Find my Fire TV")
            }
            found.forEach { host ->
                OutlinedButton(onClick = { onChooseHost(host) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (host == savedEndpoint) "$host (selected)" else host)
                }
            }
            if (savedEndpoint.isNotEmpty()) {
                Text("Fire TV: $savedEndpoint", style = MaterialTheme.typography.bodySmall, color = Muted)
                Button(onClick = onShowPin, modifier = Modifier.fillMaxWidth()) { Text("Show PIN on TV") }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(4) },
                    label = { Text("4-digit PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { onPair(pin) }, enabled = pin.length == 4, modifier = Modifier.fillMaxWidth()) {
                    Text("Pair")
                }
            }
            if (paired) {
                OutlinedButton(onClick = onUnpair, modifier = Modifier.fillMaxWidth()) { Text("Unpair") }
            }
            message?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink)
            }
        }

        SectionCard("Optional: ADB debugging (power, volume, typing, fast mode)") {
            Text(
                "Settings > My Fire TV > About: select the device name (Fire TV Stick) seven times to unlock developer options. " +
                    "Then Settings > My Fire TV > Developer options > ADB debugging: On.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
            )
            Text(
                "Find the IP address under Settings > My Fire TV > About > Network. The phone and Fire TV must be on the same Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }

        if (permissionRequired) {
            SectionCard("Allow local network access") {
                Text(
                    if (granted) "Allowed: the app can reach devices on your Wi-Fi." else
                        "Android 17 blocks apps from reaching devices on your Wi-Fi until you allow this.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (granted) Positive else Caution,
                )
                if (!granted) {
                    Button(
                        onClick = { launcher.launch(LOCAL_NETWORK_PERMISSION) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Allow local network access") }
                }
            }
        }

        SectionCard(if (permissionRequired) "3. Connect" else "2. Connect") {
            OutlinedTextField(
                value = field,
                onValueChange = { field = it },
                label = { Text("Fire TV IP address") },
                placeholder = { Text("192.168.1.20") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { onSaveAndTest(field) }, modifier = Modifier.fillMaxWidth()) {
                Text("Save and test connection")
            }
            Text(
                "The first time, the TV shows an \"Allow USB debugging?\" prompt. Tick Always allow, then OK.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            message?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink)
            }
        }

        SectionCard("Fast mode") {
            Text(
                "Sends buttons much faster by skipping the Fire TV's slow key command. It needs a working " +
                    "connection first. Experimental: if a button stops working, turn it off.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            if (fastOn) {
                OutlinedButton(onClick = onDisableFast, modifier = Modifier.fillMaxWidth()) { Text("Fast mode is ON - turn off") }
            } else {
                Button(onClick = onEnableFast, modifier = Modifier.fillMaxWidth()) { Text("Enable fast mode") }
            }
        }

        SectionCard("Customize") {
            Text(
                "Choose which buttons you want, reorder them, and add hotkeys for apps like YouTube or Hotstar. " +
                    "The Fire TV widget has its own layout.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            OutlinedButton(onClick = onCustomize, modifier = Modifier.fillMaxWidth()) {
                Text("Customize Fire TV remote")
            }
            OutlinedButton(onClick = onCustomizeWidget, modifier = Modifier.fillMaxWidth()) {
                Text("Customize Fire TV widget")
            }
        }

        SectionCard("Home-screen widget") {
            Text(
                "Touch and hold the home screen, choose Widgets, and add \"Siddu Fire TV Remote\". " +
                    "It is separate from the TV widget. Tap a button to send it without opening the app.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
            )
        }
    }
}
