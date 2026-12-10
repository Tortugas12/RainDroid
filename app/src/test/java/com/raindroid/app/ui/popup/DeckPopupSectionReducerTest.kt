package com.raindroid.app.ui.popup

import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckPopupSectionReducerTest {

    private fun item(
        id: String,
        type: DeckItemType,
        sortOrder: Int,
        label: String = id,
    ) = DeckFolderItemEntity(
        itemId = id,
        folderId = "fld_1",
        itemType = type.name,
        sortOrder = sortOrder,
        label = label,
        payloadJson = "{}",
    )

    @Test
    fun widgetBeforeShortcutPreservesWidgetFirstOrder() {
        val sections = DeckPopupSectionReducer.buildOrderedSections(
            listOf(
                item("shortcut_1", DeckItemType.SHORTCUT, sortOrder = 1),
                item("widget_1", DeckItemType.INTERNAL_WIDGET, sortOrder = 0),
            ),
        )
        assertEquals(2, sections.size)
        assertTrue(sections[0] is DeckPopupSection.InternalWidget)
        assertEquals("widget_1", (sections[0] as DeckPopupSection.InternalWidget).item.itemId)
        assertTrue(sections[1] is DeckPopupSection.AppGrid)
        assertEquals(listOf("shortcut_1"), (sections[1] as DeckPopupSection.AppGrid).items.map { it.itemId })
    }

    @Test
    fun coalescesAdjacentAppsAroundWidgetAtExactPosition() {
        val sections = DeckPopupSectionReducer.buildOrderedSections(
            listOf(
                item("app_0", DeckItemType.APP, sortOrder = 0),
                item("shortcut_1", DeckItemType.SHORTCUT, sortOrder = 1),
                item("widget_2", DeckItemType.INTERNAL_WIDGET, sortOrder = 2),
                item("app_3", DeckItemType.APP, sortOrder = 3),
            ),
        )
        assertEquals(3, sections.size)
        assertTrue(sections[0] is DeckPopupSection.AppGrid)
        assertEquals(listOf("app_0", "shortcut_1"), (sections[0] as DeckPopupSection.AppGrid).items.map { it.itemId })
        assertTrue(sections[1] is DeckPopupSection.InternalWidget)
        assertEquals("widget_2", (sections[1] as DeckPopupSection.InternalWidget).item.itemId)
        assertTrue(sections[2] is DeckPopupSection.AppGrid)
        assertEquals(listOf("app_3"), (sections[2] as DeckPopupSection.AppGrid).items.map { it.itemId })
    }

    @Test
    fun duplicateSortOrderTieBreaksByLabelMatchingDao() {
        val sections = DeckPopupSectionReducer.buildOrderedSections(
            listOf(
                item("itm_a", DeckItemType.SHORTCUT, sortOrder = 0, label = "NAS"),
                item("itm_z", DeckItemType.INTERNAL_WIDGET, sortOrder = 0, label = "Month Calendar"),
                item("itm_b", DeckItemType.SHORTCUT, sortOrder = 1, label = "Pi-Hole"),
            ),
        )
        assertEquals(2, sections.size)
        assertTrue(sections[0] is DeckPopupSection.InternalWidget)
        assertEquals("Month Calendar", (sections[0] as DeckPopupSection.InternalWidget).item.label)
        assertTrue(sections[1] is DeckPopupSection.AppGrid)
        assertEquals(listOf("NAS", "Pi-Hole"), (sections[1] as DeckPopupSection.AppGrid).items.map { it.label })
    }

    @Test
    fun emptyInputProducesEmptySections() {
        assertTrue(DeckPopupSectionReducer.buildOrderedSections(emptyList()).isEmpty())
    }
}
