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
import com.siddu.remote.ui.components.RemoteMode
import com.siddu.remote.ui.screens.FireAppPickerScreen
import com.siddu.remote.ui.screens.FireCustomizeScreen
import com.siddu.remote.ui.screens.FireScreen
import com.siddu.remote.ui.screens.WidgetButtonsScreen
import com.siddu.remote.ui.screens.FireSetupScreen
import com.siddu.remote.ui.screens.IrTestScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Color
import com.siddu.remote.ui.screens.RemoteScreen
import com.siddu.remote.ui.screens.SettingsScreen
import com.siddu.remote.ui.screens.TvCustomizeScreen

enum class Screen { Remote, Settings, IrTest, TvCustomize, FireSetup, FireCustomize, FireApps, SharpWidget, FireWidget }

@Composable
fun RemoteApp(
    viewModel: RemoteViewModel = viewModel(),
    fireViewModel: FireViewModel = viewModel(),
) {
    var screen by rememberSaveable { mutableStateOf(Screen.Remote) }
    var mode by rememberSaveable { mutableStateOf(RemoteMode.TV) }

    val hardware by viewModel.hardware.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val event by viewModel.lastEvent.collectAsStateWithLifecycle()
    val calibration by viewModel.calibration.collectAsStateWithLifecycle()

    val fireLayout by fireViewModel.layout.collectAsStateWithLifecycle()
    val fireEndpoint by fireViewModel.endpoint.collectAsStateWithLifecycle()
    val fireEvent by fireViewModel.lastEvent.collectAsStateWithLifecycle()
    val fireMessage by fireViewModel.message.collectAsStateWithLifecycle()
    val fireFast by fireViewModel.fastOn.collectAsStateWithLifecycle()
    val tvLayout by viewModel.tvLayout.collectAsStateWithLifecycle()
    val keyboardShown by fireViewModel.keyboardShown.collectAsStateWithLifecycle()
    val firePaired by fireViewModel.paired.collectAsStateWithLifecycle()
    val fireFound by fireViewModel.found.collectAsStateWithLifecycle()
    val fireScanning by fireViewModel.scanning.collectAsStateWithLifecycle()
    val fireApps by fireViewModel.apps.collectAsStateWithLifecycle()
    val fireWidgetLayout by fireViewModel.widgetLayout.collectAsStateWithLifecycle()
    val widgetHidden by viewModel.widgetHidden.collectAsStateWithLifecycle()

    BackHandler(enabled = screen != Screen.Remote) {
        screen = when (screen) {
            Screen.IrTest, Screen.TvCustomize, Screen.SharpWidget -> Screen.Settings
            Screen.FireCustomize, Screen.FireWidget -> Screen.FireSetup
            Screen.FireApps -> Screen.FireCustomize
            else -> Screen.Remote
        }
    }

    Crossfade(targetState = screen, animationSpec = tween(180), label = "screen") { current ->
        when (current) {
            Screen.Remote -> {
                // Swipe left for the Fire TV remote, right for the Sharp TV remote.
                val pager = androidx.compose.foundation.pager.rememberPagerState(
                    initialPage = if (mode == RemoteMode.FIRE) 1 else 0,
                ) { 2 }
                androidx.compose.runtime.LaunchedEffect(mode) {
                    val target = if (mode == RemoteMode.FIRE) 1 else 0
                    if (pager.currentPage != target) pager.animateScrollToPage(target)
                }
                androidx.compose.runtime.LaunchedEffect(pager) {
                    androidx.compose.runtime.snapshotFlow { pager.settledPage }.collect {
                        mode = if (it == 1) RemoteMode.FIRE else RemoteMode.TV
                    }
                }
                val progress = { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f) }
                androidx.compose.foundation.layout.Column(
                    androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
                ) {
                    com.siddu.remote.ui.components.RemoteHeader(
                        progress = progress,
                        onOpenSetup = { screen = if (progress() >= 0.5f) Screen.FireSetup else Screen.Settings },
                        onModeChange = { mode = it },
                    )
                    androidx.compose.foundation.pager.HorizontalPager(
                        state = pager,
                        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    ) { page ->
                        if (page == 0) {
                            RemoteScreen(
                                hardware = hardware,
                                profile = profile,
                                layout = tvLayout,
                                event = event,
                                onKey = viewModel::press,
                            )
                        } else {
                            com.siddu.remote.ui.theme.FireTheme {
                                FireScreen(
                                    layout = fireLayout,
                                    endpoint = fireEndpoint,
                                    event = fireEvent,
                                    onPress = fireViewModel::press,
                                    onLaunch = fireViewModel::launch,
                                    keyboardShown = keyboardShown,
                                    onPollKeyboard = fireViewModel::pollKeyboard,
                                    paired = firePaired,
                                    onWarmUp = fireViewModel::warmUp,
                                    onTextChange = fireViewModel::onTextChanged,
                                    onEnter = fireViewModel::enter,
                                    onTypingReset = fireViewModel::typingReset,
                                    onSearch = fireViewModel::search,
                                )
                            }
                        }
                    }
                }
            }

            Screen.Settings -> SettingsScreen(
                hardware = hardware,
                profiles = viewModel.profiles,
                selected = profile,
                onSelectProfile = viewModel::selectProfile,
                onOpenCalibration = { screen = Screen.IrTest },
                onOpenFireSetup = { screen = Screen.FireSetup },
                onOpenTvCustomize = { screen = Screen.TvCustomize },
                onOpenWidgetCustomize = { screen = Screen.SharpWidget },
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
                onToggleScan = viewModel::toggleScan,
                onStopScan = viewModel::stopScan,
                onSave = viewModel::saveOverride,
                onClear = viewModel::clearOverride,
            )

            Screen.TvCustomize -> TvCustomizeScreen(
                layout = tvLayout,
                onToggle = viewModel::toggleTv,
                onMove = viewModel::moveTv,
                onReset = viewModel::resetTv,
                onBack = { screen = Screen.Settings },
            )

            Screen.FireSetup -> com.siddu.remote.ui.theme.FireTheme { FireSetupScreen(
                savedEndpoint = fireEndpoint,
                message = fireMessage,
                onSaveAndTest = fireViewModel::saveAndTest,
                onCustomize = { screen = Screen.FireCustomize },
                onCustomizeWidget = { screen = Screen.FireWidget },
                found = fireFound,
                scanning = fireScanning,
                paired = firePaired,
                onScan = fireViewModel::scanForFireTv,
                onChooseHost = fireViewModel::chooseHost,
                onShowPin = fireViewModel::showPin,
                onPair = fireViewModel::pair,
                onUnpair = fireViewModel::unpair,
                fastOn = fireFast,
                onEnableFast = fireViewModel::enableFast,
                onDisableFast = fireViewModel::disableFast,
                onBack = { screen = Screen.Remote },
            ) }

            Screen.FireCustomize -> com.siddu.remote.ui.theme.FireTheme { FireCustomizeScreen(
                layout = fireLayout,
                onToggle = fireViewModel::toggle,
                onMove = fireViewModel::move,
                onRemove = fireViewModel::removeApp,
                onAddApp = { screen = Screen.FireApps },
                onReset = fireViewModel::resetLayout,
                onBack = { screen = Screen.FireSetup },
            ) }

            Screen.SharpWidget -> WidgetButtonsScreen(
                hidden = widgetHidden,
                onToggle = viewModel::toggleWidgetButton,
                onReset = viewModel::resetWidgetButtons,
                onBack = { screen = Screen.Settings },
            )

            Screen.FireWidget -> com.siddu.remote.ui.theme.FireTheme { FireCustomizeScreen(
                layout = fireWidgetLayout,
                onToggle = fireViewModel::toggleWidget,
                onMove = fireViewModel::moveWidget,
                onRemove = fireViewModel::removeWidgetApp,
                onAddApp = null,
                onReset = fireViewModel::resetWidget,
                onBack = { screen = Screen.FireSetup },
                title = "Customize Fire TV widget",
                description = "Choose the buttons and order for the Fire TV home-screen widget. The widget always includes a D-pad.",
            ) }

            Screen.FireApps -> com.siddu.remote.ui.theme.FireTheme { FireAppPickerScreen(
                state = fireApps,
                labelFor = fireViewModel::labelFor,
                onLoad = fireViewModel::loadApps,
                onPick = { packageName, label ->
                    fireViewModel.addApp(packageName, label)
                    screen = Screen.FireCustomize
                },
                onBack = { screen = Screen.FireCustomize },
            ) }
        }
    }
}
