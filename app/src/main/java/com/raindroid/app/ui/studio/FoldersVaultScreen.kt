package com.raindroid.app.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.nav.VaultTab
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.core.ui.RainSectionHeader
import com.raindroid.app.data.db.ChecklistItem
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.FolderPresentationMode
import com.raindroid.app.data.db.PinnedNoteEntity
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.repo.FolderGridLayoutReducer
import com.raindroid.app.data.repo.InstalledAppInfo
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.popup.DeckPopupActivity
import com.raindroid.app.ui.popup.ThirdPartyWidgetPickerDialog
import com.raindroid.app.widget.WidgetBitmapMemory
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.coroutines.launch

@Composable
fun FoldersVaultScreen(
    container: AppContainer,
    activeTab: VaultTab,
    onSelectTab: (VaultTab) -> Unit,
    isWideScreen: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val folders by container.appLauncherRepository.foldersFlow.collectAsState(initial = emptyList())
    val allItems by container.appLauncherRepository.allItemsFlow.collectAsState(initial = emptyList())
    val installedApps by container.appLauncherRepository.installedApps.collectAsState()
    val notes by container.notesRepository.notesFlow.collectAsState(initial = emptyList())

    var createFolderOpen by remember { mutableStateOf(false) }
    var assignItemsFolder by remember { mutableStateOf<SmartFolderEntity?>(null) }
    var arrangeGridFolder by remember { mutableStateOf<SmartFolderEntity?>(null) }
    var createNoteOpen by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<PinnedNoteEntity?>(null) }
    var addShortcutFolderId by remember { mutableStateOf<String?>(null) }
    var editingShortcutItem by remember { mutableStateOf<DeckFolderItemEntity?>(null) }

    var widgetPickerFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingEmbedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingEmbedWidgetId by rememberSaveable { mutableIntStateOf(-1) }
    var pendingEmbedProvider by rememberSaveable { mutableStateOf<String?>(null) }

    fun clearPendingEmbed() {
        pendingEmbedFolderId = null
        pendingEmbedWidgetId = -1
        pendingEmbedProvider = null
    }

    fun finalizeEmbeddedWidget(folderId: String, appWidgetId: Int) {
        val info = container.thirdPartyWidgetHostManager.getAppWidgetInfo(appWidgetId)
        if (info == null) {
            container.thirdPartyWidgetHostManager.deleteAppWidgetId(appWidgetId)
            clearPendingEmbed()
            return
        }
        val label = container.thirdPartyWidgetHostManager.loadProviderLabel(info)
        val component = info.provider.flattenToString()
        scope.launch {
            container.appLauncherRepository.addExternalWidgetToFolder(
                folderId = folderId,
                label = label,
                hostWidgetId = appWidgetId,
                providerComponent = component,
            )
            container.widgetSyncCoordinator.requestRefresh("external_widget_embedded")
            android.widget.Toast.makeText(context, "Embedded $label into Smart Folder", android.widget.Toast.LENGTH_SHORT).show()
        }
        clearPendingEmbed()
    }

    val widgetConfigureLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val fId = pendingEmbedFolderId
        val wId = pendingEmbedWidgetId
        if (result.resultCode == android.app.Activity.RESULT_OK && fId != null && wId >= 0) {
            finalizeEmbeddedWidget(fId, wId)
        } else if (wId >= 0) {
            container.thirdPartyWidgetHostManager.deleteAppWidgetId(wId)
            clearPendingEmbed()
        }
    }

    fun continueAfterBind(folderId: String, appWidgetId: Int, info: android.appwidget.AppWidgetProviderInfo?) {
        val resolved = info
            ?: container.thirdPartyWidgetHostManager.getAppWidgetInfo(appWidgetId)
            ?: pendingEmbedProvider?.let(android.content.ComponentName::unflattenFromString)
                ?.let(container.thirdPartyWidgetHostManager::findProvider)
        if (resolved != null && container.thirdPartyWidgetHostManager.requiresConfiguration(resolved)) {
            val cfgIntent = container.thirdPartyWidgetHostManager.createConfigureIntent(appWidgetId, resolved)
            if (cfgIntent != null) {
                runCatching { widgetConfigureLauncher.launch(cfgIntent) }
                    .onFailure { finalizeEmbeddedWidget(folderId, appWidgetId) }
                return
            }
        }
        finalizeEmbeddedWidget(folderId, appWidgetId)
    }

    val widgetBindLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val fId = pendingEmbedFolderId
        val wId = pendingEmbedWidgetId
        if (result.resultCode == android.app.Activity.RESULT_OK && fId != null && wId >= 0) {
            continueAfterBind(fId, wId, null)
        } else {
            if (wId >= 0) container.thirdPartyWidgetHostManager.deleteAppWidgetId(wId)
            clearPendingEmbed()
            android.widget.Toast.makeText(context, "Widget binding was canceled or denied.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun launchEmbedThirdPartyWidget(folderId: String) {
        widgetPickerFolderId = folderId
    }

    val columns = if (isWideScreen) 2 else 1
    val itemsByFolder = remember(allItems) { allItems.groupBy { it.folderId } }
    val allShortcuts = remember(allItems) { allItems.filter { it.itemType == DeckItemType.SHORTCUT.name } }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top-level root header — NO Back button (Screen Parity Matrix)
        item(span = { GridItemSpan(columns) }) {
            if (isWideScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Folders & Vault", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Smart Folders, hidden interactive widgets, pinned checklists & shortcuts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { createNoteOpen = true }) {
                            Text(text = "New Note", maxLines = 1, softWrap = false)
                        }
                        Button(onClick = { createFolderOpen = true }) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Add),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "New Folder", maxLines = 1, softWrap = false)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(text = "Folders & Vault", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Smart Folders, hidden interactive widgets, pinned checklists & shortcuts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { createNoteOpen = true }) {
                            Text(text = "New Note", maxLines = 1, softWrap = false)
                        }
                        Button(onClick = { createFolderOpen = true }) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Add),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "New Folder", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Segmented Filter
        item(span = { GridItemSpan(columns) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VaultTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        label = { Text(text = tab.label) },
                    )
                }
            }
        }

        when (activeTab) {
            VaultTab.SMART_FOLDERS -> {
                if (folders.isEmpty()) {
                    item(span = { GridItemSpan(columns) }) {
                        RainEmptyState(
                            iconRes = RainDroidIcons.Folder,
                            title = "No Smart Folders yet",
                            message = "Create a Smart Folder to group apps, web shortcuts, and hidden interactive Compose widgets.",
                            primaryActionLabel = "Create Smart Folder",
                            onPrimaryAction = { createFolderOpen = true },
                        )
                    }
                } else {
                    items(folders, key = { it.folderId }) { folder ->
                        val fItems = itemsByFolder[folder.folderId].orEmpty()
                        SmartFolderVaultCard(
                            folder = folder,
                            items = fItems,
                            allFolders = folders,
                            onPreviewPopup = {
                                context.startActivity(DeckPopupActivity.createIntent(context, folder.folderId, -1))
                            },
                            onManageItems = { assignItemsFolder = folder },
                            onArrangeGrid = { arrangeGridFolder = folder },
                            onToggleMode = {
                                val nextMode = if (folder.presentationMode == FolderPresentationMode.POPUP_OVERLAY.name) {
                                    FolderPresentationMode.INLINE_EXPANSION.name
                                } else {
                                    FolderPresentationMode.POPUP_OVERLAY.name
                                }
                                scope.launch {
                                    container.appLauncherRepository.updateFolder(folder.copy(presentationMode = nextMode))
                                    container.widgetSyncCoordinator.requestRefresh("folder_mode_toggled")
                                }
                            },
                            onMoveItemUp = { idx ->
                                if (idx > 0) {
                                    scope.launch {
                                        container.appLauncherRepository.reorderFolderItems(folder.folderId, idx, idx - 1)
                                        container.widgetSyncCoordinator.requestRefresh("folder_item_reordered")
                                    }
                                }
                            },
                            onMoveItemDown = { idx ->
                                if (idx < fItems.lastIndex) {
                                    scope.launch {
                                        container.appLauncherRepository.reorderFolderItems(folder.folderId, idx, idx + 1)
                                        container.widgetSyncCoordinator.requestRefresh("folder_item_reordered")
                                    }
                                }
                            },
                            onMoveItemToFolder = { itemId, targetFolderId ->
                                scope.launch {
                                    container.appLauncherRepository.moveItemToFolder(itemId, folder.folderId, targetFolderId)
                                    container.widgetSyncCoordinator.requestRefresh("folder_item_moved")
                                }
                            },
                            onEditShortcut = { editingShortcutItem = it },
                            onDeleteItem = { itemId ->
                                scope.launch {
                                    fItems.firstOrNull { it.itemId == itemId }?.let { removing ->
                                        if (removing.itemType == DeckItemType.EXTERNAL_APPWIDGET_HOOK.name) {
                                            container.appLauncherRepository.decodeExternalWidgetPayload(removing.payloadJson)
                                                ?.let { container.thirdPartyWidgetHostManager.deleteAppWidgetId(it.hostWidgetId) }
                                        }
                                    }
                                    container.appLauncherRepository.deleteItem(itemId)
                                    container.widgetSyncCoordinator.requestRefresh("folder_item_deleted")
                                }
                            },
                            onDeleteFolder = {
                                scope.launch {
                                    container.appLauncherRepository.deleteFolder(folder.folderId)
                                    container.widgetSyncCoordinator.requestRefresh("folder_deleted")
                                }
                            },
                        )
                    }
                }
            }

            VaultTab.PINNED_NOTES -> {
                if (notes.isEmpty()) {
                    item(span = { GridItemSpan(columns) }) {
                        RainEmptyState(
                            iconRes = RainDroidIcons.Note,
                            title = "No notes in Vault",
                            message = "Create a note or interactive checklist, or share directly from Google Keep.",
                            primaryActionLabel = "New Note",
                            onPrimaryAction = { createNoteOpen = true },
                        )
                    }
                } else {
                    items(notes, key = { it.id }) { note ->
                        val checklist = container.notesRepository.decodeChecklist(note.checklistJson)
                        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row {
                                    TextButton(onClick = {
                                        scope.launch {
                                            container.notesRepository.togglePinned(note.id)
                                            container.widgetSyncCoordinator.requestRefresh("note_pin_toggled")
                                        }
                                    }) {
                                        Text(text = if (note.isPinned) "Pinned" else "Pin")
                                    }
                                    IconButton(onClick = { editingNote = note }) {
                                        Icon(
                                            painter = painterResource(RainDroidIcons.Edit),
                                            contentDescription = "Edit note",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            container.notesRepository.deleteNote(note.id)
                                            container.widgetSyncCoordinator.requestRefresh("note_deleted")
                                        }
                                    }) {
                                        Icon(
                                            painter = painterResource(RainDroidIcons.Delete),
                                            contentDescription = "Delete note",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            if (note.body.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = note.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            checklist.forEach { chk ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                container.notesRepository.toggleChecklistItem(note.id, chk.id)
                                                container.widgetSyncCoordinator.requestRefresh("vault_checklist_toggled")
                                            }
                                        },
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                if (chk.checked) RainDroidIcons.CheckboxOn else RainDroidIcons.CheckboxOff,
                                            ),
                                            contentDescription = null,
                                            tint = if (chk.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = chk.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        textDecoration = if (chk.checked) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            VaultTab.SHORTCUTS -> {
                item(span = { GridItemSpan(columns) }) {
                    RainSectionHeader(
                        title = "Custom Web & Deep-Link Shortcuts",
                        subtitle = "Launch URLs, web apps, or Android intent URIs from widgets & Command Palette",
                        actionLabel = "Add Shortcut",
                        onAction = {
                            val targetFolder = folders.firstOrNull()?.folderId
                            if (targetFolder != null) {
                                addShortcutFolderId = targetFolder
                            } else {
                                createFolderOpen = true
                            }
                        },
                    )
                }
                if (allShortcuts.isEmpty()) {
                    item(span = { GridItemSpan(columns) }) {
                        RainEmptyState(
                            iconRes = RainDroidIcons.Shortcut,
                            title = "No custom shortcuts yet",
                            message = "Add web links or deep-link URIs into any Smart Folder.",
                            primaryActionLabel = "Add Shortcut",
                            onPrimaryAction = {
                                addShortcutFolderId = folders.firstOrNull()?.folderId
                            },
                        )
                    }
                } else {
                    items(allShortcuts, key = { it.itemId }) { item ->
                        val payload = container.appLauncherRepository.decodeShortcutPayload(item.payloadJson)
                        val customBmp = remember(payload?.customIconPath) {
                            WidgetBitmapMemory.loadShortcutIconBitmap(payload?.customIconPath, 96)
                        }
                        val shortcutTint = payload?.tintHex?.let { Color(ColorMath.parseHex(it)) }
                            ?: MaterialTheme.colorScheme.primary
                        RainCard(
                            surfaceStyle = SurfaceStyle.SOLID_CARD,
                            onClick = {
                                payload?.let { container.appLauncherRepository.launchShortcut(it.uriOrIntent) }
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(shortcutTint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (customBmp != null && !customBmp.isRecycled) {
                                        Image(
                                            bitmap = customBmp.asImageBitmap(),
                                            contentDescription = item.label,
                                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(
                                                RainDroidIcons.byKey(payload?.iconName ?: "shortcut"),
                                            ),
                                            contentDescription = item.label,
                                            tint = shortcutTint,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = item.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = payload?.uriOrIntent.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { editingShortcutItem = item }) {
                                    Icon(
                                        painter = painterResource(RainDroidIcons.Edit),
                                        contentDescription = "Edit shortcut",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        container.appLauncherRepository.deleteItem(item.itemId)
                                        container.widgetSyncCoordinator.requestRefresh("shortcut_deleted")
                                    }
                                }) {
                                    Icon(
                                        painter = painterResource(RainDroidIcons.Delete),
                                        contentDescription = "Delete shortcut",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (createFolderOpen) {
        CreateFolderDialog(
            onDismiss = { createFolderOpen = false },
            onCreate = { name, iconKey, tintHex, mode ->
                scope.launch {
                    container.appLauncherRepository.createFolder(name, iconKey, tintHex, mode)
                    container.widgetSyncCoordinator.requestRefresh("folder_created")
                }
                createFolderOpen = false
            },
        )
    }

    assignItemsFolder?.let { folder ->
        LaunchedEffect(Unit) {
            if (installedApps.isEmpty()) {
                container.appLauncherRepository.loadInstalledApps()
            }
        }
        AssignFolderItemsDialog(
            folder = folder,
            installedApps = installedApps,
            onDismiss = { assignItemsFolder = null },
            onAddApp = { app ->
                scope.launch {
                    container.appLauncherRepository.addAppToFolder(folder.folderId, app)
                    container.widgetSyncCoordinator.requestRefresh("folder_app_added")
                }
            },
            onAddHiddenWidget = { moduleType ->
                scope.launch {
                    container.appLauncherRepository.addInternalWidgetToFolder(folder.folderId, moduleType.label, moduleType)
                    container.widgetSyncCoordinator.requestRefresh("folder_widget_added")
                }
            },
            onOpenShortcutCreator = {
                assignItemsFolder = null
                addShortcutFolderId = folder.folderId
            },
            onEmbedThirdPartyWidget = {
                assignItemsFolder = null
                launchEmbedThirdPartyWidget(folder.folderId)
            },
        )
    }

    addShortcutFolderId?.let { fId ->
        ShortcutEditorDialog(
            onDismiss = { addShortcutFolderId = null },
            onSave = { label, uri, iconName, tintHex, customIconPath ->
                scope.launch {
                    container.appLauncherRepository.addShortcutToFolder(
                        folderId = fId,
                        label = label,
                        uriOrIntent = uri,
                        iconName = iconName,
                        tintHex = tintHex,
                        customIconPath = customIconPath,
                    )
                    container.widgetSyncCoordinator.requestRefresh("shortcut_updated")
                }
                addShortcutFolderId = null
            },
        )
    }

    editingShortcutItem?.let { item ->
        val existingPayload = container.appLauncherRepository.decodeShortcutPayload(item.payloadJson)
        ShortcutEditorDialog(
            initialLabel = item.label,
            initialUri = existingPayload?.uriOrIntent ?: "https://",
            initialIconName = existingPayload?.iconName ?: "shortcut",
            initialTintHex = existingPayload?.tintHex ?: "#38BDF8",
            initialCustomIconPath = existingPayload?.customIconPath,
            onDismiss = { editingShortcutItem = null },
            onSave = { label, uri, iconName, tintHex, customIconPath ->
                scope.launch {
                    container.appLauncherRepository.updateShortcutItem(
                        itemId = item.itemId,
                        label = label,
                        uriOrIntent = uri,
                        iconName = iconName,
                        tintHex = tintHex,
                        customIconPath = customIconPath,
                    )
                    container.widgetSyncCoordinator.requestRefresh("shortcut_updated")
                }
                editingShortcutItem = null
            },
        )
    }

    if (createNoteOpen || editingNote != null) {
        val current = editingNote
        NoteEditorDialog(
            initialNote = current,
            initialChecklist = current?.let { container.notesRepository.decodeChecklist(it.checklistJson) }.orEmpty(),
            onDismiss = {
                createNoteOpen = false
                editingNote = null
            },
            onSave = { title, body, checklist ->
                scope.launch {
                    container.notesRepository.upsertNote(
                        id = current?.id,
                        title = title,
                        body = body,
                        checklist = checklist,
                        isPinned = current?.isPinned ?: true,
                    )
                    container.widgetSyncCoordinator.requestRefresh("note_saved")
                }
                createNoteOpen = false
                editingNote = null
            },
        )
    }

    arrangeGridFolder?.let { folder ->
        val fItems = itemsByFolder[folder.folderId].orEmpty()
        val appItems = fItems.filter {
            it.itemType == DeckItemType.APP.name || it.itemType == DeckItemType.SHORTCUT.name
        }
        ArrangeFolderGridDialog(
            folder = folder,
            appItems = appItems,
            onMoveToSlot = { itemId, targetSlot, cols ->
                scope.launch {
                    container.appLauncherRepository.moveItemToGridSlot(
                        folderId = folder.folderId,
                        itemId = itemId,
                        targetSlot = targetSlot,
                        columns = cols,
                    )
                    container.widgetSyncCoordinator.requestRefresh("folder_grid_arranged")
                }
            },
            onCompact = {
                scope.launch {
                    container.appLauncherRepository.compactFolderGrid(folder.folderId)
                    container.widgetSyncCoordinator.requestRefresh("folder_grid_compacted")
                }
            },
            onDismiss = { arrangeGridFolder = null },
        )
    }

    widgetPickerFolderId?.let { fId ->
        ThirdPartyWidgetPickerDialog(
            container = container,
            onDismiss = { widgetPickerFolderId = null },
            onSelectProvider = { info ->
                widgetPickerFolderId = null
                val allocatedId = container.thirdPartyWidgetHostManager.allocateAppWidgetId()
                pendingEmbedFolderId = fId
                pendingEmbedWidgetId = allocatedId
                pendingEmbedProvider = info.provider.flattenToString()
                val bindIntent = container.thirdPartyWidgetHostManager.bindIfAllowedOrCreateIntent(allocatedId, info)
                if (bindIntent != null) {
                    runCatching { widgetBindLauncher.launch(bindIntent) }.onFailure {
                        container.thirdPartyWidgetHostManager.deleteAppWidgetId(allocatedId)
                        clearPendingEmbed()
                        android.widget.Toast.makeText(context, "Unable to bind 3rd-party widget.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } else {
                    continueAfterBind(fId, allocatedId, info)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartFolderVaultCard(
    folder: SmartFolderEntity,
    items: List<DeckFolderItemEntity>,
    allFolders: List<SmartFolderEntity>,
    onPreviewPopup: () -> Unit,
    onManageItems: () -> Unit,
    onArrangeGrid: () -> Unit,
    onToggleMode: () -> Unit,
    onMoveItemUp: (Int) -> Unit,
    onMoveItemDown: (Int) -> Unit,
    onMoveItemToFolder: (String, String) -> Unit,
    onEditShortcut: (DeckFolderItemEntity) -> Unit,
    onDeleteItem: (String) -> Unit,
    onDeleteFolder: () -> Unit,
) {
    val tint = Color(ColorMath.parseHex(folder.tintHex))
    val modeLabel = if (folder.presentationMode == FolderPresentationMode.POPUP_OVERLAY.name) {
        "Floating Dock"
    } else {
        "Inline Tray"
    }

    RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(RainDroidIcons.byKey(folder.iconName)),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = folder.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${items.size} items · $modeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onToggleMode) {
                Text(text = modeLabel, maxLines = 1, softWrap = false)
            }
            IconButton(onClick = onDeleteFolder) {
                Icon(
                    painter = painterResource(RainDroidIcons.Delete),
                    contentDescription = "Delete folder",
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedButton(
                onClick = onManageItems,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(text = "Add Items", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onArrangeGrid,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(text = "Arrange Grid", maxLines = 1, softWrap = false)
            }
            Button(
                onClick = onPreviewPopup,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(text = "Open Dock", maxLines = 1, softWrap = false)
            }
        }

        if (items.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            items.forEachIndexed { idx, item ->
                val typeTag = when (item.itemType) {
                    DeckItemType.INTERNAL_WIDGET.name -> "Widget"
                    DeckItemType.SHORTCUT.name -> "Link"
                    DeckItemType.EXTERNAL_APPWIDGET_HOOK.name -> "Host"
                    else -> "App"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$typeTag · ${item.label}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.itemType == DeckItemType.SHORTCUT.name) {
                        IconButton(onClick = { onEditShortcut(item) }, modifier = Modifier.size(26.dp)) {
                            Icon(painter = painterResource(RainDroidIcons.Edit), contentDescription = "Edit shortcut", modifier = Modifier.size(14.dp))
                        }
                    }
                    IconButton(onClick = { onMoveItemUp(idx) }, modifier = Modifier.size(26.dp)) {
                        Icon(painter = painterResource(RainDroidIcons.ArrowUp), contentDescription = "Move up", modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { onMoveItemDown(idx) }, modifier = Modifier.size(26.dp)) {
                        Icon(painter = painterResource(RainDroidIcons.ArrowDown), contentDescription = "Move down", modifier = Modifier.size(14.dp))
                    }
                    val otherFolder = allFolders.firstOrNull { it.folderId != folder.folderId }
                    if (otherFolder != null) {
                        TextButton(onClick = { onMoveItemToFolder(item.itemId, otherFolder.folderId) }) {
                            Text(text = "Move", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(onClick = { onDeleteItem(item.itemId) }, modifier = Modifier.size(26.dp)) {
                        Icon(painter = painterResource(RainDroidIcons.Close), contentDescription = "Remove", modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, FolderPresentationMode) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("folder") }
    var tintHex by remember { mutableStateOf("#38BDF8") }
    var mode by remember { mutableStateOf(FolderPresentationMode.POPUP_OVERLAY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "New Smart Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(text = "Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == FolderPresentationMode.POPUP_OVERLAY,
                        onClick = { mode = FolderPresentationMode.POPUP_OVERLAY },
                        label = { Text(text = "Floating Deck") },
                    )
                    FilterChip(
                        selected = mode == FolderPresentationMode.INLINE_EXPANSION,
                        onClick = { mode = FolderPresentationMode.INLINE_EXPANSION },
                        label = { Text(text = "Inline Tray") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("#38BDF8", "#6366F1", "#10B981", "#D97706", "#EC4899").forEach { hex ->
                        FilterChip(
                            selected = tintHex == hex,
                            onClick = { tintHex = hex },
                            label = { Text(text = hex.removePrefix("#")) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RainDroidIcons.folderIconChoices.take(5).forEach { (key, res) ->
                        IconButton(onClick = { iconKey = key }) {
                            Icon(
                                painter = painterResource(res),
                                contentDescription = key,
                                tint = if (iconKey == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name, iconKey, tintHex, mode) }) {
                Text(text = "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "Cancel") }
        },
    )
}

@Composable
private fun AssignFolderItemsDialog(
    folder: SmartFolderEntity,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onAddApp: (InstalledAppInfo) -> Unit,
    onAddHiddenWidget: (WidgetModuleType) -> Unit,
    onOpenShortcutCreator: () -> Unit,
    onEmbedThirdPartyWidget: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    // Full LazyColumn over ALL installed apps — zero truncation
    val filteredApps = remember(installedApps, search) {
        if (search.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Add to ${folder.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Hidden Interactive Widgets", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        WidgetModuleType.MEDIA,
                        WidgetModuleType.CALENDAR,
                        WidgetModuleType.NOTES,
                        WidgetModuleType.TELEMETRY,
                    ).forEach { mod ->
                        FilterChip(
                            selected = false,
                            onClick = { onAddHiddenWidget(mod) },
                            label = { Text(text = mod.label.substringBefore(" ")) },
                        )
                    }
                }
                OutlinedButton(onClick = onEmbedThirdPartyWidget, modifier = Modifier.fillMaxWidth()) {
                    Text(text = "+ Embed 3rd-Party Widget")
                }
                OutlinedButton(onClick = onOpenShortcutCreator, modifier = Modifier.fillMaxWidth()) {
                    Text(text = "Add Custom Web / Deep-Link Shortcut")
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(text = "Search installed apps (${installedApps.size})…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(onClick = { onAddApp(app) }) {
                                Text(text = "Add")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(text = "Done") }
        },
    )
}

@Composable
private fun NoteEditorDialog(
    initialNote: PinnedNoteEntity?,
    initialChecklist: List<ChecklistItem>,
    onDismiss: () -> Unit,
    onSave: (String, String, List<ChecklistItem>) -> Unit,
) {
    var title by remember { mutableStateOf(initialNote?.title.orEmpty()) }
    var body by remember { mutableStateOf(initialNote?.body.orEmpty()) }
    var checklistLines by remember {
        mutableStateOf(initialChecklist.joinToString("\n") { it.text })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (initialNote == null) "New Pinned Note" else "Edit Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(text = "Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(text = "Body (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = checklistLines,
                    onValueChange = { checklistLines = it },
                    label = { Text(text = "Checklist items (one per line)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val items = checklistLines
                        .split("\n")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .mapIndexed { idx, txt ->
                            val prev = initialChecklist.firstOrNull { it.text == txt }
                            ChecklistItem(
                                id = prev?.id ?: "chk_${System.currentTimeMillis()}_$idx",
                                text = txt,
                                checked = prev?.checked ?: false,
                            )
                        }
                    onSave(title, body, items)
                },
            ) {
                Text(text = "Save Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "Cancel") }
        },
    )
}

@Composable
private fun ArrangeFolderGridDialog(
    folder: SmartFolderEntity,
    appItems: List<DeckFolderItemEntity>,
    onMoveToSlot: (itemId: String, targetSlot: Int, columns: Int) -> Unit,
    onCompact: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cols = folder.popupMaxColumns.coerceIn(2, 5)
    val initialRows = remember(folder.folderId, appItems.size) {
        maxOf(2, FolderGridLayoutReducer.buildGrid(appItems, cols).size / cols)
    }
    var minRows by remember(folder.folderId) { mutableIntStateOf(initialRows) }
    var selectedItemId by remember(folder.folderId) { mutableStateOf<String?>(null) }

    val gridSlots = remember(appItems, cols, minRows) {
        FolderGridLayoutReducer.buildGrid(appItems, cols, minRows = minRows)
    }
    val tint = Color(ColorMath.parseHex(folder.tintHex))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Arrange ${folder.name}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (selectedItemId == null) {
                        "Tap an app to select it, then tap any empty space or app to move or swap."
                    } else {
                        "Tap any empty cell or another app to place the selected item."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                gridSlots.chunked(cols).forEachIndexed { rowIdx, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEachIndexed { colIdx, entry ->
                            val slotIndex = rowIdx * cols + colIdx
                            val isSelected = entry != null && entry.itemId == selectedItemId
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                    entry != null -> tint.copy(alpha = 0.12f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        entry != null -> tint.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    },
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val currentSelected = selectedItemId
                                        if (currentSelected == null) {
                                            if (entry != null) {
                                                selectedItemId = entry.itemId
                                            }
                                        } else if (entry?.itemId == currentSelected) {
                                            selectedItemId = null
                                        } else {
                                            onMoveToSlot(currentSelected, slotIndex, cols)
                                            selectedItemId = null
                                        }
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (entry == null) {
                                        Text(
                                            text = if (selectedItemId != null) "Place" else "Empty",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            textAlign = TextAlign.Center,
                                        )
                                    } else {
                                        Text(
                                            text = entry.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { minRows = (minRows + 1).coerceAtMost(8) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "+ Add Row")
                    }
                    OutlinedButton(
                        onClick = {
                            selectedItemId = null
                            minRows = 2
                            onCompact()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "Compact")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(text = "Done")
            }
        },
    )
}

