package com.siddu.remote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.siddu.remote.fire.FireApps
import com.siddu.remote.ui.AppListState
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Caution
import com.siddu.remote.ui.theme.Hairline
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted

@Composable
fun FireAppPickerScreen(
    state: AppListState,
    labelFor: (String) -> String,
    onLoad: () -> Unit,
    onPick: (packageName: String, label: String) -> Unit,
    onBack: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    var manual by rememberSaveable { mutableStateOf("") }
    var manualLabel by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Canvas)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader("Add app hotkey", onBack)

        Button(onClick = onLoad, modifier = Modifier.fillMaxWidth()) {
            Text(if (state is AppListState.Loaded) "Reload apps from Fire TV" else "Load apps from Fire TV")
        }

        when (state) {
            AppListState.Idle -> Text(
                "Load the list to pick an installed app, or type a package name below.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )

            AppListState.Loading -> Text("Loading from the Fire TV...", style = MaterialTheme.typography.bodyMedium, color = Muted)
            is AppListState.Error -> Text(state.message, style = MaterialTheme.typography.bodyMedium, color = Caution)
            is AppListState.Loaded -> {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text("Search apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val shown = state.packages.filter { it.contains(filter.trim(), ignoreCase = true) }
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(shown, key = { it }) { pkg ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(pkg, labelFor(pkg)) }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(labelFor(pkg), style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(pkg, style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        HorizontalDivider(color = Hairline)
                    }
                }
            }
        }

        if (state !is AppListState.Loaded) {
            Row(modifier = Modifier.weight(1f)) {}
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Or enter a package name", style = MaterialTheme.typography.labelLarge, color = Muted)
            OutlinedTextField(
                value = manual,
                onValueChange = { manual = it },
                label = { Text("Package, e.g. com.netflix.ninja") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = manualLabel,
                onValueChange = { manualLabel = it },
                label = { Text("Button label (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    val pkg = manual.trim()
                    onPick(pkg, manualLabel.trim().ifEmpty { labelFor(pkg) })
                },
                enabled = FireApps.isValidPackage(manual.trim()),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Add this app") }
        }
    }
}
