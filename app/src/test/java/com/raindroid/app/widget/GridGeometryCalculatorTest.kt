package com.raindroid.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GridGeometryCalculatorTest {

    @Test
    fun composeGridGuaranteesIdenticalHeightsForSiblingCardsAndTrueRowSpanHeights() {
        val spec = GridCanvasSpec(
            columnsPhone = 4,
            minRows = 3,
            tiles = listOf(
                GridTileSpec("clock", WidgetModuleType.CLOCK, col = 0, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("weather", WidgetModuleType.WEATHER, col = 2, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("notes", WidgetModuleType.NOTES, col = 0, row = 1, colSpan = 2, rowSpan = 2),
                GridTileSpec("cal", WidgetModuleType.CALENDAR, col = 2, row = 1, colSpan = 2, rowSpan = 1),
            ),
        )
        val layout = GridGeometryCalculator.computeComposeGrid(
            spec = spec,
            availableWidthDp = 360f,
            isDesktop = false,
            cellHeightDp = 88f,
            gapDp = 8f,
        )
        val clockRect = layout.tiles.first { it.tile.id == "clock" }.rect
        val weatherRect = layout.tiles.first { it.tile.id == "weather" }.rect
        val notesRect = layout.tiles.first { it.tile.id == "notes" }.rect

        assertEquals(clockRect.heightDp, weatherRect.heightDp, 0.01f)
        assertEquals(88f, clockRect.heightDp, 0.01f)
        assertEquals(88f * 2 + 8f, notesRect.heightDp, 0.01f)
        // Row 2 cols 2 & 3 are empty -> 2 empty cells rendered for direct-tap + insertion
        assertEquals(2, layout.emptyCells.size)
    }

    @Test
    fun glanceGridStretchesProportionallyWithZeroBottomDeadSpace() {
        val spec = GridCanvasSpec(
            columnsPhone = 4,
            tiles = listOf(
                GridTileSpec("clock", WidgetModuleType.CLOCK, col = 0, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("weather", WidgetModuleType.WEATHER, col = 2, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("media", WidgetModuleType.MEDIA, col = 0, row = 1, colSpan = 4, rowSpan = 1),
            ),
        )
        val layout = GridGeometryCalculator.computeGlanceGrid(
            spec = spec,
            containerWidthDp = 360f,
            containerHeightDp = 306f,
            isDesktop = false,
            gapDp = 6f,
        )
        assertEquals(2, layout.bands.size)
        val totalAllocatedHeight = layout.bands.sumOf { it.bandHeightDp.toDouble() } + 6.0
        assertEquals(306.0, totalAllocatedHeight, 0.5)

        val row0 = layout.bands[0]
        assertEquals(2, row0.columns.size)
        assertEquals(
            row0.columns[0].slots.first().heightDp,
            row0.columns[1].slots.first().heightDp,
            0.01f,
        )
    }

    @Test
    fun addTileAtAndGrowTrimRowsBehaveDeterministically() {
        val base = GridCanvasSpec(columnsPhone = 4, minRows = 3, tiles = emptyList())
        val added = GridLayoutReducer.addTileAt(
            spec = base,
            tile = GridTileSpec("t1", WidgetModuleType.FOCUS_TIMER, col = 0, row = 0, colSpan = 2, rowSpan = 1),
            targetCol = 2,
            targetRow = 2,
        )
        val placed = added.tiles.first()
        assertEquals(2, placed.col)
        assertEquals(2, placed.row)

        val grown = GridLayoutReducer.growRows(added)
        assertEquals(4, grown.minRows)
        val trimmed = GridLayoutReducer.trimEmptyBottomRows(grown)
        assertEquals(3, trimmed.minRows)
        assertTrue(GridLayoutReducer.totalVisibleRows(trimmed) >= 3)
    }
}
