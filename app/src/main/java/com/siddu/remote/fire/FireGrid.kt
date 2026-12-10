package com.siddu.remote.fire

/** What tapping a Fire TV cell does. */
sealed interface FireCellAction {
    data class Key(val button: FireButton) : FireCellAction
    data class App(val packageName: String, val label: String) : FireCellAction
}

data class FireCell(val action: FireCellAction) {
    val label: String
        get() = when (action) {
            is FireCellAction.Key -> action.button.glyph
            is FireCellAction.App -> action.label
        }

    val description: String
        get() = when (action) {
            is FireCellAction.Key -> action.button.label
            is FireCellAction.App -> "Open ${action.label}"
        }
}

sealed interface FireBlock {
    /** The five-key navigation pad. */
    data object Pad : FireBlock

    /** The touch swipe pad (app only; widgets cannot swipe). */
    data object Swipe : FireBlock

    /** A row of [FireGrid.COLUMNS] cells; null cells are blank spacers. */
    data class Row(val cells: List<FireCell?>) : FireBlock
}

/** Turns a [FireLayout] into rows. Shared by the app screen and the home-screen widget. */
object FireGrid {
    const val COLUMNS = 3

    fun blocks(layout: FireLayout): List<FireBlock> {
        val out = ArrayList<FireBlock>()
        val pending = ArrayList<FireCell>()

        fun flush() {
            for (chunk in pending.chunked(COLUMNS)) {
                val padded: List<FireCell?> = chunk + List<FireCell?>(COLUMNS - chunk.size) { null }
                out += FireBlock.Row(padded)
            }
            pending.clear()
        }

        for (entry in layout.visible) {
            when (entry.kind) {
                FireEntryKind.PAD -> {
                    flush()
                    out += FireBlock.Pad
                }

                FireEntryKind.SWIPE -> {
                    flush()
                    out += FireBlock.Swipe
                }

                FireEntryKind.BUTTON -> FireButton.fromName(entry.key)?.let {
                    pending += FireCell(FireCellAction.Key(it))
                }

                FireEntryKind.APP -> pending += FireCell(FireCellAction.App(entry.key, entry.title))
            }
        }
        flush()
        return out
    }

    /** The navigation pad as three widget rows. */
    fun padRows(): List<List<FireCell?>> {
        fun key(button: FireButton) = FireCell(FireCellAction.Key(button))
        return listOf(
            listOf(null, key(FireButton.UP), null),
            listOf(key(FireButton.LEFT), key(FireButton.OK), key(FireButton.RIGHT)),
            listOf(null, key(FireButton.DOWN), null),
        )
    }

    /** All widget rows in order, with the pad expanded. */
    fun widgetRows(layout: FireLayout): List<List<FireCell?>> {
        val blocks = blocks(layout)
        // Widgets cannot swipe, so they always carry a D-pad, first when the layout has none.
        val lead = if (blocks.none { it == FireBlock.Pad }) padRows() else emptyList()
        return lead + blocks.flatMap { block ->
            when (block) {
                FireBlock.Pad -> padRows()
                FireBlock.Swipe -> emptyList()
                is FireBlock.Row -> listOf(block.cells)
            }
        }
    }
}
