package com.raindroid.app.data.repo

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import com.raindroid.app.data.db.AppPayload
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.FolderPresentationMode
import com.raindroid.app.data.db.InternalWidgetPayload
import com.raindroid.app.data.db.ShortcutPayload
import com.raindroid.app.data.db.SmartFolderDao
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class InstalledAppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
)

/**
 * Pure reorder/move helper for Smart Folders and DeckFolderItems.
 */
object FolderOrderReducer {
    fun <T> moveIndex(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (items.isEmpty()) return items
        if (fromIndex !in items.indices) return items
        val clampedTo = toIndex.coerceIn(0, items.lastIndex)
        if (fromIndex == clampedTo) return items
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(clampedTo, moved)
        return mutable
    }

    fun reindexItems(items: List<DeckFolderItemEntity>): List<DeckFolderItemEntity> =
        items.mapIndexed { idx, item -> item.copy(sortOrder = idx) }

    fun reindexFolders(folders: List<SmartFolderEntity>): List<SmartFolderEntity> =
        folders.mapIndexed { idx, folder -> folder.copy(sortOrder = idx) }

    fun moveItemToFolder(
        sourceItems: List<DeckFolderItemEntity>,
        targetItems: List<DeckFolderItemEntity>,
        itemId: String,
        targetFolderId: String,
    ): Pair<List<DeckFolderItemEntity>, List<DeckFolderItemEntity>> {
        val item = sourceItems.firstOrNull { it.itemId == itemId } ?: return sourceItems to targetItems
        val updatedSource = reindexItems(sourceItems.filterNot { it.itemId == itemId })
        val updatedTarget = reindexItems(targetItems + item.copy(folderId = targetFolderId))
        return updatedSource to updatedTarget
    }
}

object FolderGridLayoutReducer {
    /**
     * Places folder items onto a sparse 2D grid of width [columns] where null represents an empty space.
     * Items with gridSlot >= 0 occupy their exact slot (if free); legacy items (gridSlot < 0) fill first free slots.
     */
    fun buildGrid(
        items: List<DeckFolderItemEntity>,
        columns: Int,
        minRows: Int = 1,
    ): List<DeckFolderItemEntity?> {
        val safeCols = columns.coerceIn(2, 5)
        if (items.isEmpty()) return List(minRows.coerceAtLeast(1) * safeCols) { null }
        val maxExplicit = items.maxOf { it.gridSlot }.coerceAtLeast(0)
        val slots = MutableList<DeckFolderItemEntity?>(maxOf(minRows * safeCols, maxExplicit + 1)) { null }

        val unassigned = mutableListOf<DeckFolderItemEntity>()
        items.sortedBy { it.sortOrder }.forEach { item ->
            if (item.gridSlot >= 0) {
                while (slots.size <= item.gridSlot) slots.add(null)
                if (slots[item.gridSlot] == null) {
                    slots[item.gridSlot] = item
                } else {
                    unassigned.add(item)
                }
            } else {
                unassigned.add(item)
            }
        }
        unassigned.forEach { item ->
            val freeIdx = slots.indexOfFirst { it == null }
            if (freeIdx >= 0) {
                slots[freeIdx] = item
            } else {
                slots.add(item)
            }
        }
        while (slots.size % safeCols != 0 || slots.size < minRows * safeCols) {
            slots.add(null)
        }
        return slots
    }

    /**
     * Moves [itemId] to [targetSlot]. If [targetSlot] is occupied, swaps the two items;
     * if empty, moves [itemId] there and leaves its previous slot empty.
     */
    fun moveItemToSlot(
        items: List<DeckFolderItemEntity>,
        itemId: String,
        targetSlot: Int,
        columns: Int,
    ): List<DeckFolderItemEntity> {
        if (targetSlot < 0) return items
        val grid = buildGrid(items, columns).toMutableList()
        while (grid.size <= targetSlot) grid.add(null)
        val sourceSlot = grid.indexOfFirst { it?.itemId == itemId }
        if (sourceSlot < 0 || sourceSlot == targetSlot) return items

        val moving = grid[sourceSlot] ?: return items
        val displaced = grid[targetSlot]
        grid[targetSlot] = moving.copy(gridSlot = targetSlot)
        grid[sourceSlot] = displaced?.copy(gridSlot = sourceSlot)

        return grid.mapIndexedNotNull { idx, entity ->
            entity?.copy(gridSlot = idx)
        }
    }

