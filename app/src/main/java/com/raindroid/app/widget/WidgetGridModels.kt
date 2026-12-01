package com.raindroid.app.widget

import com.raindroid.app.core.design.CardStyleOverride
import kotlinx.serialization.Serializable

@Serializable
enum class WidgetArchetype(val defaultDisplayName: String) {
    FULL_DECK("Main HUD"),
    MODULAR_GRID("Modular Grid"),
    SMART_FOLDER_TILE("Smart Folder"),
    COMMAND_PILL("Command Pill"),
}

@Serializable
enum class WidgetModuleType(val label: String) {
    CLOCK("Clock"),
    WEATHER("Weather"),
    CALENDAR("Calendar"),
    MEDIA("Media Player"),
    NOTIFICATIONS("Notifications"),
    NOTES("Pinned Notes"),
    SMART_FOLDER("Smart Folder"),
    TELEMETRY("Device Telemetry"),
    COMMAND_PILL("Command Bar"),
}

@Serializable
data class GridTileSpec(
    val id: String,
    val moduleType: WidgetModuleType,
    val col: Int,
    val row: Int,
    val colSpan: Int = 2,
    val rowSpan: Int = 1,
    val folderId: String? = null,
    val noteIds: List<String> = emptyList(),
    val styleOverride: CardStyleOverride? = null,
)

@Serializable
data class GridCanvasSpec(
    val columnsPhone: Int = 4,
    val columnsDesktop: Int = 6,
    val tiles: List<GridTileSpec> = emptyList(),
)

/**
 * Pure deterministic grid layout reducer handling drag/drop, cell swap, span resize clamping,
 * collision avoidance, and phone <-> desktop column reflow.
 */
object GridLayoutReducer {
    const val MIN_COLUMNS = 2
    const val MAX_COLUMNS_PHONE = 6
    const val MAX_COLUMNS_DESKTOP = 8
    const val MAX_ROWS = 12

    fun effectiveColumns(spec: GridCanvasSpec, isDesktop: Boolean): Int {
        return if (isDesktop) {
            spec.columnsDesktop.coerceIn(MIN_COLUMNS, MAX_COLUMNS_DESKTOP)
        } else {
            spec.columnsPhone.coerceIn(MIN_COLUMNS, MAX_COLUMNS_PHONE)
        }
    }

    fun overlaps(a: GridTileSpec, b: GridTileSpec): Boolean {
        if (a.id == b.id) return false
        val horizontalOverlap = a.col < b.col + b.colSpan && a.col + a.colSpan > b.col
        val verticalOverlap = a.row < b.row + b.rowSpan && a.row + a.rowSpan > b.row
        return horizontalOverlap && verticalOverlap
    }

    fun clampTile(tile: GridTileSpec, columns: Int): GridTileSpec {
        val safeCols = columns.coerceAtLeast(1)
        val clampedColSpan = tile.colSpan.coerceIn(1, safeCols)
        val clampedRowSpan = tile.rowSpan.coerceIn(1, 4)
        val clampedCol = tile.col.coerceIn(0, (safeCols - clampedColSpan).coerceAtLeast(0))
        val clampedRow = tile.row.coerceIn(0, MAX_ROWS - clampedRowSpan)
        return tile.copy(
            col = clampedCol,
            row = clampedRow,
            colSpan = clampedColSpan,
            rowSpan = clampedRowSpan,
        )
    }

    fun addTile(
        spec: GridCanvasSpec,
        tile: GridTileSpec,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        val cols = effectiveColumns(spec, isDesktop)
        val placed = findFirstFreePlacement(
            existing = spec.tiles,
            candidate = clampTile(tile, cols),
            columns = cols,
        )
        return spec.copy(tiles = spec.tiles + placed)
    }

    fun removeTile(spec: GridCanvasSpec, tileId: String): GridCanvasSpec {
        return spec.copy(tiles = spec.tiles.filterNot { it.id == tileId })
    }

    fun moveTile(
        spec: GridCanvasSpec,
        tileId: String,
        targetCol: Int,
        targetRow: Int,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        val cols = effectiveColumns(spec, isDesktop)
        val current = spec.tiles.firstOrNull { it.id == tileId } ?: return spec
        val moved = clampTile(current.copy(col = targetCol, row = targetRow), cols)
        val others = spec.tiles.filterNot { it.id == tileId }
        val resolvedOthers = resolveCollisions(moved, others, cols)
        return spec.copy(tiles = (resolvedOthers + moved).sortedWith(compareBy({ it.row }, { it.col }, { it.id })))
    }

