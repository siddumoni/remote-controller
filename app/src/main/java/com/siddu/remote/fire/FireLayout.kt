package com.siddu.remote.fire

enum class FireEntryKind { PAD, SWIPE, BUTTON, APP }

/** One item of the user's Fire TV remote: the navigation pad, a single key, or an app hotkey. */
data class FireEntry(
    val kind: FireEntryKind,
    val key: String,
    val enabled: Boolean = true,
    val label: String = "",
) {
    val id: String get() = "${kind.name}:$key"

    val title: String
        get() = when (kind) {
            FireEntryKind.PAD -> "Navigation pad"
            FireEntryKind.SWIPE -> "Swipe pad"
            FireEntryKind.BUTTON -> FireButton.fromName(key)?.label ?: key
            FireEntryKind.APP -> label.ifBlank { key }
        }
}

/** The ordered, user-customizable list of Fire TV remote items. Immutable: every edit returns a copy. */
data class FireLayout(val entries: List<FireEntry>) {

    val visible: List<FireEntry> get() = entries.filter { it.enabled }

    fun toggled(id: String): FireLayout =
        copy(entries = entries.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })

    /** Swaps the entry with its neighbour; out-of-range moves are ignored. */
    fun moved(id: String, delta: Int): FireLayout {
        val from = entries.indexOfFirst { it.id == id }
        if (from < 0) return this
        val to = from + delta
        if (to !in entries.indices) return this
        val list = entries.toMutableList()
        list.add(to, list.removeAt(from))
        return copy(entries = list)
    }

    /** Adds an app hotkey at the end; invalid or duplicate packages are ignored. */
    fun withApp(packageName: String, label: String): FireLayout {
        if (!FireApps.isValidPackage(packageName)) return this
        if (entries.any { it.kind == FireEntryKind.APP && it.key == packageName }) return this
        val finalLabel = label.trim().ifBlank { FireApps.labelFor(packageName) }
        return copy(entries = entries + FireEntry(FireEntryKind.APP, packageName, true, finalLabel))
    }

    /** Only app hotkeys can be removed; built-in keys are hidden instead. */
    fun without(id: String): FireLayout =
        copy(entries = entries.filterNot { it.id == id && it.kind == FireEntryKind.APP })

    fun serialize(): String = entries.joinToString("\n") { e ->
        listOf(e.kind.name, e.key, if (e.enabled) "1" else "0", e.label.clean()).joinToString("\t")
    }

    private fun String.clean(): String = replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    companion object {
        const val PAD_KEY = "pad"
        const val SWIPE_KEY = "swipe"

        val DEFAULT: FireLayout = FireLayout(
            buildList {
                add(FireEntry(FireEntryKind.PAD, PAD_KEY))
                add(FireEntry(FireEntryKind.SWIPE, SWIPE_KEY))
                add(FireEntry(FireEntryKind.BUTTON, FireButton.POWER.name))
                add(FireEntry(FireEntryKind.BUTTON, FireButton.HOME.name))
                add(FireEntry(FireEntryKind.BUTTON, FireButton.BACK.name))
                add(FireEntry(FireEntryKind.BUTTON, FireButton.SETTINGS.name))
                FireApps.presets.forEach {
                    add(FireEntry(FireEntryKind.APP, it.packageName, it.packageName != FireApps.PRIME_VIDEO, it.label))
                }
                add(FireEntry(FireEntryKind.BUTTON, FireButton.MUTE.name))
                add(FireEntry(FireEntryKind.BUTTON, FireButton.SOURCE.name))
                add(FireEntry(FireEntryKind.BUTTON, FireButton.PLAY_PAUSE.name))
                add(FireEntry(FireEntryKind.BUTTON, FireButton.SLEEP.name))
                for (b in listOf(
                    FireButton.REWIND, FireButton.FAST_FORWARD, FireButton.VOLUME_DOWN,
                    FireButton.VOLUME_UP, FireButton.WAKE, FireButton.MENU,
                )) add(FireEntry(FireEntryKind.BUTTON, b.name, enabled = false))
            },
        )

        /** Never throws: missing, empty or damaged data falls back to [DEFAULT]; bad lines are skipped. */
        fun deserialize(text: String?): FireLayout {
            if (text.isNullOrBlank()) return DEFAULT
            val parsed = text.split('\n').mapNotNull { parseLine(it) }.distinctBy { it.id }
            if (parsed.isEmpty()) return DEFAULT
            // Layouts saved before the Power key existed gain it in front of the other keys.
            val power = FireEntry(FireEntryKind.BUTTON, FireButton.POWER.name)
            if (parsed.none { it.id == power.id }) {
                val at = parsed.indexOfFirst { it.kind == FireEntryKind.BUTTON }.let { if (it < 0) parsed.size else it }
                return FireLayout(parsed.toMutableList().apply { add(at, power) })
            }
            return FireLayout(parsed)
        }

        private fun parseLine(line: String): FireEntry? {
            val parts = line.split('\t')
            if (parts.size < 3) return null
            val kind = FireEntryKind.entries.firstOrNull { it.name == parts[0] } ?: return null
            val key = parts[1]
            val enabled = parts[2] == "1"
            val label = parts.getOrElse(3) { "" }
            return when (kind) {
                FireEntryKind.PAD ->
                    if (key == PAD_KEY) FireEntry(kind, PAD_KEY, enabled) else null

                FireEntryKind.SWIPE ->
                    if (key == SWIPE_KEY) FireEntry(kind, SWIPE_KEY, enabled) else null

                FireEntryKind.BUTTON -> {
                    val button = FireButton.fromName(key)
                    if (button == null || button.isNavigation) null else FireEntry(kind, key, enabled)
                }

                FireEntryKind.APP ->
                    if (FireApps.isValidPackage(key)) {
                        FireEntry(kind, key, enabled, label.ifBlank { FireApps.labelFor(key) })
                    } else {
                        null
                    }
            }
        }
    }
}
