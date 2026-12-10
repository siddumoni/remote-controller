package com.siddu.remote.fire

/** An input device reported by `getevent -p`. [keys] are Linux key codes (decimal). */
data class FireInputDevice(val path: String, val name: String, val keys: Set<Int>)

/**
 * Fast key path: `sendevent` is a tiny native program, while `input keyevent` starts a Java VM on every
 * press (0.3-1 s on a Fire Stick). A profile remembers which input node accepts which keys.
 *
 * Input node numbers (`event3`...) change when the Fire TV reboots or the Bluetooth remote reconnects,
 * so every command first checks that the node still exists and still has the remembered name, and
 * otherwise falls back to the normal `input keyevent`. The controller also re-detects the node regularly.
 */
data class FireFastProfile(val devicePath: String, val keys: Set<Int>, val name: String = "") {

    /** One shell command for [button], or null when this device lacks that key (use the normal path). */
    fun commandFor(button: FireButton): String? {
        val code = FireFast.linuxCode(button, keys) ?: return null
        if (code !in keys) return null
        val p = devicePath
        val node = p.substringAfterLast('/')
        val guard = if (NAME.matches(name)) {
            "[ -c $p ] && [ \"\$(cat /sys/class/input/$node/device/name)\" = \"$name\" ]"
        } else {
            "[ -c $p ]"
        }
        val fast = "sendevent $p 1 $code 1;sendevent $p 0 0 0;sendevent $p 1 $code 0;sendevent $p 0 0 0"
        return "if $guard; then $fast; else input keyevent ${button.keyCode}; fi"
    }

    fun serialize(): String = devicePath + "|" + keys.sorted().joinToString(",") + "|" + name

    companion object {
        private val PATH = Regex("^/dev/input/event[0-9]+$")
        private val NAME = Regex("^[A-Za-z0-9 ._:+()-]{1,60}$")

        fun deserialize(text: String?): FireFastProfile? {
            if (text.isNullOrBlank()) return null
            val parts = text.split('|')
            if (parts.size < 2 || !PATH.matches(parts[0])) return null
            val keys = parts[1].split(',').mapNotNull { it.toIntOrNull() }.toSet()
            val name = parts.getOrElse(2) { "" }
            return if (keys.isEmpty()) null else FireFastProfile(parts[0], keys, name)
        }
    }
}

object FireFast {
    private val CODES = mapOf(
        FireButton.UP to 103, FireButton.DOWN to 108, FireButton.LEFT to 105, FireButton.RIGHT to 106,
        FireButton.BACK to 158, FireButton.HOME to 102, FireButton.MENU to 139,
        FireButton.PLAY_PAUSE to 164, FireButton.REWIND to 168, FireButton.FAST_FORWARD to 208,
        FireButton.POWER to 116, FireButton.VOLUME_UP to 115, FireButton.VOLUME_DOWN to 114, FireButton.MUTE to 113,
    )
    private const val KEY_SELECT = 353
    private const val KEY_ENTER = 28

    fun linuxCode(button: FireButton, keys: Set<Int>): Int? = when (button) {
        FireButton.OK -> if (KEY_SELECT in keys) KEY_SELECT else if (KEY_ENTER in keys) KEY_ENTER else null
        else -> CODES[button]
    }

    /** Parses plain `getevent -p` output (hex codes). Unknown lines are ignored. */
    fun parseDevices(output: String): List<FireInputDevice> {
        val devices = ArrayList<FireInputDevice>()
        var path: String? = null
        var name = ""
        var keys = LinkedHashSet<Int>()
        var inKeys = false

        fun flush() {
            path?.let { devices += FireInputDevice(it, name, keys) }
            path = null
            name = ""
            keys = LinkedHashSet()
            inKeys = false
        }

        val hex = Regex("\\b[0-9a-fA-F]{4}\\b")
        for (raw in output.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("add device") -> {
                    flush()
                    path = line.substringAfter(':').trim().takeIf { it.startsWith("/dev/input/event") }
                }

                line.startsWith("name:") -> name = line.substringAfter(':').trim().trim('"')
                line.startsWith("KEY (0001):") -> {
                    inKeys = true
                    hex.findAll(line.substringAfter(':')).forEach { keys += it.value.toInt(16) }
                }

                inKeys && line.contains(':') -> inKeys = false
                inKeys -> hex.findAll(line).forEach { keys += it.value.toInt(16) }
            }
        }
        flush()
        return devices
    }

    /** The device that supports the four arrow keys and the most of the other keys, or null. */
    fun pick(devices: List<FireInputDevice>): FireFastProfile? {
        val arrows = setOf(103, 108, 105, 106)
        val best = devices
            .filter { it.keys.containsAll(arrows) }
            .maxByOrNull { d -> FireButton.entries.count { linuxCode(it, d.keys)?.let { c -> c in d.keys } == true } }
            ?: return null
        return FireFastProfile(best.path, best.keys, best.name)
    }

    /** Finds the remembered device again after its node number changed; null if it is gone. */
    fun refresh(devices: List<FireInputDevice>, old: FireFastProfile): FireFastProfile? {
        val same = devices.firstOrNull { it.name == old.name && old.name.isNotEmpty() && it.keys.contains(103) }
        return if (same != null) FireFastProfile(same.path, same.keys, same.name) else null
    }
}
