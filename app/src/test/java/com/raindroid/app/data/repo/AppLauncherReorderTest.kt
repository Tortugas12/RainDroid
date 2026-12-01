package com.raindroid.app.data.repo

import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLauncherReorderTest {

    private fun item(id: String, folderId: String, order: Int) = DeckFolderItemEntity(
        itemId = id,
        folderId = folderId,
        itemType = DeckItemType.APP.name,
        sortOrder = order,
        label = id,
        payloadJson = "{}",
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
}
