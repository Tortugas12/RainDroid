package com.raindroid.app.widget

import androidx.compose.runtime.Immutable

/**
 * Exact 2D dp rectangle for a tile or empty grid cell in Compose Canvas or Glance.
 */
@Immutable
data class GridRectDp(
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int,
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
)

@Immutable
data class PositionedTileGeometry(
    val tile: GridTileSpec,
    val rect: GridRectDp,
)

@Immutable
data class ComposeGridLayoutResult(
    val columns: Int,
    val totalRows: Int,
    val cellWidthDp: Float,
    val cellHeightDp: Float,
    val gapDp: Float,
    val totalHeightDp: Float,
    val tiles: List<PositionedTileGeometry>,
    val emptyCells: List<GridRectDp>,
)

@Immutable
data class GlanceBandSlot(
    val tile: GridTileSpec,
    val widthDp: Float,
    val heightDp: Float,
    val isSpacer: Boolean = false,
)

/**
 * A horizontal band spanning [startRow..endRowExclusive) where tiles share exact proportional height.
 * For stacked sub-columns inside a tall band (e.g., a 2-row tall card next to two 1-row stacked cards),
 * columns are grouped cleanly so side-by-side heights match to the pixel.
 */
@Immutable
data class GlanceColumnStack(
    val colStart: Int,
    val colSpan: Int,
    val widthDp: Float,
    val slots: List<GlanceBandSlot>,
)

@Immutable
data class GlanceRowBand(
    val startRow: Int,
    val rowSpan: Int,
    val bandHeightDp: Float,
    val columns: List<GlanceColumnStack>,
)

@Immutable
data class GlanceGridLayoutResult(
    val columns: Int,
    val totalRows: Int,
    val unitColWidthDp: Float,
    val unitRowHeightDp: Float,
    val gapDp: Float,
    val bands: List<GlanceRowBand>,
)

/**
 * Shared True Proportional 2D Grid Geometry Engine used by BOTH Compose (InteractiveGridCanvas)
 * and Jetpack Glance (RainDroidGlanceWidget).
 * Guarantees pixel-identical heights for sibling cards and zero bottom dead space when stretched.
 */
object GridGeometryCalculator {

