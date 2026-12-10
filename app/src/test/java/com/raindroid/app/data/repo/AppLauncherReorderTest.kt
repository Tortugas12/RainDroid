package com.raindroid.app.data.repo

import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLauncherReorderTest {

    private fun item(id: String, folderId: String, order: Int, gridSlot: Int = -1) = DeckFolderItemEntity(
        itemId = id,
        folderId = folderId,
        itemType = DeckItemType.APP.name,
        sortOrder = order,
        label = id,
        payloadJson = "{}",
        gridSlot = gridSlot,
    )

    @Test
    fun reorderItemsUpdatesSortOrderSequentially() {
        val list = listOf(item("a", "f1", 0), item("b", "f1", 1), item("c", "f1", 2))
        val moved = FolderOrderReducer.reindexItems(FolderOrderReducer.moveIndex(list, fromIndex = 0, toIndex = 2))
        assertEquals(listOf("b", "c", "a"), moved.map { it.itemId })
        assertEquals(listOf(0, 1, 2), moved.map { it.sortOrder })
    }

    @Test
    fun moveItemAcrossFoldersReindexesSourceAndTarget() {
        val source = listOf(item("a", "f1", 0), item("b", "f1", 1))
        val target = listOf(item("x", "f2", 0))
        val (newSource, newTarget) = FolderOrderReducer.moveItemToFolder(source, target, "a", "f2")

        assertEquals(listOf("b"), newSource.map { it.itemId })
        assertEquals(listOf(0), newSource.map { it.sortOrder })
        assertEquals(listOf("x", "a"), newTarget.map { it.itemId })
        assertEquals(listOf("f2", "f2"), newTarget.map { it.folderId })
        assertEquals(listOf(0, 1), newTarget.map { it.sortOrder })
    }

    @Test
    fun sparseGridBuilderPreservesExplicitEmptySpacesAndPlacesLegacyItems() {
        val items = listOf(
            item("a", "f1", 0, gridSlot = 0),
            item("b", "f1", 1, gridSlot = 3),
            item("legacy", "f1", 2, gridSlot = -1),
        )
        val grid = FolderGridLayoutReducer.buildGrid(items, columns = 4)
        assertEquals(4, grid.size)
        assertEquals(listOf("a", "legacy", null, "b"), grid.map { it?.itemId })
    }

    @Test
    fun sparseGridMoveToEmptySlotLeavesPreviousSlotEmptyAndSwapsOccupied() {
        val initial = listOf(
            item("a", "f1", 0, gridSlot = 0),
            item("b", "f1", 1, gridSlot = 1),
        )

        // Move "a" from slot 0 to empty slot 5 (in 4-col grid -> 2 rows = 8 slots)
        val movedToEmpty = FolderGridLayoutReducer.moveItemToSlot(initial, "a", targetSlot = 5, columns = 4)
        val gridAfterMove = FolderGridLayoutReducer.buildGrid(movedToEmpty, columns = 4)
        assertEquals(8, gridAfterMove.size)
        assertEquals(
            listOf(null, "b", null, null, null, "a", null, null),
            gridAfterMove.map { it?.itemId },
        )

        // Swap "a" (slot 5) with occupied slot 1 ("b")
        val swapped = FolderGridLayoutReducer.moveItemToSlot(movedToEmpty, "a", targetSlot = 1, columns = 4)
        val gridAfterSwap = FolderGridLayoutReducer.buildGrid(swapped, columns = 4)
        assertEquals(
            listOf(null, "a", null, null, null, "b", null, null),
            gridAfterSwap.map { it?.itemId },
        )

        // Compact removes leading/middle gaps
        val compacted = FolderGridLayoutReducer.compactGrid(swapped)
        assertEquals(listOf("a", "b"), compacted.map { it.itemId })
        assertEquals(listOf(0, 1), compacted.map { it.gridSlot })
    }

    @Test
    fun gridSlotMoveAndCompactPreserveSortOrderRelativeToWidgets() {
        val appItems = listOf(
            item("s1", "f1", order = 1, gridSlot = 0),
            item("s2", "f1", order = 2, gridSlot = 1),
        )
        val moved = FolderGridLayoutReducer.moveItemToSlot(appItems, "s1", targetSlot = 3, columns = 4)
        assertEquals(listOf(2, 1), moved.map { it.sortOrder })
        assertEquals(listOf(1, 3), moved.map { it.gridSlot })

        val compacted = FolderGridLayoutReducer.compactGrid(moved)
        assertEquals(listOf("s2", "s1"), compacted.map { it.itemId })
        assertEquals(listOf(2, 1), compacted.map { it.sortOrder })
        assertEquals(listOf(0, 1), compacted.map { it.gridSlot })
    }
}
