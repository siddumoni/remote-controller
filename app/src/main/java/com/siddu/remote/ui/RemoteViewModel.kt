package com.siddu.remote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.siddu.remote.SidduRemoteApp
import com.siddu.remote.ir.FrequencyRange
import com.siddu.remote.ir.profiles.IrProfile
import com.siddu.remote.ir.protocol.CodeParser
import com.siddu.remote.ir.protocol.CodeProtocol
import com.siddu.remote.ir.protocol.ParseResult
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.remote.SendResult
import com.siddu.remote.remote.SendEvent
import com.siddu.remote.remote.userMessage
import com.siddu.remote.utils.toHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** IR emitter facts shown in the UI. [available] is null until the (off-main-thread) check finishes. */
data class HardwareInfo(val available: Boolean?, val ranges: List<FrequencyRange>)

/** Editor state of the IR test / calibration screen. */
data class CalibrationState(
    val command: RemoteCommand = RemoteCommand.OK,
    val protocol: CodeProtocol = CodeProtocol.NEC_EXT,
    val address: String = "",
    val commandHex: String = "",
    val current: String = "",
    val hasOverride: Boolean = false,
    val message: String? = null,
    val scanning: Boolean = false,
)

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val graph = SidduRemoteApp.graph(application)
    private val controller = graph.controller
    private val registry = graph.registry
    private val settings = graph.settings

    val profiles: List<IrProfile> = registry.profiles

    private val _hardware = MutableStateFlow(HardwareInfo(null, emptyList()))
    val hardware: StateFlow<HardwareInfo> = _hardware.asStateFlow()

    private val _profile = MutableStateFlow(registry.defaultProfile)
    val profile: StateFlow<IrProfile> = _profile.asStateFlow()

    private val _calibration = MutableStateFlow(CalibrationState())
    val calibration: StateFlow<CalibrationState> = _calibration.asStateFlow()

    val lastEvent: StateFlow<SendEvent?> = controller.events

    private val _widgetHidden = MutableStateFlow<Set<String>>(emptySet())
    val widgetHidden: StateFlow<Set<String>> = _widgetHidden.asStateFlow()

    fun toggleWidgetButton(command: RemoteCommand) = editWidget {
        if (command.name in it) it - command.name else it + command.name
    }

    fun resetWidgetButtons() = editWidget { emptySet() }

    private fun editWidget(transform: (Set<String>) -> Set<String>) {
        val updated = transform(_widgetHidden.value)
        if (updated == _widgetHidden.value) return
        _widgetHidden.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            settings.setWidgetHidden(updated)
            com.siddu.remote.widget.RemoteWidgetProvider.refreshAll(getApplication())
        }
    }

    private val _tvLayout = MutableStateFlow(com.siddu.remote.remote.TvLayout.DEFAULT)
    val tvLayout: StateFlow<com.siddu.remote.remote.TvLayout> = _tvLayout.asStateFlow()

    fun toggleTv(item: com.siddu.remote.remote.TvItem) = editTv { it.toggled(item) }

    fun moveTv(item: com.siddu.remote.remote.TvItem, delta: Int) = editTv { it.moved(item, delta) }

    fun resetTv() = editTv { com.siddu.remote.remote.TvLayout.DEFAULT }

    private fun editTv(transform: (com.siddu.remote.remote.TvLayout) -> com.siddu.remote.remote.TvLayout) {
        val updated = transform(_tvLayout.value)
        if (updated == _tvLayout.value) return
        _tvLayout.value = updated
        viewModelScope.launch(Dispatchers.IO) { settings.setTvLayout(updated) }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _hardware.value = HardwareInfo(graph.transmitter.hasHardware, graph.transmitter.carrierRanges())
            _profile.value = registry.profile(settings.selectedProfileId())
            _tvLayout.value = settings.tvLayout()
            _widgetHidden.value = settings.widgetHidden()
            loadCalibration(_calibration.value.command)
        }
    }

    fun press(command: RemoteCommand) {
        controller.send(command)
    }

    fun selectProfile(profile: IrProfile) {
        _profile.value = profile
        viewModelScope.launch(Dispatchers.IO) {
            settings.setSelectedProfileId(profile.id)
            loadCalibration(_calibration.value.command)
        }
    }

    // --- IR test / calibration -------------------------------------------------------------

    fun selectCalibrationCommand(command: RemoteCommand) {
        stopScan()
        viewModelScope.launch(Dispatchers.IO) { loadCalibration(command) }
    }

    fun setCalibrationProtocol(protocol: CodeProtocol) {
        _calibration.update { it.copy(protocol = protocol, message = null) }
    }

    fun setCalibrationAddress(text: String) {
        _calibration.update { it.copy(address = text, message = null) }
    }

    fun setCalibrationCommandHex(text: String) {
        _calibration.update { it.copy(commandHex = text, message = null) }
    }

    /** Transmits whatever the selected profile (and any override) currently maps to this button. */
    fun sendCurrentMapping() {
        val command = _calibration.value.command
        controller.send(command) { result -> setMessage(result.userMessage().ifEmpty { "Ignored duplicate press" }) }
    }

    /** Transmits the code typed into the editor, without saving it. */
    fun sendEditorCode() {
        val state = _calibration.value
        when (val parsed = CodeParser.parse(state.protocol, state.address, state.commandHex)) {
            is ParseResult.Invalid -> setMessage(parsed.message)
            is ParseResult.Valid -> controller.sendCode(state.command, parsed.code) { result ->
                setMessage(if (result is SendResult.Sent) "Sent ${parsed.code.describe()}" else result.userMessage())
            }
        }
    }

    /** Moves the editor's command by [delta] (wrapping 00..FF) and transmits it: a code scanner for unknown keys. */
    fun stepAndSend(delta: Int) {
        val state = _calibration.value
        val current = CodeParser.parseHex(state.commandHex) ?: 0
        val next = (current + delta) and 0xFF
        _calibration.update { it.copy(commandHex = next.toHex(2), message = null) }
        sendEditorCode()
    }

    private var scanJob: Job? = null

    /**
     * Code scanner: sends the next command every 1.5 s so the user can watch the TV, stop the moment
     * something happens, and save that code as the selected button.
     */
    fun toggleScan() {
        if (scanJob?.isActive == true) {
            stopScan()
            return
        }
        _calibration.update {
            it.copy(scanning = true, message = "Scanning. Watch the TV and tap Stop as soon as it reacts, then Save.")
        }
        scanJob = viewModelScope.launch {
            try {
                while (isActive) {
                    stepAndSend(1)
                    delay(SCAN_INTERVAL_MS)
                }
            } finally {
                _calibration.update { it.copy(scanning = false) }
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
    }

    override fun onCleared() {
        stopScan()
        super.onCleared()
    }

    fun saveOverride() {
        val state = _calibration.value
        when (val parsed = CodeParser.parse(state.protocol, state.address, state.commandHex)) {
            is ParseResult.Invalid -> setMessage(parsed.message)
            is ParseResult.Valid -> viewModelScope.launch(Dispatchers.IO) {
                stopScan()
                settings.setOverride(_profile.value.id, state.command, parsed.code)
                loadCalibration(state.command)
                setMessage("Saved for ${state.command.label}; the app and widget will now use it")
            }
        }
    }

    fun clearOverride() {
        val command = _calibration.value.command
        viewModelScope.launch(Dispatchers.IO) {
            settings.setOverride(_profile.value.id, command, null)
            loadCalibration(command)
            setMessage("Override cleared")
        }
    }

    private fun setMessage(text: String) {
        _calibration.update { it.copy(message = text) }
    }

    private fun loadCalibration(command: RemoteCommand) {
        val profile = _profile.value
        val override = settings.overrideFor(profile.id, command)
        val code = override ?: profile.codes[command]
        val reference = code ?: profile.codes.values.firstOrNull()
        val current = when {
            override != null -> "Your override. ${override.describe()}"
            code != null -> {
                val note = if (command in profile.approximations) " (closest matching key)" else ""
                "${profile.name}. ${code.describe()}$note"
            }
            else -> "Not mapped. Assign a code below."
        }
        _calibration.value = CalibrationState(
            command = command,
            protocol = reference?.protocol ?: CodeProtocol.NEC_EXT,
            address = reference?.let { it.address.toHex(it.protocol.addressDigits) } ?: "",
            commandHex = code?.command?.toHex(2) ?: "",
            current = current,
            hasOverride = override != null,
            message = null,
        )
    }

    private companion object {
        const val SCAN_INTERVAL_MS = 1_500L
    }
}