    fun compactGrid(items: List<DeckFolderItemEntity>): List<DeckFolderItemEntity> =
        items.sortedWith(
            compareBy<DeckFolderItemEntity>(
                { if (it.gridSlot >= 0) it.gridSlot else Int.MAX_VALUE },
                { it.sortOrder },
            ),
        ).mapIndexed { idx, entity ->
            entity.copy(gridSlot = idx)
        }
}

class AppLauncherRepository(
    private val context: Context,
    private val smartFolderDao: SmartFolderDao,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    val foldersFlow: Flow<List<SmartFolderEntity>> = smartFolderDao.observeFolders()
    val allItemsFlow: Flow<List<DeckFolderItemEntity>> = smartFolderDao.observeAllItems()

    fun observeItems(folderId: String): Flow<List<DeckFolderItemEntity>> =
        smartFolderDao.observeItemsForFolder(folderId)

    /**
     * Single-pass PackageManager scan cached in-memory and shared directly with cleanupUninstalledApps.
     */
    suspend fun loadInstalledApps(forceRefresh: Boolean = false): List<InstalledAppInfo> {
        if (!forceRefresh && _installedApps.value.isNotEmpty()) {
            return _installedApps.value
        }
        val scanned = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val activities = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            activities
                .mapNotNull { resolveInfo ->
                    val pkg = resolveInfo.activityInfo?.packageName ?: return@mapNotNull null
                    val act = resolveInfo.activityInfo?.name.orEmpty()
                    val label = resolveInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
                    InstalledAppInfo(packageName = pkg, activityName = act, label = label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }
        _installedApps.value = scanned
        return scanned
    }

    /**
     * Prunes uninstalled APP items using the already-loaded installed package set (no second PackageManager scan).
     */
    suspend fun cleanupUninstalledApps(installedPackages: Set<String>): Int {
        if (installedPackages.isEmpty()) return 0
        val allItems = smartFolderDao.getAllItems()
        var removed = 0
        allItems.forEach { item ->
            if (item.itemType == DeckItemType.APP.name) {
                val payload = decodeAppPayload(item.payloadJson)
                if (payload != null && payload.packageName !in installedPackages) {
                    smartFolderDao.deleteItem(item.itemId)
                    removed++
                }
            }
        }
        return removed
    }

    suspend fun getFolders(): List<SmartFolderEntity> = smartFolderDao.getFolders()

    suspend fun getFolderById(folderId: String): SmartFolderEntity? = smartFolderDao.getFolderById(folderId)

    suspend fun getItemsForFolder(folderId: String): List<DeckFolderItemEntity> =
        smartFolderDao.getItemsForFolder(folderId)

    suspend fun getAllItems(): List<DeckFolderItemEntity> = smartFolderDao.getAllItems()

    suspend fun createFolder(
        name: String,
        iconName: String = "folder",
        tintHex: String = "#38BDF8",
        presentationMode: FolderPresentationMode = FolderPresentationMode.POPUP_OVERLAY,
        popupMaxColumns: Int = 4,
    ): SmartFolderEntity {
        val existing = smartFolderDao.getFolders()
        val entity = SmartFolderEntity(
            folderId = "fld_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Smart Folder" },
            iconName = iconName,
            tintHex = tintHex,
            presentationMode = presentationMode.name,
            popupMaxColumns = popupMaxColumns.coerceIn(2, 5),
            sortOrder = existing.size,
        )
        smartFolderDao.upsertFolder(entity)
        return entity
    }

    suspend fun updateFolder(folder: SmartFolderEntity) {
        smartFolderDao.upsertFolder(folder)
    }

    suspend fun deleteFolder(folderId: String) {
        smartFolderDao.deleteFolder(folderId)
    }

    suspend fun reorderFolders(fromIndex: Int, toIndex: Int) {
        val current = smartFolderDao.getFolders()
        val reordered = FolderOrderReducer.reindexFolders(FolderOrderReducer.moveIndex(current, fromIndex, toIndex))
        smartFolderDao.upsertFolders(reordered)
    }

    suspend fun addAppToFolder(folderId: String, app: InstalledAppInfo): DeckFolderItemEntity {
        val existing = smartFolderDao.getItemsForFolder(folderId)
        val entity = DeckFolderItemEntity(
            itemId = "itm_${UUID.randomUUID().toString().take(8)}",
            folderId = folderId,
            itemType = DeckItemType.APP.name,
            sortOrder = nextSortOrder(existing),
            label = app.label,
            payloadJson = json.encodeToString(AppPayload(app.packageName, app.activityName)),
        )
        smartFolderDao.upsertItem(entity)
        return entity
    }

    suspend fun addShortcutToFolder(
        folderId: String,
        label: String,
        uriOrIntent: String,
        iconName: String = "shortcut",
        tintHex: String = "#38BDF8",
        customIconPath: String? = null,
    ): DeckFolderItemEntity {
        val existing = smartFolderDao.getItemsForFolder(folderId)
        val entity = DeckFolderItemEntity(
            itemId = "itm_${UUID.randomUUID().toString().take(8)}",
            folderId = folderId,
            itemType = DeckItemType.SHORTCUT.name,
            sortOrder = nextSortOrder(existing),
            label = label.trim().ifBlank { "Shortcut" },
            payloadJson = json.encodeToString(
                ShortcutPayload(
                    uriOrIntent = uriOrIntent.trim(),
                    iconName = iconName,
                    tintHex = tintHex,
                    customIconPath = customIconPath,
                ),
            ),
        )
        smartFolderDao.upsertItem(entity)
        return entity
    }

    suspend fun updateShortcutItem(
        itemId: String,
        label: String,
        uriOrIntent: String,
        iconName: String,
        tintHex: String,
        customIconPath: String?,
    ): DeckFolderItemEntity? {
        val existing = smartFolderDao.getAllItems().firstOrNull { it.itemId == itemId } ?: return null
        val oldPayload = decodeShortcutPayload(existing.payloadJson)
        if (oldPayload?.customIconPath != customIconPath) {
            ShortcutIconStore.deleteIcon(oldPayload?.customIconPath)
        }
        val updated = existing.copy(
            label = label.trim().ifBlank { "Shortcut" },
            payloadJson = json.encodeToString(
                ShortcutPayload(
                    uriOrIntent = uriOrIntent.trim(),
                    iconName = iconName,
                    tintHex = tintHex,
                    customIconPath = customIconPath,
                ),
            ),
        )
        smartFolderDao.upsertItem(updated)
        return updated
    }

    suspend fun addInternalWidgetToFolder(
        folderId: String,
        label: String,
        moduleType: WidgetModuleType,
    ): DeckFolderItemEntity {
        val existing = smartFolderDao.getItemsForFolder(folderId)
        val entity = DeckFolderItemEntity(
            itemId = "itm_${UUID.randomUUID().toString().take(8)}",
            folderId = folderId,
            itemType = DeckItemType.INTERNAL_WIDGET.name,
            sortOrder = nextSortOrder(existing),
            label = label.trim().ifBlank { moduleType.label },
            payloadJson = json.encodeToString(InternalWidgetPayload(moduleType = moduleType)),
        )
        smartFolderDao.upsertItem(entity)
        return entity
    }

    suspend fun addExternalWidgetToFolder(
        folderId: String,
        label: String,
        hostWidgetId: Int,
        providerComponent: String,
    ): DeckFolderItemEntity {
        val existing = smartFolderDao.getItemsForFolder(folderId)
        val entity = DeckFolderItemEntity(
            itemId = "itm_${UUID.randomUUID().toString().take(8)}",
            folderId = folderId,
            itemType = DeckItemType.EXTERNAL_APPWIDGET_HOOK.name,
            sortOrder = nextSortOrder(existing),
            label = label.trim().ifBlank { "3rd-Party Widget" },
            payloadJson = json.encodeToString(
                com.raindroid.app.data.db.ExternalAppWidgetPayload(
                    hostWidgetId = hostWidgetId,
                    providerComponent = providerComponent,
                ),
            ),
        )
        smartFolderDao.upsertItem(entity)
        return entity
    }

    suspend fun reorderFolderItems(folderId: String, fromIndex: Int, toIndex: Int) {
        val current = smartFolderDao.getItemsForFolder(folderId)
        val reordered = FolderOrderReducer.reindexItems(FolderOrderReducer.moveIndex(current, fromIndex, toIndex))
        smartFolderDao.upsertItems(reordered)
    }

    suspend fun moveItemToFolder(itemId: String, fromFolderId: String, toFolderId: String) {
        if (fromFolderId == toFolderId) return
        val source = smartFolderDao.getItemsForFolder(fromFolderId)
        val target = smartFolderDao.getItemsForFolder(toFolderId)
        val (updatedSource, updatedTarget) = FolderOrderReducer.moveItemToFolder(source, target, itemId, toFolderId)
        smartFolderDao.upsertItems(updatedSource + updatedTarget)
    }

    private fun nextSortOrder(existing: List<DeckFolderItemEntity>): Int =
        (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1

    private fun mergeGridUpdatesWithNormalizedSortOrder(
        allFolderItems: List<DeckFolderItemEntity>,
        updatedAppItems: List<DeckFolderItemEntity>,
    ): List<DeckFolderItemEntity> {
        val updatedById = updatedAppItems.associateBy { it.itemId }
        val merged = allFolderItems.map { original ->
            updatedById[original.itemId]?.let { updated ->
                original.copy(gridSlot = updated.gridSlot)
            } ?: original
        }
        return FolderOrderReducer.reindexItems(merged)
    }

    suspend fun moveItemToGridSlot(folderId: String, itemId: String, targetSlot: Int, columns: Int) {
        val current = smartFolderDao.getItemsForFolder(folderId)
        val appItems = current.filter { it.itemType == DeckItemType.APP.name || it.itemType == DeckItemType.SHORTCUT.name }
        val updated = FolderGridLayoutReducer.moveItemToSlot(
            items = appItems,
            itemId = itemId,
            targetSlot = targetSlot,
            columns = columns,
        )
        smartFolderDao.upsertItems(mergeGridUpdatesWithNormalizedSortOrder(current, updated))
    }

    suspend fun compactFolderGrid(folderId: String) {
        val current = smartFolderDao.getItemsForFolder(folderId)
        val appItems = current.filter { it.itemType == DeckItemType.APP.name || it.itemType == DeckItemType.SHORTCUT.name }
        val compacted = FolderGridLayoutReducer.compactGrid(appItems)
        smartFolderDao.upsertItems(mergeGridUpdatesWithNormalizedSortOrder(current, compacted))
    }

    suspend fun deleteItem(itemId: String) {
        val existing = smartFolderDao.getAllItems().firstOrNull { it.itemId == itemId }
        if (existing?.itemType == DeckItemType.SHORTCUT.name) {
            decodeShortcutPayload(existing.payloadJson)?.customIconPath?.let { path ->
                ShortcutIconStore.deleteIcon(path)
            }
        }
        smartFolderDao.deleteItem(itemId)
        if (existing != null) {
            val remaining = smartFolderDao.getItemsForFolder(existing.folderId)
            if (remaining.isNotEmpty()) {
                smartFolderDao.upsertItems(FolderOrderReducer.reindexItems(remaining))
            }
        }
    }

    fun decodeAppPayload(payloadJson: String): AppPayload? =
        runCatching { json.decodeFromString<AppPayload>(payloadJson) }.getOrNull()

    fun decodeShortcutPayload(payloadJson: String): ShortcutPayload? =
        runCatching { json.decodeFromString<ShortcutPayload>(payloadJson) }.getOrNull()

    fun decodeInternalWidgetPayload(payloadJson: String): InternalWidgetPayload? =
        runCatching { json.decodeFromString<InternalWidgetPayload>(payloadJson) }.getOrNull()

    fun decodeExternalWidgetPayload(payloadJson: String): com.raindroid.app.data.db.ExternalAppWidgetPayload? =
        runCatching { json.decodeFromString<com.raindroid.app.data.db.ExternalAppWidgetPayload>(payloadJson) }.getOrNull()

    fun launchApp(packageName: String, activityName: String = ""): Boolean {
        val intent = if (activityName.isNotBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchShortcut(uriOrIntent: String): Boolean {
        val trimmed = uriOrIntent.trim()
        if (trimmed.isEmpty()) return false
        val intent = if (trimmed.startsWith("intent:", ignoreCase = true)) {
            runCatching { Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME) }.getOrNull()
        } else {
            val normalized = if ("://" in trimmed) trimmed else "https://$trimmed"
            Intent(Intent.ACTION_VIEW, normalized.toUri())
        } ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun ensureStarterFoldersSeeded() {
        if (smartFolderDao.getFolders().isNotEmpty()) return
        val deck = createFolder(
            name = "Quick Dock",
            iconName = "widget_drawer",
            tintHex = "#38BDF8",
            presentationMode = FolderPresentationMode.POPUP_OVERLAY,
        )
        addInternalWidgetToFolder(deck.folderId, "Media Console", WidgetModuleType.MEDIA)
        addInternalWidgetToFolder(deck.folderId, "Month Calendar", WidgetModuleType.CALENDAR)
        addInternalWidgetToFolder(deck.folderId, "Notes & Checklists", WidgetModuleType.NOTES)
        addInternalWidgetToFolder(deck.folderId, "Device Telemetry", WidgetModuleType.TELEMETRY)
        addShortcutToFolder(
            folderId = deck.folderId,
            label = "RainDroid GitHub",
            uriOrIntent = "https://github.com/Tortugas12/RainDroid",
            iconName = "shortcut",
            tintHex = "#6366F1",
        )
    }
}