    fun swapTiles(
        spec: GridCanvasSpec,
        firstTileId: String,
        secondTileId: String,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        if (firstTileId == secondTileId) return spec
        val cols = effectiveColumns(spec, isDesktop)
        val first = spec.tiles.firstOrNull { it.id == firstTileId } ?: return spec
        val second = spec.tiles.firstOrNull { it.id == secondTileId } ?: return spec

        val swappedFirst = clampTile(first.copy(col = second.col, row = second.row), cols)
        val swappedSecond = clampTile(second.copy(col = first.col, row = first.row), cols)
        val untouched = spec.tiles.filterNot { it.id == firstTileId || it.id == secondTileId }

        val placed = mutableListOf(swappedFirst)
        val secondPlaced = if (placed.any { overlaps(it, swappedSecond) }) {
            findFirstFreePlacement(placed, swappedSecond, cols)
        } else {
            swappedSecond
        }
        placed += secondPlaced
        for (tile in untouched) {
            val clamped = clampTile(tile, cols)
            placed += if (placed.any { overlaps(it, clamped) }) {
                findFirstFreePlacement(placed, clamped, cols)
            } else {
                clamped
            }
        }
        return spec.copy(tiles = placed.sortedWith(compareBy({ it.row }, { it.col }, { it.id })))
    }

    fun resizeTile(
        spec: GridCanvasSpec,
        tileId: String,
        newColSpan: Int,
        newRowSpan: Int,
        isDesktop: Boolean = false,
    ): GridCanvasSpec {
        val cols = effectiveColumns(spec, isDesktop)
        val current = spec.tiles.firstOrNull { it.id == tileId } ?: return spec
        val resized = clampTile(
            current.copy(colSpan = newColSpan, rowSpan = newRowSpan),
            cols,
        )
        val others = spec.tiles.filterNot { it.id == tileId }
        val resolvedOthers = resolveCollisions(resized, others, cols)
        return spec.copy(tiles = (resolvedOthers + resized).sortedWith(compareBy({ it.row }, { it.col }, { it.id })))
    }

    fun updateTileStyle(
        spec: GridCanvasSpec,
        tileId: String,
        override: CardStyleOverride?,
    ): GridCanvasSpec {
        return spec.copy(
            tiles = spec.tiles.map { tile ->
                if (tile.id == tileId) tile.copy(styleOverride = override) else tile
            },
        )
    }

    /**
     * Reflows all tiles cleanly to fit [targetColumns] without any overlaps.
     */
    fun reflowToColumns(spec: GridCanvasSpec, targetColumns: Int): GridCanvasSpec {
        val cols = targetColumns.coerceIn(MIN_COLUMNS, MAX_COLUMNS_DESKTOP)
        val sorted = spec.tiles.sortedWith(compareBy({ it.row }, { it.col }, { it.id }))
        val placed = mutableListOf<GridTileSpec>()
        for (tile in sorted) {
            val clamped = clampTile(tile, cols)
            val candidate = if (placed.any { overlaps(it, clamped) }) {
                findFirstFreePlacement(placed, clamped, cols)
            } else {
                clamped
            }
            placed += candidate
        }
        return spec.copy(tiles = placed)
    }

    private fun resolveCollisions(
        anchor: GridTileSpec,
        others: List<GridTileSpec>,
        columns: Int,
    ): List<GridTileSpec> {
        val settled = mutableListOf(anchor)
        val result = mutableListOf<GridTileSpec>()
        for (tile in others.sortedWith(compareBy({ it.row }, { it.col }, { it.id }))) {
            val clamped = clampTile(tile, columns)
            val placed = if (settled.any { overlaps(it, clamped) }) {
                findFirstFreePlacement(settled, clamped, columns)
            } else {
                clamped
            }
            settled += placed
            result += placed
        }
        return result
    }

    private fun findFirstFreePlacement(
        existing: List<GridTileSpec>,
        candidate: GridTileSpec,
        columns: Int,
    ): GridTileSpec {
        val clamped = clampTile(candidate, columns)
        val maxCol = (columns - clamped.colSpan).coerceAtLeast(0)
        for (r in 0..MAX_ROWS) {
            for (c in 0..maxCol) {
                val probe = clamped.copy(col = c, row = r)
                if (existing.none { overlaps(it, probe) }) {
                    return probe
                }
            }
        }
        val bottomRow = existing.maxOfOrNull { it.row + it.rowSpan } ?: 0
        return clamped.copy(col = 0, row = bottomRow)
    }
}
