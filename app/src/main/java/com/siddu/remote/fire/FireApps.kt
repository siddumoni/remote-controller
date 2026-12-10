package com.siddu.remote.fire

/** App hotkey helpers. Package names are validated before they ever reach a shell command. */
object FireApps {
    data class Preset(val packageName: String, val label: String)

    /**
     * Starting hotkeys. Package names are the commonly published ones and are not verified on every
     * Fire TV: if one is wrong, use "Add app hotkey" to pick the real package from the device.
     */
    const val PRIME_VIDEO = "com.amazon.avod"

    val presets: List<Preset> = listOf(
        Preset("com.amazon.firetv.youtube", "YouTube"),
        Preset(PRIME_VIDEO, "Prime Video"),
        Preset("in.startv.hotstar", "Hotstar"),
    )

    enum class Brand { YOUTUBE, HOTSTAR, OTHER }

    fun brandOf(packageName: String): Brand = when {
        packageName.contains("youtube", ignoreCase = true) -> Brand.YOUTUBE
        packageName.contains("hotstar", ignoreCase = true) -> Brand.HOTSTAR
        else -> Brand.OTHER
    }

    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    fun isValidPackage(name: String): Boolean = PACKAGE.matches(name)

    fun labelFor(packageName: String): String =
        presets.firstOrNull { it.packageName == packageName }?.label
            ?: packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
}