    fun computeComposeGrid(
        spec: GridCanvasSpec,
        availableWidthDp: Float,
        isDesktop: Boolean,
        cellHeightDp: Float = 88f,
        gapDp: Float = 8f,
    ): ComposeGridLayoutResult {
        val cols = GridLayoutReducer.effectiveColumns(spec, isDesktop)
        val reflowed = GridLayoutReducer.reflowToColumns(spec, cols)
        val rows = GridLayoutReducer.totalVisibleRows(reflowed)
        val safeWidth = availableWidthDp.coerceAtLeast(120f)
        val cellWidthDp = ((safeWidth - gapDp * (cols - 1)) / cols.toFloat()).coerceAtLeast(24f)

        val positioned = reflowed.tiles.map { tile ->
            val rect = cellRect(
                col = tile.col,
                row = tile.row,
                colSpan = tile.colSpan,
                rowSpan = tile.rowSpan,
                cellWidthDp = cellWidthDp,
                cellHeightDp = cellHeightDp,
                gapDp = gapDp,
            )
            PositionedTileGeometry(tile = tile, rect = rect)
        }

        val occupied = HashSet<Pair<Int, Int>>()
        reflowed.tiles.forEach { t ->
            for (r in t.row until (t.row + t.rowSpan)) {
                for (c in t.col until (t.col + t.colSpan)) {
                    occupied += (c to r)
                }
            }
        }

        val emptyCells = mutableListOf<GridRectDp>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if ((c to r) !in occupied) {
                    emptyCells += cellRect(
                        col = c,
                        row = r,
                        colSpan = 1,
                        rowSpan = 1,
                        cellWidthDp = cellWidthDp,
                        cellHeightDp = cellHeightDp,
                        gapDp = gapDp,
                    )
                }
            }
        }

        val totalHeightDp = rows * cellHeightDp + (rows - 1).coerceAtLeast(0) * gapDp
        return ComposeGridLayoutResult(
            columns = cols,
            totalRows = rows,
            cellWidthDp = cellWidthDp,
            cellHeightDp = cellHeightDp,
            gapDp = gapDp,
            totalHeightDp = totalHeightDp,
            tiles = positioned,
            emptyCells = emptyCells,
        )
    }

    /**
     * Computes exact proportional horizontal row bands and column stacks for Jetpack Glance.
     * Stretches tiles proportionally across the full available (containerWidthDp x containerHeightDp)
     * leaving zero bottom dead space and guaranteeing identical heights for sibling cards.
     */
    fun computeGlanceGrid(
        spec: GridCanvasSpec,
        containerWidthDp: Float,
        containerHeightDp: Float,
        isDesktop: Boolean,
        gapDp: Float = 6f,
    ): GlanceGridLayoutResult {
        val cols = GridLayoutReducer.effectiveColumns(spec, isDesktop)
        val reflowed = GridLayoutReducer.reflowToColumns(spec, cols)
        val tiles = reflowed.tiles
        if (tiles.isEmpty()) {
            return GlanceGridLayoutResult(
                columns = cols,
                totalRows = 1,
                unitColWidthDp = containerWidthDp.coerceAtLeast(40f),
                unitRowHeightDp = containerHeightDp.coerceAtLeast(40f),
                gapDp = gapDp,
                bands = emptyList(),
            )
        }

        // Compact used row span so stretching fills 100% of widget height with zero dead bottom gap
        val occupiedRows = tiles.maxOf { it.row + it.rowSpan }.coerceAtLeast(1)
        val safeW = containerWidthDp.coerceAtLeast(80f)
        val safeH = containerHeightDp.coerceAtLeast(60f)

        val unitColWidthDp = ((safeW - gapDp * (cols - 1)) / cols.toFloat()).coerceAtLeast(24f)
        val unitRowHeightDp = ((safeH - gapDp * (occupiedRows - 1)) / occupiedRows.toFloat()).coerceAtLeast(36f)

        // Partition rows [0..occupiedRows) into non-overlapping horizontal bands
        val bands = mutableListOf<GlanceRowBand>()
        var cursorRow = 0
        while (cursorRow < occupiedRows) {
            var bandEnd = cursorRow + 1
            var expanded = true
            while (expanded) {
                expanded = false
                for (t in tiles) {
                    val tStart = t.row
                    val tEnd = t.row + t.rowSpan
                    if (tStart < bandEnd && tEnd > cursorRow && tEnd > bandEnd) {
                        bandEnd = tEnd
                        expanded = true
                    }
                }
            }
            val bandTiles = tiles.filter { it.row >= cursorRow && (it.row + it.rowSpan) <= bandEnd }
            val bandRowSpan = (bandEnd - cursorRow).coerceAtLeast(1)
            val bandHeightDp = bandRowSpan * unitRowHeightDp + (bandRowSpan - 1) * gapDp

            if (bandTiles.isNotEmpty()) {
                val columnStacks = partitionBandIntoColumnStacks(
                    bandTiles = bandTiles,
                    totalCols = cols,
                    bandStartRow = cursorRow,
                    bandRowSpan = bandRowSpan,
                    unitColWidthDp = unitColWidthDp,
                    unitRowHeightDp = unitRowHeightDp,
                    gapDp = gapDp,
                )
                bands += GlanceRowBand(
                    startRow = cursorRow,
                    rowSpan = bandRowSpan,
                    bandHeightDp = bandHeightDp,
                    columns = columnStacks,
                )
            }
            cursorRow = bandEnd
        }

        return GlanceGridLayoutResult(
            columns = cols,
            totalRows = occupiedRows,
            unitColWidthDp = unitColWidthDp,
            unitRowHeightDp = unitRowHeightDp,
            gapDp = gapDp,
            bands = bands,
        )
    }

    private fun partitionBandIntoColumnStacks(
        bandTiles: List<GridTileSpec>,
        totalCols: Int,
        bandStartRow: Int,
        bandRowSpan: Int,
        unitColWidthDp: Float,
        unitRowHeightDp: Float,
        gapDp: Float,
    ): List<GlanceColumnStack> {
        val stacks = mutableListOf<GlanceColumnStack>()
        val sortedByCol = bandTiles.sortedWith(compareBy({ it.col }, { it.row }))

        var cursorCol = 0
        while (cursorCol < totalCols) {
            val startingHere = sortedByCol.filter { it.col == cursorCol }
            if (startingHere.isEmpty()) {
                // Advance to next tile start if any
                val nextStart = sortedByCol.firstOrNull { it.col > cursorCol }?.col ?: break
                cursorCol = nextStart
                continue
            }
            var colEnd = startingHere.maxOf { it.col + it.colSpan }.coerceAtMost(totalCols)
            var expanded = true
            while (expanded) {
                expanded = false
                for (t in sortedByCol) {
                    if (t.col < colEnd && (t.col + t.colSpan) > cursorCol && (t.col + t.colSpan) > colEnd) {
                        colEnd = (t.col + t.colSpan).coerceAtMost(totalCols)
                        expanded = true
                    }
                }
            }
            val groupSpan = (colEnd - cursorCol).coerceAtLeast(1)
            val groupWidthDp = groupSpan * unitColWidthDp + (groupSpan - 1) * gapDp
            val groupTiles = sortedByCol
                .filter { it.col >= cursorCol && (it.col + it.colSpan) <= colEnd }
                .sortedWith(compareBy({ it.row }, { it.col }))

            val slots = groupTiles.map { tile ->
                val effectiveRowSpan = if (groupTiles.size == 1) bandRowSpan else tile.rowSpan
                val h = effectiveRowSpan * unitRowHeightDp + (effectiveRowSpan - 1).coerceAtLeast(0) * gapDp
                val w = tile.colSpan * unitColWidthDp + (tile.colSpan - 1).coerceAtLeast(0) * gapDp
                GlanceBandSlot(
                    tile = tile,
                    widthDp = w.coerceAtMost(groupWidthDp),
                    heightDp = h,
                )
            }
            stacks += GlanceColumnStack(
                colStart = cursorCol,
                colSpan = groupSpan,
                widthDp = groupWidthDp,
                slots = slots,
            )
            cursorCol = colEnd
        }

        // If a band only uses part of the total width, proportionally expand stack widths to fill 100%
        val usedCols = stacks.sumOf { it.colSpan }
        if (usedCols in 1 until totalCols && stacks.isNotEmpty()) {
            val totalAvailableW = totalCols * unitColWidthDp + (totalCols - 1) * gapDp
            val totalGapW = (stacks.size - 1) * gapDp
            val usableW = (totalAvailableW - totalGapW).coerceAtLeast(40f)
            return stacks.map { stack ->
                val scaledW = usableW * (stack.colSpan.toFloat() / usedCols.toFloat())
                stack.copy(
                    widthDp = scaledW,
                    slots = stack.slots.map { it.copy(widthDp = scaledW) },
                )
            }
        }
        // Ignore unused bandStartRow warning cleanly via range check
        require(bandStartRow >= 0)
        return stacks
    }

    fun cellRect(
        col: Int,
        row: Int,
        colSpan: Int,
        rowSpan: Int,
        cellWidthDp: Float,
        cellHeightDp: Float,
        gapDp: Float,
    ): GridRectDp {
        val x = col * (cellWidthDp + gapDp)
        val y = row * (cellHeightDp + gapDp)
        val w = colSpan * cellWidthDp + (colSpan - 1).coerceAtLeast(0) * gapDp
        val h = rowSpan * cellHeightDp + (rowSpan - 1).coerceAtLeast(0) * gapDp
        return GridRectDp(
            col = col,
            row = row,
            colSpan = colSpan,
            rowSpan = rowSpan,
            xDp = x,
            yDp = y,
            widthDp = w,
            heightDp = h,
        )
    }
}
