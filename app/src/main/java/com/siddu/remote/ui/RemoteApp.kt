package com.siddu.remote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.siddu.remote.ui.screens.IrTestScreen
import com.siddu.remote.ui.screens.RemoteScreen
import com.siddu.remote.ui.screens.SettingsScreen

enum class Screen { Remote, Settings, IrTest }

@Composable
fun RemoteApp(viewModel: RemoteViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.Remote) }

    val hardware by viewModel.hardware.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val event by viewModel.lastEvent.collectAsStateWithLifecycle()
    val calibration by viewModel.calibration.collectAsStateWithLifecycle()

    BackHandler(enabled = screen != Screen.Remote) {
        screen = if (screen == Screen.IrTest) Screen.Settings else Screen.Remote
    }

    Crossfade(targetState = screen, animationSpec = tween(180), label = "screen") { current ->
        when (current) {
            Screen.Remote -> RemoteScreen(
                hardware = hardware,
                profile = profile,
                event = event,
                onKey = viewModel::press,
                onOpenSettings = { screen = Screen.Settings },
            )

            Screen.Settings -> SettingsScreen(
                hardware = hardware,
                profiles = viewModel.profiles,
                selected = profile,
                onSelectProfile = viewModel::selectProfile,
                onOpenCalibration = { screen = Screen.IrTest },
                onBack = { screen = Screen.Remote },
            )

            Screen.IrTest -> IrTestScreen(
                profile = profile,
                state = calibration,
                onBack = { screen = Screen.Settings },
                onSelectCommand = viewModel::selectCalibrationCommand,
                onSelectProtocol = viewModel::setCalibrationProtocol,
                onAddressChange = viewModel::setCalibrationAddress,
                onCommandChange = viewModel::setCalibrationCommandHex,
                onSendCurrent = viewModel::sendCurrentMapping,
                onSendEditor = viewModel::sendEditorCode,
                onStep = viewModel::stepAndSend,
                onSave = viewModel::saveOverride,
                onClear = viewModel::clearOverride,
            )
        }
    }
}
