package com.siddu.remote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.siddu.remote.SidduRemoteApp
import com.siddu.remote.fire.AppListResult
import com.siddu.remote.fire.FireApps
import com.siddu.remote.fire.FireButton
import com.siddu.remote.fire.FireEndpoint
import com.siddu.remote.fire.FireEvent
import com.siddu.remote.fire.FireLayout
import com.siddu.remote.fire.userMessage
import com.siddu.remote.widget.FireWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AppListState {
    data object Idle : AppListState
    data object Loading : AppListState
    data class Loaded(val packages: List<String>) : AppListState
    data class Error(val message: String) : AppListState
}

class FireViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val graph = SidduRemoteApp.graph(application)
    private val controller = graph.fireController
    private val settings = graph.fireSettings

    private val _layout = MutableStateFlow(FireLayout.DEFAULT)
    val layout: StateFlow<FireLayout> = _layout.asStateFlow()

    private val _widgetLayout = MutableStateFlow(FireLayout.DEFAULT)
    val widgetLayout: StateFlow<FireLayout> = _widgetLayout.asStateFlow()

    private val _endpoint = MutableStateFlow("")
    val endpoint: StateFlow<String> = _endpoint.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _apps = MutableStateFlow<AppListState>(AppListState.Idle)
    val apps: StateFlow<AppListState> = _apps.asStateFlow()

    val lastEvent: StateFlow<FireEvent?> = controller.events

    private val _fast = MutableStateFlow(false)
    val fastOn: StateFlow<Boolean> = _fast.asStateFlow()
    private val _paired = MutableStateFlow(false)
    val paired: StateFlow<Boolean> = _paired.asStateFlow()

    init {
        controller.onEndpointChanged = { _endpoint.value = it }
        viewModelScope.launch(Dispatchers.IO) {
            _layout.value = settings.layout()
            _widgetLayout.value = settings.widgetLayout()
            _endpoint.value = settings.endpoint().orEmpty()
            _fast.value = controller.isFastOn()
            _paired.value = controller.isPaired()
        }
    }

    fun press(button: FireButton) = controller.press(button)

    fun launch(packageName: String, label: String) = controller.launch(packageName, label)

    fun clearMessage() {
        _message.value = null
    }

    /** Saves the Fire TV address and immediately tests the connection (this triggers the TV's one-time Allow prompt). */
    fun saveAndTest(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                settings.setEndpoint(null)
                _endpoint.value = ""
                _message.value = "Fire TV address cleared"
            }
            return
        }
        val parsed = FireEndpoint.parse(trimmed)
        if (parsed == null) {
            _message.value = "Enter the Fire TV's IP address, for example 192.168.1.20"
            return
        }
        _message.value = "Connecting. If the TV asks to allow USB debugging, choose Always allow."
        viewModelScope.launch(Dispatchers.IO) {
            settings.setEndpoint(parsed.toString())
            _endpoint.value = parsed.toString()
            controller.testConnection { result -> _message.value = result.userMessage() }
        }
    }

    fun enableFast() {
        _message.value = "Checking the Fire TV for fast mode..."
        viewModelScope.launch(Dispatchers.IO) {
            controller.enableFast { result ->
                _fast.value = controller.isFastOn()
                _message.value = result.userMessage()
            }
        }
    }

    fun disableFast() {
        controller.disableFast()
        _fast.value = false
        _message.value = "Fast mode off"
    }

    // --- Pairing like the Fire TV app ---------------------------------------------------------

    private val _found = MutableStateFlow<List<String>>(emptyList())
    val found: StateFlow<List<String>> = _found.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    fun scanForFireTv() {
        if (_scanning.value) return
        _scanning.value = true
        _message.value = "Looking for Fire TVs on your Wi-Fi..."
        viewModelScope.launch(Dispatchers.IO) {
            val hosts = com.siddu.remote.fire.FireDiscovery.scan()
            _found.value = hosts
            _scanning.value = false
            _message.value = when {
                hosts.isEmpty() -> "No Fire TV found. Is the phone on the same Wi-Fi and the TV awake? You can type the IP address instead."
                hosts.size == 1 -> "Found a Fire TV at ${hosts[0]}"
                else -> "Found ${hosts.size} devices. Choose your Fire TV."
            }
            if (hosts.size == 1 && _endpoint.value.isEmpty()) chooseHost(hosts[0])
        }
    }

    fun chooseHost(host: String) {
        val parsed = FireEndpoint.parse(host) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            settings.setEndpoint(parsed.toString())
            _endpoint.value = parsed.toString()
        }
    }

    fun showPin() {
        _message.value = "Asking the Fire TV to show a PIN..."
        viewModelScope.launch(Dispatchers.IO) { controller.showPin { _message.value = it.userMessage() } }
    }

    fun pair(pin: String) {
        viewModelScope.launch(Dispatchers.IO) {
            controller.pair(pin.trim()) { result ->
                _paired.value = controller.isPaired()
                _message.value = result.userMessage()
            }
        }
    }

    fun unpair() {
        controller.unpair()
        _paired.value = false
        _message.value = "Unpaired. Buttons will use ADB until you pair again."
    }

    // --- Typing on the TV -------------------------------------------------------------------

    private val _keyboard = MutableStateFlow(false)
    val keyboardShown: StateFlow<Boolean> = _keyboard.asStateFlow()
    private var typed = ""
    private var agree = 0
    private var typingJob: kotlinx.coroutines.Job? = null

    fun warmUp() = controller.warmUp()

    fun pollKeyboard() {
        if (_endpoint.value.isEmpty()) return
        controller.keyboardShown { shown ->
            if (shown == null) return@keyboardShown
            // The check flips now and then for a poll or two (the TV's input service reports stale
            // state). Acting on every flip popped the phone keyboard open and shut, cleared what
            // was typed and shifted the layout under the finger, so a change must hold for several polls.
            val next = KeyboardDebounce.next(_keyboard.value, shown, agree)
            agree = next.second
            _keyboard.value = next.first
        }
    }

    fun onTextChanged(current: String) {
        typingJob?.cancel()
        typingJob = viewModelScope.launch {
            kotlinx.coroutines.delay(250)
            val diff = com.siddu.remote.fire.FireText.diff(typed, current)
            typed = current
            if (diff.backspaces > 0) controller.backspace(diff.backspaces)
            if (diff.text.isNotEmpty()) controller.typeText(diff.text)
        }
    }

    fun typingReset() {
        typingJob?.cancel()
        typed = ""
    }

    fun enter() = controller.enter()

    fun search(query: String, packageName: String, label: String) = controller.search(query, packageName, label)

    // --- Layout customization ---------------------------------------------------------------

    fun toggle(id: String) = edit { it.toggled(id) }

    fun move(id: String, delta: Int) = edit { it.moved(id, delta) }

    fun removeApp(id: String) = edit { it.without(id) }

    fun addApp(packageName: String, label: String) = edit { it.withApp(packageName, label) }

    fun resetLayout() = edit { FireLayout.DEFAULT }

    fun toggleWidget(id: String) = editWidget { it.toggled(id) }

    fun moveWidget(id: String, delta: Int) = editWidget { it.moved(id, delta) }

    fun removeWidgetApp(id: String) = editWidget { it.without(id) }

    fun resetWidget() = editWidget { FireLayout.DEFAULT }

    private fun editWidget(transform: (FireLayout) -> FireLayout) {
        val updated = transform(_widgetLayout.value)
        if (updated == _widgetLayout.value) return
        _widgetLayout.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            settings.setWidgetLayout(updated)
            FireWidgetProvider.refreshAll(app)
        }
    }

    private fun edit(transform: (FireLayout) -> FireLayout) {
        val updated = transform(_layout.value)
        if (updated == _layout.value) return
        _layout.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            settings.setLayout(updated)
            FireWidgetProvider.refreshAll(app)
        }
    }

    // --- Installed apps ---------------------------------------------------------------------

    fun loadApps() {
        _apps.value = AppListState.Loading
        controller.listApps { result ->
            _apps.value = when (result) {
                is AppListResult.Apps -> AppListState.Loaded(result.packages)
                is AppListResult.Error -> AppListState.Error(result.message)
            }
        }
    }

    fun labelFor(packageName: String): String = FireApps.labelFor(packageName)
}
