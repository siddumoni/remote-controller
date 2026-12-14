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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.siddu.remote.fire.FireApps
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
import com.siddu.remote.ui.FireIcons
import com.siddu.remote.ui.components.KeyIcon
import com.siddu.remote.ui.components.SwipePad
import com.siddu.remote.ui.theme.Canvas
import com.siddu.remote.ui.theme.Caution
import com.siddu.remote.ui.theme.AppNavy
import com.siddu.remote.ui.theme.AppRed
import com.siddu.remote.ui.theme.FireOrangeSoft
import com.siddu.remote.ui.theme.Ink
import com.siddu.remote.ui.theme.Muted
import com.siddu.remote.ui.theme.Positive

@Composable
fun FireScreen(
    layout: FireLayout,
    endpoint: String,
    event: FireEvent?,
    onPress: (FireButton) -> Unit,
    onLaunch: (packageName: String, label: String) -> Unit,
    keyboardShown: Boolean,
    onPollKeyboard: () -> Unit,
    paired: Boolean,
    onWarmUp: () -> Unit,
    onTextChange: (String) -> Unit,
    onEnter: () -> Unit,
    onTypingReset: () -> Unit,
    onSearch: (query: String, packageName: String, label: String) -> Unit = { _, _, _ -> },
) {
    if (endpoint.isNotEmpty()) {
        androidx.compose.runtime.LaunchedEffect(endpoint, paired) {
            while (true) {
                onWarmUp()
                kotlinx.coroutines.delay(12_000)
            }
        }
        androidx.compose.runtime.LaunchedEffect(endpoint) {
            while (true) {
                onPollKeyboard()
                kotlinx.coroutines.delay(2_000)
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.White, com.siddu.remote.ui.theme.FireCanvas)))
            .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal + androidx.compose.foundation.layout.WindowInsetsSides.Bottom))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(4.dp))
        FireStatusPanel(endpoint, event, paired)
        Spacer(Modifier.height(12.dp))
        TypingField(keyboardShown, onTextChange, onEnter, onTypingReset)
        Spacer(Modifier.height(10.dp))
        VoiceSearch(
            targets = layout.entries.filter { it.kind == com.siddu.remote.fire.FireEntryKind.APP }.map { it.key to it.title },
            onSearch = onSearch,
        )
        Spacer(Modifier.height(18.dp))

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
                    Dpad(onKey = { onPress(it.toFireButton()) })
                    Spacer(Modifier.height(18.dp))
                }

                FireBlock.Swipe -> {
                    SwipePad(onKey = { onPress(it.toFireButton()) })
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
    val brand = (action as? FireCellAction.App)?.let { FireApps.brandOf(it.packageName) }
    val container = when (brand) {
        FireApps.Brand.YOUTUBE -> AppRed
        FireApps.Brand.HOTSTAR -> AppNavy
        FireApps.Brand.OTHER -> FireOrangeSoft
        null -> Color.White
    }
    val content = when (brand) {
        FireApps.Brand.YOUTUBE, FireApps.Brand.HOTSTAR -> Color.White
        else -> Ink
    }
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
        containerColor = container,
        elevation = 4.dp,
    ) {
        val icon = (action as? FireCellAction.Key)?.button?.let { FireIcons.forButton(it) }
        if (icon != null) {
            KeyIcon(icon, content, 26.dp)
        } else {
            Text(
                cell.label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
            )
        }
    }
}

private fun DpadKey.toFireButton(): FireButton = when (this) {
    DpadKey.UP -> FireButton.UP
    DpadKey.DOWN -> FireButton.DOWN
    DpadKey.LEFT -> FireButton.LEFT
    DpadKey.RIGHT -> FireButton.RIGHT
    DpadKey.OK -> FireButton.OK
}

@Composable
private fun FireStatusPanel(endpoint: String, event: FireEvent?, paired: Boolean) {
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
            StatusRow(
                "Link",
                if (paired) "Fast (paired like the Fire TV app)" else "ADB (slower). Pair in Setup for instant keys",
                if (paired) Positive else Caution,
            )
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

/** Phone keyboard for the TV's text boxes. Opens by itself when the Fire TV reports its keyboard is up. */
@Composable
private fun TypingField(
    shown: Boolean,
    onChange: (String) -> Unit,
    onEnter: () -> Unit,
    onReset: () -> Unit,
) {
    var text by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    androidx.compose.runtime.LaunchedEffect(shown) {
        text = ""
        onReset()
        if (shown) {
            focus.requestFocus()
            keyboard?.show()
        } else {
            focusManager.clearFocus()
        }
    }
    androidx.compose.material3.OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val clean = raw.filter { it in ' '..'~' && it != '%' }
            text = clean
            onChange(clean)
        },
        label = { Text("Type on TV") },
        placeholder = { Text("Opens by itself when the TV asks for text") },
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            imeAction = androidx.compose.ui.text.input.ImeAction.Search,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onEnter() }, onDone = { onEnter() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus),
    )
}

/** Speak a search: the phone's speech recogniser turns it into text and the TV runs it inside the chosen app. */
@Composable
private fun VoiceSearch(targets: List<Pair<String, String>>, onSearch: (String, String, String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var target by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var problem by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val current = targets.firstOrNull { it.first == target } ?: targets.firstOrNull()
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            .orEmpty()
        if (result.resultCode == android.app.Activity.RESULT_OK && spoken.isNotBlank() && current != null) {
            problem = null
            onSearch(spoken, current.first, current.second)
        }
    }
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        androidx.compose.foundation.layout.Box {
            androidx.compose.material3.TextButton(onClick = { open = true }, enabled = targets.isNotEmpty()) {
                Text("Search in: ${current?.second ?: "no apps"}")
            }
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                targets.forEach { (pkg, name) ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(name) },
                        onClick = { target = pkg; open = false },
                    )
                }
            }
        }
        androidx.compose.material3.FilledIconButton(
            enabled = current != null,
            onClick = {
                val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(
                        android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Search ${current?.second}")
                try {
                    launcher.launch(intent)
                } catch (e: android.content.ActivityNotFoundException) {
                    problem = "No voice input app found on this phone."
                }
            },
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(com.siddu.remote.R.drawable.ic_mic),
                contentDescription = "Voice search",
            )
        }
    }
    problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Muted) }
}
