package com.raindroid.app.widget

import com.raindroid.app.ui.canvas.ResizeEdge
import com.raindroid.app.ui.canvas.computeResizeTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridLayoutReducerTest {

    private fun assertNoOverlaps(tiles: List<GridTileSpec>) {
        for (i in tiles.indices) {
            for (j in i + 1 until tiles.size) {
                assertFalse(
                    "Tiles ${tiles[i].id} and ${tiles[j].id} overlap",
                    GridLayoutReducer.overlaps(tiles[i], tiles[j]),
                )
            }
        }
    }

    @Test
    fun moveTileResolvesCollisionsWithoutOverlap() {
        val spec = GridCanvasSpec(
            columnsPhone = 4,
            tiles = listOf(
                GridTileSpec("a", WidgetModuleType.CLOCK, col = 0, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("b", WidgetModuleType.WEATHER, col = 2, row = 0, colSpan = 2, rowSpan = 1),
            ),
        )
        val moved = GridLayoutReducer.moveTile(spec, tileId = "a", targetCol = 2, targetRow = 0)
        val a = moved.tiles.first { it.id == "a" }
        assertEquals(2, a.col)
        assertEquals(0, a.row)
        assertNoOverlaps(moved.tiles)
    }

    @Test
    fun swapTilesExchangesCoordinatesCleanly() {
        val spec = GridCanvasSpec(
            columnsPhone = 4,
            tiles = listOf(
                GridTileSpec("clock", WidgetModuleType.CLOCK, col = 0, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("media", WidgetModuleType.MEDIA, col = 2, row = 0, colSpan = 2, rowSpan = 1),
            ),
        )
        val swapped = GridLayoutReducer.swapTiles(spec, "clock", "media")
        val clock = swapped.tiles.first { it.id == "clock" }
        val media = swapped.tiles.first { it.id == "media" }
        assertEquals(2, clock.col)
        assertEquals(0, media.col)
        assertNoOverlaps(swapped.tiles)
    }

    @Test
    fun resizeClampsToGridBoundsAndAvoidsOverlaps() {
        val spec = GridCanvasSpec(
            columnsPhone = 4,
            tiles = listOf(
                GridTileSpec("a", WidgetModuleType.NOTES, col = 3, row = 0, colSpan = 1, rowSpan = 1),
                GridTileSpec("b", WidgetModuleType.CALENDAR, col = 0, row = 0, colSpan = 2, rowSpan = 1),
            ),
        )
        val resized = GridLayoutReducer.resizeTile(spec, tileId = "a", newColSpan = 6, newRowSpan = 2)
        val a = resized.tiles.first { it.id == "a" }
        assertEquals(4, a.colSpan)
        assertEquals(0, a.col)
        assertEquals(2, a.rowSpan)
        assertNoOverlaps(resized.tiles)
    }

    @Test
    fun reflowDesktopToPhonePreservesAllTilesWithoutOverlap() {
        val desktopSpec = GridCanvasSpec(
            columnsPhone = 4,
            columnsDesktop = 6,
            tiles = listOf(
                GridTileSpec("t1", WidgetModuleType.CLOCK, col = 0, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("t2", WidgetModuleType.WEATHER, col = 2, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("t3", WidgetModuleType.TELEMETRY, col = 4, row = 0, colSpan = 2, rowSpan = 1),
            ),
        )
        val phoneReflowed = GridLayoutReducer.reflowToColumns(desktopSpec, targetColumns = 4)
        assertEquals(3, phoneReflowed.tiles.size)
        assertTrue(phoneReflowed.tiles.all { it.col + it.colSpan <= 4 })
        assertNoOverlaps(phoneReflowed.tiles)
    }

    @Test
    fun resizeTilePreservesRowSpanWhenExpandingLeftEdge() {
        val spec = GridCanvasSpec(
            columnsPhone = 4,
            minRows = 4,
            tiles = listOf(
                GridTileSpec("media", WidgetModuleType.MEDIA, col = 3, row = 1, colSpan = 1, rowSpan = 3),
            ),
        )
        val resized = GridLayoutReducer.resizeTile(
            spec = spec,
            tileId = "media",
            newColSpan = 2,
            newRowSpan = 3,
            newCol = 2,
            newRow = 1,
            isDesktop = false,
        )
        val media = resized.tiles.first { it.id == "media" }
        assertEquals(2, media.col)
        assertEquals(1, media.row)
        assertEquals(2, media.colSpan)
        assertEquals(3, media.rowSpan)
    }

    @Test
    fun resizeTileTopEdgeExpandsUpwardWithAnchoredBottom() {
        val tile = GridTileSpec("media", WidgetModuleType.MEDIA, col = 1, row = 2, colSpan = 2, rowSpan = 1)
        val target = computeResizeTarget(tile, ResizeEdge.TOP, dCols = 0, dRows = -2, columns = 4)
        assertEquals(1, target.col)
        assertEquals(0, target.row)
        assertEquals(2, target.colSpan)
        assertEquals(3, target.rowSpan)

        val spec = GridCanvasSpec(columnsPhone = 4, minRows = 4, tiles = listOf(tile))
        val resized = GridLayoutReducer.resizeTile(
            spec = spec,
            tileId = "media",
            newColSpan = target.colSpan,
            newRowSpan = target.rowSpan,
            newCol = target.col,
            newRow = target.row,
            isDesktop = false,
        )
        val updated = resized.tiles.first { it.id == "media" }
        assertEquals(0, updated.row)
        assertEquals(3, updated.rowSpan)
    }

    @Test
    fun resizeTilePushesCollidingNeighborDownwardInsteadOfRowZero() {
        val spec = GridCanvasSpec(
            columnsPhone = 4,
            minRows = 3,
            tiles = listOf(
                // Row 0 cols 2..3 intentionally empty to verify neighbor does NOT teleport upward
                GridTileSpec("top_left", WidgetModuleType.CLOCK, col = 0, row = 0, colSpan = 2, rowSpan = 1),
                GridTileSpec("a", WidgetModuleType.WEATHER, col = 0, row = 1, colSpan = 2, rowSpan = 1),
                GridTileSpec("b", WidgetModuleType.MEDIA, col = 2, row = 1, colSpan = 2, rowSpan = 1),
            ),
        )
        val resized = GridLayoutReducer.resizeTile(
            spec = spec,
            tileId = "a",
            newColSpan = 4,
            newRowSpan = 1,
            newCol = 0,
            newRow = 1,
            isDesktop = false,
        )
        val b = resized.tiles.first { it.id == "b" }
        assertEquals(2, b.col)
        assertEquals(2, b.row)
        assertNoOverlaps(resized.tiles)
    }

    @Test
    fun computeResizeTargetClampsMaxRowSpanOnTopEdgeWithoutShiftingCard() {
        val tile = GridTileSpec("tall", WidgetModuleType.NOTES, col = 0, row = 2, colSpan = 2, rowSpan = 4)
        val target = computeResizeTarget(tile, ResizeEdge.TOP, dCols = 0, dRows = -2, columns = 4)
        assertEquals(2, target.row)
        assertEquals(4, target.rowSpan)
    }
}
