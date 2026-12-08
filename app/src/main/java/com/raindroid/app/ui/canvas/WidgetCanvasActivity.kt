package com.raindroid.app.ui.canvas

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.RainDroidTheme
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.core.design.WidgetDesignTemplate
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.InstalledAppInfo
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.di.AppContainer
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridCanvasSpec
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.WidgetArchetype
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
private data class CanvasDraftSnapshot(
    val appWidgetId: Int,
    val displayName: String,
    val archetype: WidgetArchetype,
    val canvasSpec: GridCanvasSpec,
    val themeTokens: ThemeTokens,
    val containerSurfaceStyle: SurfaceStyle,
    val profileId: String,
    val showSettingsGear: Boolean,
)

internal object CanvasDraftCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(config: DecodedWidgetConfig): String = json.encodeToString(
        CanvasDraftSnapshot(
            appWidgetId = config.appWidgetId,
            displayName = config.displayName,
            archetype = config.archetype,
            canvasSpec = config.canvasSpec,
            themeTokens = config.themeTokens,
            containerSurfaceStyle = config.containerSurfaceStyle,
            profileId = config.profileId,
            showSettingsGear = config.showSettingsGear,
        ),
    )

    fun decode(raw: String): DecodedWidgetConfig? = runCatching {
        val snap = json.decodeFromString<CanvasDraftSnapshot>(
            GridLayoutReducer.migrateLegacyCanvasJson(raw),
        )
        DecodedWidgetConfig(
            appWidgetId = snap.appWidgetId,
            displayName = snap.displayName,
            archetype = snap.archetype,
            canvasSpec = snap.canvasSpec,
            themeTokens = snap.themeTokens,
            containerSurfaceStyle = snap.containerSurfaceStyle,
            profileId = snap.profileId,
            showSettingsGear = snap.showSettingsGear,
            updatedAtEpochMs = 0L,
        )
    }.getOrNull()

    fun isDirty(initialJson: String?, currentJson: String?): Boolean =
        initialJson != null && currentJson != null && initialJson != currentJson
}

/**
 * Play-Store-Grade Direct-Manipulation Visual Grid Canvas & Placement Picker Activity.
 * - When launched for a newly placed widget (no existing config yet), opens in Placement Picker Mode
 *   (My Saved Widgets | Pre-Made Templates | Start Blank) with 1-tap Use Widget or Customize.
 * - In Editor Mode, provides a clean 56dp Top Bar, full-bleed draggable/resizable canvas,
 *   contextual floating toolbar, pinned floating bottom dock, 15-card Visual Gallery Sheet,
 *   compact 3-tab inspector, rotation-safe draft preservation, and unsaved-changes Back guard.
 */
class WidgetCanvasActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val templateIdExtra = intent?.getStringExtra(EXTRA_TEMPLATE_ID)
        val forceEditor = intent?.getBooleanExtra(EXTRA_START_IN_EDITOR, false) ?: false

        setResult(Activity.RESULT_CANCELED)
        val container = (application as RainDroidApplication).container

        setContent {
            var initialConfigJson by rememberSaveable(appWidgetId, templateIdExtra) { mutableStateOf<String?>(null) }
            var draftConfigJson by rememberSaveable(appWidgetId, templateIdExtra) { mutableStateOf<String?>(null) }
            var editingDesignId by rememberSaveable(appWidgetId, templateIdExtra) { mutableStateOf<String?>(null) }
            var showPlacementPicker by rememberSaveable(appWidgetId, templateIdExtra) { mutableStateOf(false) }

            var draftConfig by remember {
                mutableStateOf(draftConfigJson?.let { CanvasDraftCodec.decode(it) })
            }

            LaunchedEffect(appWidgetId, templateIdExtra) {
                val restoredJson = draftConfigJson
                if (restoredJson != null) {
                    if (draftConfig == null) {
                        draftConfig = CanvasDraftCodec.decode(restoredJson)
                    }
                    if (draftConfig != null) {
                        return@LaunchedEffect
                    }
                }

                val existing = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    container.widgetConfigRepository.getExistingConfig(appWidgetId)
                } else {
                    null
                }
                val defaultFolderId = container.appLauncherRepository.getFolders().firstOrNull()?.folderId

                val loaded: DecodedWidgetConfig = if (templateIdExtra != null) {
                    val savedEntity = container.widgetConfigRepository.getAllSavedDesignsRaw()
                        .firstOrNull { it.designId == templateIdExtra }
                    editingDesignId = savedEntity?.designId
                    val tpl = savedEntity?.let { container.widgetConfigRepository.decodeSavedDesign(it) }
                        ?: BuiltInWidgetTemplates.byId(templateIdExtra)
                        ?: BuiltInWidgetTemplates.obsidianHud
                    showPlacementPicker = false
                    container.widgetConfigRepository.instantiateFromTemplate(
                        appWidgetId = appWidgetId,
                        template = tpl,
                        defaultFolderId = defaultFolderId,
                    )
                } else if (existing != null) {
                    showPlacementPicker = false
                    existing
                } else {
                    val prefs = container.preferencesRepository.snapshot()
                    val pack = BuiltInSkinPacks.byId(prefs.activeSkinPackId) ?: BuiltInSkinPacks.frostedGlassDeck
                    showPlacementPicker = !forceEditor
                    container.widgetConfigRepository.buildDefaultConfig(
                        appWidgetId = appWidgetId,
                        archetype = WidgetArchetype.FULL_DECK,
                        skinPack = pack,
                        defaultFolderId = defaultFolderId,
                    )
                }

                val encoded = CanvasDraftCodec.encode(loaded)
                initialConfigJson = encoded
                draftConfigJson = encoded
                draftConfig = loaded
            }

            RainDroidTheme(tokens = draftConfig?.themeTokens) {
                val current = draftConfig
                if (current != null) {
                    if (showPlacementPicker) {
                        WidgetPlacementPickerScreen(
                            appWidgetId = appWidgetId,
                            container = container,
                            onUseTemplate = { template ->
                                val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                setResult(Activity.RESULT_OK, resultIntent)
                                Toast.makeText(this, "Placed ${template.name}", Toast.LENGTH_SHORT).show()
                                finish()
                            },
                            onCustomizeTemplate = { config ->
                                val encoded = CanvasDraftCodec.encode(config)
                                initialConfigJson = encoded
                                draftConfigJson = encoded
                                draftConfig = config
                                showPlacementPicker = false
                            },
                            onStartBlank = {
                                val blank = current.copy(
                                    displayName = "Custom HUD",
                                    canvasSpec = GridCanvasSpec(columnsPhone = 4, columnsDesktop = 6, minRows = 3, tiles = emptyList()),
                                )
                                val encoded = CanvasDraftCodec.encode(blank)
                                initialConfigJson = encoded
                                draftConfigJson = encoded
                                draftConfig = blank
                                showPlacementPicker = false
                            },
                            onCancel = { finish() },
                        )
                    } else {
                        DirectManipulationCanvasScreen(
                            config = current,
                            initialConfigJson = initialConfigJson,
                            container = container,
                            editingDesignId = editingDesignId,
                            onUpdateConfig = { updated ->
                                draftConfig = updated
                                draftConfigJson = CanvasDraftCodec.encode(updated)
                            },
                            onSaveAndClose = { finalConfig ->
                                val encoded = CanvasDraftCodec.encode(finalConfig)
                                initialConfigJson = encoded
                                draftConfigJson = encoded
                                val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, finalConfig.appWidgetId)
                                setResult(Activity.RESULT_OK, resultIntent)
                                finish()
                            },
                            onClose = { finish() },
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_TEMPLATE_ID = "extra_template_id"
        private const val EXTRA_START_IN_EDITOR = "extra_start_in_editor"

        fun createIntent(
            context: Context,
            appWidgetId: Int,
            templateId: String? = null,
            startInEditor: Boolean = true,
        ): Intent = Intent(context, WidgetCanvasActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            if (templateId != null) putExtra(EXTRA_TEMPLATE_ID, templateId)
            putExtra(EXTRA_START_IN_EDITOR, startInEditor)
        }
    }
}

@Composable
private fun WidgetPlacementPickerScreen(
    appWidgetId: Int,
    container: AppContainer,
    onUseTemplate: (WidgetDesignTemplate) -> Unit,
    onCustomizeTemplate: (DecodedWidgetConfig) -> Unit,
    onStartBlank: () -> Unit,
    onCancel: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val savedRaw by container.widgetConfigRepository.savedDesignsFlow.collectAsState(initial = emptyList())
    val savedTemplates = remember(savedRaw) { savedRaw.map { container.widgetConfigRepository.decodeSavedDesign(it) } }
    var tabIndex by remember { mutableIntStateOf(if (savedTemplates.isNotEmpty()) 0 else 1) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean 56dp Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCancel) {
                        Icon(painter = painterResource(RainDroidIcons.Back), contentDescription = "Cancel")
                    }
                    Text(text = "Choose a Widget Design", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onStartBlank) {
                    Text(text = "Start Blank")
                }
            }

            @Suppress("DEPRECATION")
            TabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text(text = "My Saved Widgets (${savedTemplates.size})") },
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text(text = "Pre-Made Templates") },
                )
            }

            val itemsToShow = if (tabIndex == 0) savedTemplates else BuiltInWidgetTemplates.all

            if (itemsToShow.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RainEmptyState(
                        iconRes = RainDroidIcons.Widgets,
                        title = "No saved custom designs yet",
                        message = "Switch to Pre-Made Templates or start a blank canvas, then tap Save to Library to reuse it here anytime.",
                        primaryActionLabel = "Browse Pre-Made Templates",
                        onPrimaryAction = { tabIndex = 1 },
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 260.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(itemsToShow, key = { it.designId }) { tpl ->
                        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
                            CanvasMiniaturePreview(
                                canvasSpec = tpl.canvasSpec,
                                themeTokens = tpl.themeTokens,
                                containerSurfaceStyle = tpl.containerSurfaceStyle,
                                height = 116.dp,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = tpl.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = tpl.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val defaultFolder = container.appLauncherRepository.getFolders().firstOrNull()?.folderId
                                            val config = container.widgetConfigRepository.instantiateFromTemplate(
                                                appWidgetId = appWidgetId,
                                                template = tpl,
                                                defaultFolderId = defaultFolder,
                                            )
                                            container.widgetConfigRepository.saveConfig(config)
                                            container.widgetSyncCoordinator.requestImmediateWidgetRefresh(appWidgetId, "picker_applied")
                                            onUseTemplate(tpl)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(text = "Use Widget")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val defaultFolder = container.appLauncherRepository.getFolders().firstOrNull()?.folderId
                                            val config = container.widgetConfigRepository.instantiateFromTemplate(
                                                appWidgetId = appWidgetId,
                                                template = tpl,
                                                defaultFolderId = defaultFolder,
                                            )
                                            onCustomizeTemplate(config)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(text = "Customize")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectManipulationCanvasScreen(
    config: DecodedWidgetConfig,
    initialConfigJson: String?,
    container: AppContainer,
    onUpdateConfig: (DecodedWidgetConfig) -> Unit,
    onSaveAndClose: (DecodedWidgetConfig) -> Unit,
    onClose: () -> Unit,
    editingDesignId: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    val mediaTrack by container.mediaPlaybackController.state.collectAsState()
    val notes by container.notesRepository.notesFlow.collectAsState(initial = emptyList())
    val folders by container.appLauncherRepository.foldersFlow.collectAsState(initial = emptyList())
    val allFolderItems by container.appLauncherRepository.allItemsFlow.collectAsState(initial = emptyList())
    val rawNotifs by container.notificationSummaryRepository.rawNotifications.collectAsState()
    var cachedWeather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var appsLoading by remember { mutableStateOf(true) }
    val telemetry = remember { container.deviceTelemetryRepository.readSnapshot() }
    val calEvents = remember(prefs.visibleCalendarIds) {
        if (container.calendarRepository.hasCalendarPermission()) {
            container.calendarRepository.queryAgenda(prefs.visibleCalendarIds, daysAhead = 5)
        } else {
            emptyList()
        }
    }

    LaunchedEffect(Unit) {
        cachedWeather = container.weatherRepository.loadCachedSnapshot()
        installedApps = container.appLauncherRepository.loadInstalledApps()
        appsLoading = false
    }

    var quickSetupMode by rememberSaveable {
        mutableStateOf(
            config.canvasSpec.tiles.any {
                it.moduleType == WidgetModuleType.BENTO_STATUS_BAR || it.moduleType == WidgetModuleType.COMMAND_PILL
            },
        )
    }
    var selectedTileId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedWallpaperIdx by rememberSaveable { mutableIntStateOf(0) }
    var renameDialogOpen by remember { mutableStateOf(false) }
    var cardGalleryOpen by remember { mutableStateOf(false) }
    var pendingCellTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var inspectorSheetOpen by remember { mutableStateOf(false) }
    var inspectorStartTab by remember { mutableStateOf(InspectorTab.SURFACE) }
    var skinSheetOpen by remember { mutableStateOf(false) }
    var customThemeDialogOpen by remember { mutableStateOf(false) }
    var gridDialogOpen by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    val currentJson = remember(config) { CanvasDraftCodec.encode(config) }
    val hasUnsavedChanges = CanvasDraftCodec.isDirty(initialConfigJson, currentJson)

    suspend fun performSave() {
        if (config.appWidgetId > 0) {
            container.widgetConfigRepository.saveConfig(config)
            container.widgetSyncCoordinator.refreshWidgetNow(
                appWidgetId = config.appWidgetId,
                reason = "canvas_saved",
            )
            Toast.makeText(context, "Saved ${config.displayName}", Toast.LENGTH_SHORT).show()
        } else {
            container.widgetConfigRepository.saveWidgetDesign(
                config = config,
                designId = editingDesignId,
            )
            Toast.makeText(context, "Saved ${config.displayName} to My Custom Widgets", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestExit() {
        if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onClose()
        }
    }

    BackHandler(enabled = hasUnsavedChanges && !inspectorSheetOpen && !skinSheetOpen && !cardGalleryOpen) {
        showUnsavedDialog = true
    }

    val selectedWallpaper = SimulatedWallpaper.entries[selectedWallpaperIdx % SimulatedWallpaper.entries.size]
    val liveData = CanvasLivePreviewData(
        preferences = prefs,
        weather = cachedWeather,
        mediaTrack = mediaTrack,
        telemetry = telemetry,
        calendarEvents = calEvents,
        notifications = rawNotifs,
        notes = notes,
        folders = folders,
        folderItems = allFolderItems,
    )

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                    when {
                        showUnsavedDialog -> showUnsavedDialog = false
                        inspectorSheetOpen -> inspectorSheetOpen = false
                        skinSheetOpen -> skinSheetOpen = false
                        cardGalleryOpen -> cardGalleryOpen = false
                        selectedTileId != null -> selectedTileId = null
                        else -> requestExit()
                    }
                    true
                } else {
                    false
                }
            },
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp
            val selectedTile = config.canvasSpec.tiles.firstOrNull { it.id == selectedTileId }

            Column(modifier = Modifier.fillMaxSize()) {
                // Clean 56dp Top Bar: Back + Tappable Title Pill + Wallpaper Toggle + Save
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = ::requestExit) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Back),
                                contentDescription = "Close Canvas",
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.clickable { renameDialogOpen = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = config.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    painter = painterResource(RainDroidIcons.Edit),
                                    contentDescription = "Rename widget",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(onClick = { selectedWallpaperIdx++ }) {
                            Icon(
                                painter = painterResource(RainDroidIcons.SkinPack),
                                contentDescription = "Cycle preview wallpaper (${selectedWallpaper.label})",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    performSave()
                                    onSaveAndClose(config)
                                }
                            },
                        ) {
                            Text(text = "Save")
                        }
                    }
                }

                // 2-segment mode switcher: Quick Setup vs. Layout Editor
                TabRow(selectedTabIndex = if (quickSetupMode) 0 else 1) {
                    Tab(
                        selected = quickSetupMode,
                        onClick = { quickSetupMode = true },
                        text = { Text(text = "Quick Setup") },
                    )
                    Tab(
                        selected = !quickSetupMode,
                        onClick = { quickSetupMode = false },
                        text = { Text(text = "Layout Editor") },
                    )
                }

                if (quickSetupMode) {
                    BentoQuickSetupSheet(
                        config = config,
                        installedApps = installedApps,
                        appsLoading = appsLoading,
                        onApplyTemplate = { tpl ->
                            onUpdateConfig(
                                config.copy(
                                    displayName = tpl.name,
                                    archetype = tpl.archetype,
                                    containerSurfaceStyle = tpl.containerSurfaceStyle,
                                    themeTokens = tpl.themeTokens,
                                    canvasSpec = tpl.canvasSpec,
                                ),
                            )
                        },
                        onUpdateConfig = onUpdateConfig,
                        onApplySkinPack = { pack ->
                            onUpdateConfig(
                                config.copy(
                                    themeTokens = pack.themeTokens,
                                    containerSurfaceStyle = pack.containerSurfaceStyle,
                                ),
                            )
                        },
                        onSwitchToLayoutEditor = { quickSetupMode = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                } else {
                    // Full-bleed Canvas Stage (+ slim 340dp side drawer on desktop >= 840dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InteractiveGridCanvas(
                                config = config,
                                liveData = liveData,
                                wallpaper = selectedWallpaper,
                                selectedTileId = selectedTileId,
                                isDesktopGrid = isWide,
                                onSelectTile = { selectedTileId = it },
                                onTapEmptyCell = { col, row ->
                                    pendingCellTarget = col to row
                                    cardGalleryOpen = true
                                },
                                onMoveTileAbsolute = { tileId, targetCol, targetRow ->
                                    val updated = GridLayoutReducer.moveTile(
                                        spec = config.canvasSpec,
                                        tileId = tileId,
                                        targetCol = targetCol,
                                        targetRow = targetRow,
                                        isDesktop = isWide,
                                    )
                                    onUpdateConfig(config.copy(canvasSpec = updated))
                                },
                                onResizeTileAbsolute = { tileId, newCol, newColSpan, newRowSpan ->
                                    val updated = GridLayoutReducer.resizeTile(
                                        spec = config.canvasSpec,
                                        tileId = tileId,
                                        newColSpan = newColSpan,
                                        newRowSpan = newRowSpan,
                                        newCol = newCol,
                                        isDesktop = isWide,
                                    )
                                    onUpdateConfig(config.copy(canvasSpec = updated))
                                },
                                onAddRow = {
                                    onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.growRows(config.canvasSpec)))
                                },
                                onTrimRow = {
                                    onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.trimEmptyBottomRows(config.canvasSpec)))
                                },
                            )

                            // Floating Contextual Toolbar for the selected card
                            if (selectedTile != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    shadowElevation = 8.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${selectedTile.moduleType.label} (${selectedTile.colSpan}×${selectedTile.rowSpan})",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            TextButton(
                                                onClick = {
                                                    inspectorStartTab = InspectorTab.SURFACE
                                                    inspectorSheetOpen = true
                                                },
                                            ) { Text(text = "Style") }
                                            TextButton(
                                                onClick = {
                                                    inspectorStartTab = InspectorTab.CARD_DATA
                                                    inspectorSheetOpen = true
                                                },
                                            ) { Text(text = "Data") }
                                            TextButton(
                                                onClick = {
                                                    val (updated, newId) = GridLayoutReducer.duplicateTile(
                                                        config.canvasSpec,
                                                        selectedTile.id,
                                                        isDesktop = isWide,
                                                    )
                                                    onUpdateConfig(config.copy(canvasSpec = updated))
                                                    selectedTileId = newId
                                                },
                                            ) { Text(text = "Duplicate") }
                                            IconButton(
                                                onClick = {
                                                    onUpdateConfig(
                                                        config.copy(
                                                            canvasSpec = GridLayoutReducer.removeTile(config.canvasSpec, selectedTile.id),
                                                        ),
                                                    )
                                                    selectedTileId = null
                                                },
                                            ) {
                                                Icon(
                                                    painter = painterResource(RainDroidIcons.Delete),
                                                    contentDescription = "Delete card",
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Pinned Floating Bottom Dock (zero scrolling needed to reach core tools)
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                            shadowElevation = 14.dp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = {
                                        pendingCellTarget = null
                                        cardGalleryOpen = true
                                    },
                                ) {
                                    Icon(
                                        painter = painterResource(RainDroidIcons.Add),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = "Add Card")
                                }
                                TextButton(onClick = { skinSheetOpen = true }) {
                                    Text(text = "Skin")
                                }
                                TextButton(onClick = { gridDialogOpen = true }) {
                                    Text(text = "Grid")
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            container.widgetConfigRepository.saveWidgetDesign(
                                                config = config,
                                                designId = editingDesignId,
                                            )
                                            Toast.makeText(context, "Saved '${config.displayName}' to My Widgets", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                ) {
                                    Text(text = "Save to Library", maxLines = 1)
                                }
                                if (config.appWidgetId <= 0) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                val saved = container.widgetConfigRepository.saveWidgetDesign(
                                                    config = config,
                                                    designId = editingDesignId,
                                                )
                                                val feedback = com.raindroid.app.ui.studio.requestPinRainDroidWidget(
                                                    context = context,
                                                    archetype = config.archetype,
                                                    designId = saved.designId,
                                                )
                                                Toast.makeText(context, feedback, Toast.LENGTH_SHORT).show()
                                                onSaveAndClose(config)
                                            }
                                        },
                                    ) {
                                        Text(text = "Save & Pin", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    // Slim 340dp side drawer inspector on desktop (>= 840dp)
                    if (isWide) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .width(340.dp)
                                .fillMaxHeight()
                                .padding(bottom = 14.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                if (selectedTile != null) {
                                    TileStyleInspectorPanel(
                                        config = config,
                                        tile = selectedTile,
                                        folders = folders,
                                        installedApps = installedApps,
                                        initialTab = inspectorStartTab,
                                        onUpdateTileOverride = { id, ov ->
                                            onUpdateConfig(
                                                config.copy(canvasSpec = GridLayoutReducer.updateTileStyle(config.canvasSpec, id, ov)),
                                            )
                                        },
                                        onUpdateTileData = { id, jsonStr, folderId, updFolder ->
                                            onUpdateConfig(
                                                config.copy(
                                                    canvasSpec = GridLayoutReducer.updateTileCustomConfig(
                                                        config.canvasSpec,
                                                        id,
                                                        jsonStr,
                                                        folderId,
                                                        updFolder,
                                                    ),
                                                ),
                                            )
                                        },
                                    )
                                } else {
                                    WidgetSkinSettingsPanel(
                                        config = config,
                                        onApplySkinPack = { pack ->
                                            onUpdateConfig(
                                                config.copy(
                                                    themeTokens = pack.themeTokens,
                                                    containerSurfaceStyle = pack.containerSurfaceStyle,
                                                ),
                                            )
                                        },
                                        onUpdateContainerSurface = { onUpdateConfig(config.copy(containerSurfaceStyle = it)) },
                                        onUpdateContainerAlpha = { alpha ->
                                            onUpdateConfig(config.copy(themeTokens = config.themeTokens.copy(surfaceAlpha = alpha)))
                                        },
                                        onUpdateContainerRadius = { rad ->
                                            onUpdateConfig(config.copy(themeTokens = config.themeTokens.copy(cornerRadiusDp = rad)))
                                        },
                                        onToggleSettingsGear = { onUpdateConfig(config.copy(showSettingsGear = it)) },
                                        onOpenCustomColorStudio = { customThemeDialogOpen = true },
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }

            // Phone compact translucent Bottom Sheet Inspector
            if (!isWide && inspectorSheetOpen && selectedTile != null) {
                ModalBottomSheet(onDismissRequest = { inspectorSheetOpen = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 24.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        TileStyleInspectorPanel(
                            config = config,
                            tile = selectedTile,
                            folders = folders,
                            installedApps = installedApps,
                            initialTab = inspectorStartTab,
                            onUpdateTileOverride = { id, ov ->
                                onUpdateConfig(
                                    config.copy(canvasSpec = GridLayoutReducer.updateTileStyle(config.canvasSpec, id, ov)),
                                )
                            },
                            onUpdateTileData = { id, jsonStr, folderId, updFolder ->
                                onUpdateConfig(
                                    config.copy(
                                        canvasSpec = GridLayoutReducer.updateTileCustomConfig(
                                            config.canvasSpec,
                                            id,
                                            jsonStr,
                                            folderId,
                                            updFolder,
                                        ),
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            if (skinSheetOpen) {
                ModalBottomSheet(onDismissRequest = { skinSheetOpen = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 24.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        WidgetSkinSettingsPanel(
                            config = config,
                            onApplySkinPack = { pack ->
                                onUpdateConfig(
                                    config.copy(
                                        themeTokens = pack.themeTokens,
                                        containerSurfaceStyle = pack.containerSurfaceStyle,
                                    ),
                                )
                            },
                            onUpdateContainerSurface = { onUpdateConfig(config.copy(containerSurfaceStyle = it)) },
                            onUpdateContainerAlpha = { alpha ->
                                onUpdateConfig(config.copy(themeTokens = config.themeTokens.copy(surfaceAlpha = alpha)))
                            },
                            onUpdateContainerRadius = { rad ->
                                onUpdateConfig(config.copy(themeTokens = config.themeTokens.copy(cornerRadiusDp = rad)))
                            },
                            onToggleSettingsGear = { onUpdateConfig(config.copy(showSettingsGear = it)) },
                            onOpenCustomColorStudio = {
                                skinSheetOpen = false
                                customThemeDialogOpen = true
                            },
                        )
                    }
                }
            }

            if (customThemeDialogOpen) {
                CustomThemeEditorDialog(
                    initialTokens = config.themeTokens,
                    onDismiss = { customThemeDialogOpen = false },
                    onSave = { customTokens, presetName ->
                        onUpdateConfig(config.copy(themeTokens = customTokens))
                        scope.launch {
                            container.preferencesRepository.update { cur ->
                                cur.copy(customThemeTokens = customTokens)
                            }
                            if (!presetName.isNullOrBlank()) {
                                container.widgetConfigRepository.saveCustomPreset(
                                    name = presetName,
                                    tokens = customTokens,
                                    surfaceStyle = config.containerSurfaceStyle,
                                    canvasSpec = config.canvasSpec,
                                )
                            }
                        }
                        customThemeDialogOpen = false
                    },
                )
            }

            if (cardGalleryOpen) {
                AddCardGallerySheet(
                    targetCellHint = pendingCellTarget,
                    onSelectModule = { module ->
                        val newTile = GridTileSpec(
                            id = "tile_${UUID.randomUUID().toString().take(6)}",
                            moduleType = module,
                            col = pendingCellTarget?.first ?: 0,
                            row = pendingCellTarget?.second ?: 0,
                            colSpan = module.defaultColSpan,
                            rowSpan = module.defaultRowSpan,
                            folderId = if (module == WidgetModuleType.SMART_FOLDER) {
                                folders.firstOrNull()?.folderId
                            } else {
                                null
                            },
                        )
                        val updatedSpec = if (pendingCellTarget != null) {
                            GridLayoutReducer.addTileAt(
                                spec = config.canvasSpec,
                                tile = newTile,
                                targetCol = pendingCellTarget!!.first,
                                targetRow = pendingCellTarget!!.second,
                                isDesktop = isWide,
                            )
                        } else {
                            GridLayoutReducer.addTile(config.canvasSpec, newTile, isDesktop = isWide)
                        }
                        onUpdateConfig(config.copy(canvasSpec = updatedSpec))
                        selectedTileId = newTile.id
                        pendingCellTarget = null
                        cardGalleryOpen = false
                    },
                    onDismiss = {
                        pendingCellTarget = null
                        cardGalleryOpen = false
                    },
                )
            }

            if (renameDialogOpen) {
                var draftName by remember(config.displayName) { mutableStateOf(config.displayName) }
                AlertDialog(
                    onDismissRequest = { renameDialogOpen = false },
                    title = { Text(text = "Rename Widget") },
                    text = {
                        OutlinedTextField(
                            value = draftName,
                            onValueChange = { draftName = it },
                            label = { Text(text = "Widget Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val cleaned = draftName.trim()
                                if (cleaned.isNotEmpty()) {
                                    onUpdateConfig(config.copy(displayName = cleaned))
                                }
                                renameDialogOpen = false
                            },
                        ) { Text(text = "Apply") }
                    },
                    dismissButton = {
                        TextButton(onClick = { renameDialogOpen = false }) { Text(text = "Cancel") }
                    },
                )
            }

            if (gridDialogOpen) {
                AlertDialog(
                    onDismissRequest = { gridDialogOpen = false },
                    title = { Text(text = "Grid Columns & Rows") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(text = "Phone Columns", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 4, 6).forEach { cols ->
                                    FilterChip(
                                        selected = config.canvasSpec.columnsPhone == cols,
                                        onClick = {
                                            val updated = GridLayoutReducer.reflowToColumns(
                                                config.canvasSpec.copy(columnsPhone = cols),
                                                cols,
                                            )
                                            onUpdateConfig(config.copy(canvasSpec = updated))
                                        },
                                        label = { Text(text = "$cols Cols") },
                                    )
                                }
                            }
                            Text(text = "Visible Rows", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4, 6).forEach { rows ->
                                    FilterChip(
                                        selected = config.canvasSpec.minRows == rows,
                                        onClick = {
                                            onUpdateConfig(config.copy(canvasSpec = config.canvasSpec.copy(minRows = rows)))
                                        },
                                        label = { Text(text = "$rows Rows") },
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val activePack = BuiltInSkinPacks.byId(prefs.activeSkinPackId)
                                        ?: BuiltInSkinPacks.frostedGlassDeck
                                    val defaultCfg = container.widgetConfigRepository.buildDefaultConfig(
                                        appWidgetId = config.appWidgetId,
                                        archetype = config.archetype,
                                        skinPack = activePack,
                                        defaultFolderId = folders.firstOrNull()?.folderId,
                                    )
                                    onUpdateConfig(
                                        config.copy(
                                            canvasSpec = defaultCfg.canvasSpec,
                                            themeTokens = defaultCfg.themeTokens,
                                            containerSurfaceStyle = defaultCfg.containerSurfaceStyle,
                                        ),
                                    )
                                    selectedTileId = null
                                    gridDialogOpen = false
                                    Toast.makeText(context, "Reset to default layout — tap Save to apply", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = "Reset to Default Layout")
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = { gridDialogOpen = false }) { Text(text = "Done") }
                    },
                )
            }

            if (showUnsavedDialog) {
                AlertDialog(
                    onDismissRequest = { showUnsavedDialog = false },
                    title = { Text(text = "Unsaved changes") },
                    text = {
                        Text(text = "Save your changes to '${config.displayName}' before leaving the Canvas Editor?")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                scope.launch {
                                    performSave()
                                    showUnsavedDialog = false
                                    onSaveAndClose(config)
                                }
                            },
                        ) {
                            Text(text = "Save & Exit")
                        }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    showUnsavedDialog = false
                                    onClose()
                                },
                            ) {
                                Text(text = "Discard")
                            }
                            TextButton(onClick = { showUnsavedDialog = false }) {
                                Text(text = "Cancel")
                            }
                        }
                    },
                )
            }
        }
    }
}
