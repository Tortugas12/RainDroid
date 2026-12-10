package com.raindroid.app.ui.canvas

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.InstalledAppInfo
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.popup.ThirdPartyWidgetPickerDialog
import com.raindroid.app.ui.studio.ShortcutEditorDialog
import com.raindroid.app.widget.FullDeckReceiver
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.PinWidgetConfirmedReceiver
import com.raindroid.app.widget.WidgetArchetype
import com.raindroid.app.widget.WidgetConfigRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class StudioWorkbenchTab(val title: String) {
    LAYOUT("Layout"),
    THEME("Theme"),
    CARD("Card"),
}

@Composable
fun DashboardStudioScreen(
    container: AppContainer,
    isWideScreen: Boolean,
    onOpenCommandPalette: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dashboardConfig by remember { mutableStateOf(container.widgetConfigRepository.getCachedDashboardConfig()) }
    var lastSavedSnapshot by remember { mutableStateOf(dashboardConfig) }
    var selectedTab by rememberSaveable { mutableStateOf(StudioWorkbenchTab.LAYOUT) }
    var selectedTileId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedWallpaperIdx by rememberSaveable { mutableIntStateOf(0) }
    var cardGalleryOpen by remember { mutableStateOf(false) }
    var pendingCellTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var customThemeDialogOpen by remember { mutableStateOf(false) }
    var cachedWeather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var appsLoading by remember { mutableStateOf(true) }
    var isCanvasManipulating by remember { mutableStateOf(false) }
    var addShortcutFolderId by rememberSaveable { mutableStateOf<String?>(null) }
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
            container.widgetSyncCoordinator.requestRefresh("studio_external_widget_embedded")
            Toast.makeText(context, "Embedded $label into Smart Folder", Toast.LENGTH_SHORT).show()
        }
        clearPendingEmbed()
    }

    val widgetConfigureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val fId = pendingEmbedFolderId
        val wId = pendingEmbedWidgetId
        if (result.resultCode == Activity.RESULT_OK && fId != null && wId >= 0) {
            finalizeEmbeddedWidget(fId, wId)
        } else if (wId >= 0) {
            container.thirdPartyWidgetHostManager.deleteAppWidgetId(wId)
            clearPendingEmbed()
        }
    }

    fun continueAfterBind(folderId: String, appWidgetId: Int, info: AppWidgetProviderInfo?) {
        val resolved = info
            ?: container.thirdPartyWidgetHostManager.getAppWidgetInfo(appWidgetId)
            ?: pendingEmbedProvider?.let(ComponentName::unflattenFromString)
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

    val widgetBindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val fId = pendingEmbedFolderId
        val wId = pendingEmbedWidgetId
        if (result.resultCode == Activity.RESULT_OK && fId != null && wId >= 0) {
            continueAfterBind(fId, wId, null)
        } else {
            if (wId >= 0) container.thirdPartyWidgetHostManager.deleteAppWidgetId(wId)
            clearPendingEmbed()
            Toast.makeText(context, "Widget binding was canceled or denied.", Toast.LENGTH_SHORT).show()
        }
    }

    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    val mediaTrack by container.mediaPlaybackController.state.collectAsState()
    val notes by container.notesRepository.notesFlow.collectAsState(initial = emptyList())
    val folders by container.appLauncherRepository.foldersFlow.collectAsState(initial = emptyList())
    val allFolderItems by container.appLauncherRepository.allItemsFlow.collectAsState(initial = emptyList())
    val rawNotifs by container.notificationSummaryRepository.rawNotifications.collectAsState()
    val telemetry = remember { container.deviceTelemetryRepository.readSnapshot() }
    val calEvents = remember(prefs.visibleCalendarIds) {
        if (container.calendarRepository.hasCalendarPermission()) container.calendarRepository.queryAgenda(prefs.visibleCalendarIds, 5) else emptyList()
    }

    LaunchedEffect(Unit) {
        if (dashboardConfig == null) {
            val defaultFolderId = container.appLauncherRepository.getFolders().firstOrNull()?.folderId
            val loaded = container.widgetConfigRepository.getOrCreateDashboardConfig(defaultFolderId)
            lastSavedSnapshot = loaded; dashboardConfig = loaded
        }
        cachedWeather = container.weatherRepository.loadCachedSnapshot()
        installedApps = container.appLauncherRepository.loadInstalledApps()
        appsLoading = false
    }

    LaunchedEffect(dashboardConfig) {
        val cfg = dashboardConfig ?: return@LaunchedEffect
        if (cfg == lastSavedSnapshot) return@LaunchedEffect
        delay(250L)
        container.widgetConfigRepository.saveDashboardConfig(cfg)
        container.widgetSyncCoordinator.refreshAllWidgetsNow("studio_auto_save")
        lastSavedSnapshot = cfg
    }

    val cfg = dashboardConfig
    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        Row(modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Dashboard", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                Text(text = "Live", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenCommandPalette) { Icon(painter = painterResource(RainDroidIcons.Search), contentDescription = "Command Palette", modifier = Modifier.size(20.dp)) }
            IconButton(onClick = { selectedWallpaperIdx = (selectedWallpaperIdx + 1) % SimulatedWallpaper.entries.size }) {
                Icon(painter = painterResource(RainDroidIcons.SkinPack), contentDescription = "Cycle Wallpaper", modifier = Modifier.size(20.dp))
            }
            FilledTonalButton(onClick = { Toast.makeText(context, requestPinDashboardWidget(context), Toast.LENGTH_LONG).show() }) { Text("Pin Widget") }
        }
        HorizontalDivider()

        if (cfg == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val liveData = CanvasLivePreviewData(prefs, cachedWeather, mediaTrack, telemetry, calEvents, rawNotifs, notes, folders, allFolderItems)
            val wallpaper = SimulatedWallpaper.entries[selectedWallpaperIdx % SimulatedWallpaper.entries.size]
            val canvasPane: @Composable (Modifier) -> Unit = { paneMod ->
                Column(
                    modifier = paneMod
                        .verticalScroll(rememberScrollState(), enabled = !isCanvasManipulating)
                        .padding(12.dp),
                ) {
                    InteractiveGridCanvas(
                        config = cfg, liveData = liveData, wallpaper = wallpaper, selectedTileId = selectedTileId, isDesktopGrid = isWideScreen,
                        onSelectTile = { id -> selectedTileId = id; if (id != null) selectedTab = StudioWorkbenchTab.CARD },
                        onTapEmptyCell = { col, row -> pendingCellTarget = col to row; cardGalleryOpen = true },
                        onMoveTileAbsolute = { id, col, row -> dashboardConfig = cfg.copy(canvasSpec = GridLayoutReducer.moveTile(cfg.canvasSpec, id, col, row, isWideScreen)) },
                        onResizeTileAbsolute = { id, col, row, cSpan, rSpan ->
                            dashboardConfig = cfg.copy(
                                canvasSpec = GridLayoutReducer.resizeTile(
                                    spec = cfg.canvasSpec,
                                    tileId = id,
                                    newColSpan = cSpan,
                                    newRowSpan = rSpan,
                                    newCol = col,
                                    newRow = row,
                                    isDesktop = isWideScreen,
                                ),
                            )
                        },
                        onAddRow = { dashboardConfig = cfg.copy(canvasSpec = GridLayoutReducer.growRows(cfg.canvasSpec, 1)) },
                        onTrimRow = { dashboardConfig = cfg.copy(canvasSpec = GridLayoutReducer.trimEmptyBottomRows(cfg.canvasSpec)) },
                        onManipulationActiveChanged = { isCanvasManipulating = it },
                    )
                }
            }
            val workbenchPane: @Composable (Modifier) -> Unit = { paneMod ->
                Column(modifier = paneMod) {
                    @Suppress("DEPRECATION")
                    TabRow(selectedTabIndex = selectedTab.ordinal) {
                        StudioWorkbenchTab.entries.forEach { tab -> Tab(selected = selectedTab == tab, onClick = { selectedTab = tab }, text = { Text(tab.title) }) }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        when (selectedTab) {
                            StudioWorkbenchTab.LAYOUT -> StudioLayoutTab(
                                config = cfg, onUpdateConfig = { dashboardConfig = it },
                                onOpenAddCard = { pendingCellTarget = null; cardGalleryOpen = true },
                                onApplyTemplate = { tpl ->
                                    val next = container.widgetConfigRepository.instantiateFromTemplate(WidgetConfigRepository.DASHBOARD_WIDGET_ID, tpl, folders.firstOrNull()?.folderId)
                                    dashboardConfig = next; selectedTileId = next.canvasSpec.tiles.firstOrNull()?.id
                                },
                                onResetToBentoDefault = {
                                    val pack = BuiltInSkinPacks.byId(cfg.themeTokens.baseSkinPackId.orEmpty()) ?: BuiltInSkinPacks.frostedGlassDeck
                                    dashboardConfig = container.widgetConfigRepository.buildDefaultConfig(WidgetConfigRepository.DASHBOARD_WIDGET_ID, WidgetArchetype.FULL_DECK, pack, folders.firstOrNull()?.folderId)
                                    selectedTileId = null
                                },
                            )
                            StudioWorkbenchTab.THEME -> StudioThemeTab(cfg, { dashboardConfig = it }, { customThemeDialogOpen = true })
                            StudioWorkbenchTab.CARD -> StudioCardTab(
                                config = cfg, tile = cfg.canvasSpec.tiles.firstOrNull { it.id == selectedTileId }, isDesktopGrid = isWideScreen,
                                folders = folders, allFolderItems = allFolderItems, installedApps = installedApps, appsLoading = appsLoading,
                                onUpdateConfig = { dashboardConfig = it }, onSelectTile = { selectedTileId = it },
                                onOpenAddCard = { pendingCellTarget = null; cardGalleryOpen = true },
                                onCreateFolder = { name, tileId ->
                                    scope.launch {
                                        val created = container.appLauncherRepository.createFolder(name = name)
                                        dashboardConfig = cfg.copy(canvasSpec = GridLayoutReducer.updateTileCustomConfig(cfg.canvasSpec, tileId, null, created.folderId, true))
                                    }
                                },
                                onAddAppToFolder = { fId, app ->
                                    scope.launch {
                                        container.appLauncherRepository.addAppToFolder(fId, app)
                                        container.widgetSyncCoordinator.requestRefresh("studio_folder_app_added")
                                    }
                                },
                                onAddShortcutToFolder = { fId -> addShortcutFolderId = fId },
                                onEditShortcut = { item -> editingShortcutItem = item },
                                onAddInternalWidgetToFolder = { fId, module ->
                                    scope.launch {
                                        container.appLauncherRepository.addInternalWidgetToFolder(fId, module.label, module)
                                        container.widgetSyncCoordinator.requestRefresh("studio_folder_widget_added")
                                    }
                                },
                                onEmbedThirdPartyWidget = { fId -> widgetPickerFolderId = fId },
                                onReorderFolderItem = { fId, from, to ->
                                    scope.launch {
                                        container.appLauncherRepository.reorderFolderItems(fId, from, to)
                                        container.widgetSyncCoordinator.requestRefresh("studio_folder_reordered")
                                    }
                                },
                                onRemoveFolderItem = { itemId ->
                                    scope.launch {
                                        allFolderItems.firstOrNull { it.itemId == itemId }?.let { removing ->
                                            if (removing.itemType == DeckItemType.EXTERNAL_APPWIDGET_HOOK.name) {
                                                container.appLauncherRepository.decodeExternalWidgetPayload(removing.payloadJson)
                                                    ?.let { container.thirdPartyWidgetHostManager.deleteAppWidgetId(it.hostWidgetId) }
                                            }
                                        }
                                        container.appLauncherRepository.deleteItem(itemId)
                                        container.widgetSyncCoordinator.requestRefresh("studio_folder_item_removed")
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (isWideScreen) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    canvasPane(Modifier.weight(1f).fillMaxHeight()); VerticalDivider(); workbenchPane(Modifier.width(380.dp).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    canvasPane(Modifier.weight(0.52f).fillMaxWidth()); HorizontalDivider(); workbenchPane(Modifier.weight(0.48f).fillMaxWidth())
                }
            }
        }
    }

    if (cardGalleryOpen && cfg != null) {
        AddCardGallerySheet(
            targetCellHint = pendingCellTarget,
            onSelectModule = { module ->
                val t = pendingCellTarget
                val newTile = GridTileSpec(
                    id = "tile_${java.util.UUID.randomUUID().toString().take(6)}",
                    moduleType = module,
                    col = t?.first ?: 0,
                    row = t?.second ?: 0,
                    colSpan = module.defaultColSpan,
                    rowSpan = module.defaultRowSpan,
                    folderId = folders.firstOrNull()?.folderId,
                )
                val nextSpec = if (t != null) GridLayoutReducer.addTileAt(cfg.canvasSpec, newTile, t.first, t.second, isWideScreen)
                else GridLayoutReducer.addTile(cfg.canvasSpec, newTile, isWideScreen)
                dashboardConfig = cfg.copy(canvasSpec = nextSpec); selectedTileId = newTile.id
                selectedTab = StudioWorkbenchTab.CARD; cardGalleryOpen = false; pendingCellTarget = null
            },
            onDismiss = { cardGalleryOpen = false; pendingCellTarget = null },
        )
    }

    if (customThemeDialogOpen && cfg != null) {
        CustomThemeEditorDialog(
            initialTokens = cfg.themeTokens, onDismiss = { customThemeDialogOpen = false },
            onSave = { tokens, presetName ->
                dashboardConfig = cfg.copy(themeTokens = tokens)
                if (!presetName.isNullOrBlank()) scope.launch { container.widgetConfigRepository.saveCustomPreset(presetName, tokens, cfg.containerSurfaceStyle) }
                customThemeDialogOpen = false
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
                    container.widgetSyncCoordinator.requestRefresh("studio_shortcut_added")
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
                    container.widgetSyncCoordinator.requestRefresh("studio_shortcut_updated")
                }
                editingShortcutItem = null
            },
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
                        Toast.makeText(context, "Unable to bind 3rd-party widget.", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    continueAfterBind(fId, allocatedId, info)
                }
            },
        )
    }
}

private fun requestPinDashboardWidget(context: Context): String {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return "This launcher does not support 1-tap widget pinning. Long-press your home screen -> Widgets -> RainDroid."
    val provider = ComponentName(context, FullDeckReceiver::class.java)
    val callbackIntent = Intent(context, PinWidgetConfirmedReceiver::class.java).apply {
        putExtra(PinWidgetConfirmedReceiver.EXTRA_ARCHETYPE, WidgetArchetype.FULL_DECK.name)
    }
    val pi = PendingIntent.getBroadcast(context, WidgetArchetype.FULL_DECK.ordinal, callbackIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    return if (manager.requestPinAppWidget(provider, null, pi)) "Requested home screen pin for RainDroid Dashboard."
    else "Your launcher declined automatic pinning. Long-press your home screen and add RainDroid Dashboard from Widgets."
}
