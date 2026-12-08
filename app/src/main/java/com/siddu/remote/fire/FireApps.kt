package com.siddu.remote.fire

/** App hotkey helpers. Package names are validated before they ever reach a shell command. */
object FireApps {
    data class Preset(val packageName: String, val label: String)

    /**
     * Starting hotkeys. Package names are the commonly published ones and are not verified on every
     * Fire TV: if one is wrong, use "Add app hotkey" to pick the real package from the device.
     */
    val presets: List<Preset> = listOf(
        Preset("com.amazon.firetv.youtube", "YouTube"),
        Preset("com.netflix.ninja", "Netflix"),
        Preset("com.amazon.avod", "Prime Video"),
        Preset("in.startv.hotstar", "Hotstar"),
    )

    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    fun isValidPackage(name: String): Boolean = PACKAGE.matches(name)

    fun labelFor(packageName: String): String =
        presets.firstOrNull { it.packageName == packageName }?.label
            ?: packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
}
