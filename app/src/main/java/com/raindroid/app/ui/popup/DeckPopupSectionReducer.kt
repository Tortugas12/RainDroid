package com.raindroid.app.ui.popup

import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import java.util.Locale

sealed interface DeckPopupSection {
    data class AppGrid(val items: List<DeckFolderItemEntity>) : DeckPopupSection
    data class InternalWidget(val item: DeckFolderItemEntity) : DeckPopupSection
    data class ExternalWidget(val item: DeckFolderItemEntity) : DeckPopupSection
}

object DeckPopupSectionReducer {
    /**
     * Groups folder items in their persisted [DeckFolderItemEntity.sortOrder] into ordered
     * popup sections: consecutive APP/SHORTCUT items coalesce into an [DeckPopupSection.AppGrid],
     * while INTERNAL_WIDGET and EXTERNAL_APPWIDGET_HOOK items stay at their exact vertical position.
     */
    fun buildOrderedSections(items: List<DeckFolderItemEntity>): List<DeckPopupSection> {
        val sorted = items.sortedWith(
            compareBy<DeckFolderItemEntity>(
                { it.sortOrder },
                { it.label.lowercase(Locale.ROOT) },
                { it.itemId },
            ),
        )
        val sections = mutableListOf<DeckPopupSection>()
        val pendingApps = mutableListOf<DeckFolderItemEntity>()

        fun flushApps() {
            if (pendingApps.isNotEmpty()) {
                sections += DeckPopupSection.AppGrid(pendingApps.toList())
                pendingApps.clear()
            }
        }

        for (item in sorted) {
            when (item.itemType) {
                DeckItemType.APP.name, DeckItemType.SHORTCUT.name -> pendingApps += item
                DeckItemType.INTERNAL_WIDGET.name -> {
                    flushApps()
                    sections += DeckPopupSection.InternalWidget(item)
                }
                DeckItemType.EXTERNAL_APPWIDGET_HOOK.name -> {
                    flushApps()
                    sections += DeckPopupSection.ExternalWidget(item)
                }
                else -> pendingApps += item
            }
        }
        flushApps()
        return sections
    }
}
