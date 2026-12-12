package com.siddu.remote.remote

/** The customizable pieces of the Sharp TV remote screen. */
enum class TvItem(val label: String, val subtitle: String? = null) {
    POWER("Power"),
    VOLUME("Volume + / -"),
    MUTE("Mute"),
    MENU("Menu"),
    SETTINGS("Settings"),
    SOURCE("Source"),
    PAD("Navigation pad", "Up, down, left, right and OK"),
    SWIPE("Swipe pad", "Touch pad: swipe to move, tap for OK"),
    BACK("Back"),
    PLAY_PAUSE("Play/Pause"),
    ;

    val isButton: Boolean get() = this in BUTTONS

    companion object {
        val BUTTONS: Set<TvItem> = setOf(MUTE, MENU, SETTINGS, SOURCE, BACK, PLAY_PAUSE)
    }
}

data class TvEntry(val item: TvItem, val enabled: Boolean = true)

sealed interface TvBlock {
    /** Power and/or the volume pill; shown side by side when both are enabled next to each other. */
    data class PowerVolume(val power: Boolean, val volume: Boolean) : TvBlock
    data class Buttons(val items: List<TvItem>) : TvBlock
    data object Pad : TvBlock
    data object Swipe : TvBlock
}

/** Ordered, user-customizable list of Sharp TV remote items. Immutable: every edit returns a copy. */
data class TvLayout(val entries: List<TvEntry>) {

    val visible: List<TvEntry> get() = entries.filter { it.enabled }

    fun toggled(item: TvItem): TvLayout =
        copy(entries = entries.map { if (it.item == item) it.copy(enabled = !it.enabled) else it })

    fun moved(item: TvItem, delta: Int): TvLayout {
        val from = entries.indexOfFirst { it.item == item }
        if (from < 0) return this
        val to = from + delta
        if (to !in entries.indices) return this
        val list = entries.toMutableList()
        list.add(to, list.removeAt(from))
        return copy(entries = list)
    }

    fun serialize(): String = entries.joinToString("\n") { "${it.item.name}\t${if (it.enabled) 1 else 0}" }

    /** Rows of screen content in order. Buttons that follow each other are grouped in threes. */
    fun blocks(): List<TvBlock> {
        val items = visible.map { it.item }
        val out = ArrayList<TvBlock>()
        val pending = ArrayList<TvItem>()

        fun flush() {
            pending.chunked(3).forEach { out += TvBlock.Buttons(it) }
            pending.clear()
        }

        var i = 0
        while (i < items.size) {
            val item = items[i]
            when {
                item.isButton -> pending += item
                item == TvItem.POWER || item == TvItem.VOLUME -> {
                    flush()
                    val next = items.getOrNull(i + 1)
                    val pair = next != null && (next == TvItem.POWER || next == TvItem.VOLUME) && next != item
                    out += TvBlock.PowerVolume(power = pair || item == TvItem.POWER, volume = pair || item == TvItem.VOLUME)
                    if (pair) i++
                }

                item == TvItem.PAD -> {
                    flush()
                    out += TvBlock.Pad
                }

                item == TvItem.SWIPE -> {
                    flush()
                    out += TvBlock.Swipe
                }
            }
            i++
        }
        flush()
        return out
    }

    companion object {
        val DEFAULT = TvLayout(
            listOf(
                TvEntry(TvItem.POWER), TvEntry(TvItem.VOLUME), TvEntry(TvItem.MENU), TvEntry(TvItem.SETTINGS),
                TvEntry(TvItem.SOURCE), TvEntry(TvItem.PAD), TvEntry(TvItem.MUTE),
                TvEntry(TvItem.BACK, enabled = false), TvEntry(TvItem.PLAY_PAUSE, enabled = false),
                TvEntry(TvItem.SWIPE, enabled = false),
            ),
        )

        /** Never throws: unknown lines are skipped, items missing from old data are added back. */
        fun deserialize(text: String?): TvLayout {
            if (text.isNullOrBlank()) return DEFAULT
            val parsed = text.split('\n').mapNotNull { line ->
                val parts = line.split('\t')
                val item = TvItem.entries.firstOrNull { it.name == parts.getOrNull(0) }
                if (item == null || parts.size < 2) null else TvEntry(item, parts[1] == "1")
            }.distinctBy { it.item }
            if (parsed.isEmpty()) return DEFAULT
            val missing = DEFAULT.entries.filter { d -> parsed.none { it.item == d.item } }
            return TvLayout(parsed + missing)
        }
    }
}
