package com.raindroid.app.widget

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
}
