package com.raindroid.app.ui.canvas

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.RainDroidTheme
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.di.AppContainer
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Interactive Visual Grid Canvas & Deep Styling Studio.
 * Supports responsive 2-pane desktop (>= 840dp) and stacked phone layouts,
 * live wallpaper-backed HUD previews, drag-and-drop cell moves, span resizing,
 * and per-card CardStyleOverride editing.
 */
class WidgetCanvasActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(Activity.RESULT_CANCELED)
        val container = (application as RainDroidApplication).container

        setContent {
            var draftConfig by remember { mutableStateOf<DecodedWidgetConfig?>(null) }
            LaunchedEffect(appWidgetId) {
                val prefs = container.preferencesRepository.snapshot()
                val defaultPack = BuiltInSkinPacks.byId(prefs.activeSkinPackId) ?: BuiltInSkinPacks.frostedGlassDeck
                val defaultFolderId = container.appLauncherRepository.getFolders().firstOrNull()?.folderId
                draftConfig = container.widgetConfigRepository.getOrCreateConfig(
                    appWidgetId = appWidgetId,
                    skinPack = defaultPack,
                    defaultFolderId = defaultFolderId,
                )
            }

            RainDroidTheme(tokens = draftConfig?.themeTokens) {
                val current = draftConfig
                if (current != null) {
                    WidgetCanvasEditorScreen(
                        config = current,
                        container = container,
                        onUpdateConfig = { draftConfig = it },
                        onSaveAndClose = { finalConfig ->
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

    companion object {
        fun createIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetCanvasActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetCanvasEditorScreen(
    config: DecodedWidgetConfig,
    container: AppContainer,
    onUpdateConfig: (DecodedWidgetConfig) -> Unit,
    onSaveAndClose: (DecodedWidgetConfig) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    val mediaTrack by container.mediaPlaybackController.state.collectAsState()
    val notes by container.notesRepository.notesFlow.collectAsState(initial = emptyList())
    val folders by container.appLauncherRepository.foldersFlow.collectAsState(initial = emptyList())
    val rawNotifs by container.notificationSummaryRepository.rawNotifications.collectAsState()
    var cachedWeather by remember { mutableStateOf<WeatherSnapshot?>(null) }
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
    }

    var selectedTileId by remember { mutableStateOf<String?>(null) }
    var selectedWallpaper by remember { mutableStateOf(SimulatedWallpaper.MIDNIGHT_AURORA) }
    var addTileDialogOpen by remember { mutableStateOf(false) }

    val liveData = CanvasLivePreviewData(
        preferences = prefs,
        weather = cachedWeather,
        mediaTrack = mediaTrack,
        telemetry = telemetry,
        calendarEvents = calEvents,
        notifications = rawNotifs,
        notes = notes,
        folders = folders,
    )

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                    if (selectedTileId != null) {
                        selectedTileId = null
                    } else {
                        onClose()
                    }
                    true
                } else {
                    false
                }
            },
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            val isWide = maxWidth >= 840.dp
            val selectedTile = config.canvasSpec.tiles.firstOrNull { it.id == selectedTileId }

            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar with Close/Back, editable widget name (zero raw IDs!), Add Tile, and Save Widget
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Back),
                            contentDescription = "Close canvas editor",
                        )
                    }
                    OutlinedTextField(
                        value = config.displayName,
                        onValueChange = { onUpdateConfig(config.copy(displayName = it)) },
                        label = { Text(text = "Widget Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = { addTileDialogOpen = true }) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Add),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Add Tile")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                container.widgetConfigRepository.saveConfig(config)
                                container.widgetSyncCoordinator.requestImmediateWidgetRefresh(
                                    appWidgetId = config.appWidgetId,
                                    reason = "canvas_saved",
                                )
                                Toast.makeText(context, "Saved ${config.displayName}", Toast.LENGTH_SHORT).show()
                                onSaveAndClose(config)
                            }
                        },
                    ) {
                        Text(text = "Save Widget")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Wallpaper backdrop switcher
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SimulatedWallpaper.entries.forEach { wp ->
                        FilterChip(
                            selected = selectedWallpaper == wp,
                            onClick = { selectedWallpaper = wp },
                            label = { Text(text = wp.label) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val canvasPane: @Composable (Modifier) -> Unit = { paneMod ->
                    Column(
                        modifier = paneMod,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (config.canvasSpec.tiles.isEmpty()) {
                            RainEmptyState(
                                iconRes = RainDroidIcons.Widgets,
                                title = "Blank HUD Canvas",
                                message = "Add Clock, Weather, Telemetry circular gauges, Media, Notes, or Smart Folder tiles.",
                                primaryActionLabel = "Add First Tile",
                                onPrimaryAction = { addTileDialogOpen = true },
                            )
                        } else {
                            InteractiveGridCanvas(
                                config = config,
                                liveData = liveData,
                                wallpaper = selectedWallpaper,
                                selectedTileId = selectedTileId,
                                isDesktopGrid = isWide,
                                onSelectTile = { selectedTileId = it },
                                onMoveTileByDelta = { tileId, dCol, dRow ->
                                    val tile = config.canvasSpec.tiles.firstOrNull { it.id == tileId } ?: return@InteractiveGridCanvas
                                    val updatedSpec = GridLayoutReducer.moveTile(
                                        spec = config.canvasSpec,
                                        tileId = tileId,
                                        targetCol = tile.col + dCol,
                                        targetRow = tile.row + dRow,
                                        isDesktop = isWide,
                                    )
                                    onUpdateConfig(config.copy(canvasSpec = updatedSpec))
                                },
                            )
                        }
                    }
                }

                val inspectorPane: @Composable (Modifier) -> Unit = { paneMod ->
                    StyleStudioInspector(
                        config = config,
                        selectedTile = selectedTile,
                        modifier = paneMod,
                        onApplySkinPack = { pack ->
                            onUpdateConfig(
                                config.copy(
                                    themeTokens = pack.themeTokens,
                                    containerSurfaceStyle = pack.containerSurfaceStyle,
                                ),
                            )
                        },
                        onUpdateContainerSurface = { surface ->
                            onUpdateConfig(config.copy(containerSurfaceStyle = surface))
                        },
                        onUpdateContainerAlpha = { alpha ->
                            onUpdateConfig(
                                config.copy(themeTokens = config.themeTokens.copy(surfaceAlpha = alpha)),
                            )
                        },
                        onUpdateContainerRadius = { radius ->
                            onUpdateConfig(
                                config.copy(themeTokens = config.themeTokens.copy(cornerRadiusDp = radius)),
                            )
                        },
                        onUpdateTileOverride = { tileId, override ->
                            val updatedSpec = GridLayoutReducer.updateTileStyle(config.canvasSpec, tileId, override)
                            onUpdateConfig(config.copy(canvasSpec = updatedSpec))
                        },
                        onResizeTile = { tileId, newColSpan, newRowSpan ->
                            val updatedSpec = GridLayoutReducer.resizeTile(
                                spec = config.canvasSpec,
                                tileId = tileId,
                                newColSpan = newColSpan,
                                newRowSpan = newRowSpan,
                                isDesktop = isWide,
                            )
                            onUpdateConfig(config.copy(canvasSpec = updatedSpec))
                        },
                        onMoveTile = { tileId, targetCol, targetRow ->
                            val updatedSpec = GridLayoutReducer.moveTile(
                                spec = config.canvasSpec,
                                tileId = tileId,
                                targetCol = targetCol,
                                targetRow = targetRow,
                                isDesktop = isWide,
                            )
                            onUpdateConfig(config.copy(canvasSpec = updatedSpec))
                        },
                        onRemoveTile = { tileId ->
                            val updatedSpec = GridLayoutReducer.removeTile(config.canvasSpec, tileId)
                            if (selectedTileId == tileId) selectedTileId = null
                            onUpdateConfig(config.copy(canvasSpec = updatedSpec))
                        },
                        onSaveCustomPreset = {
                            scope.launch {
                                container.widgetConfigRepository.saveCustomPreset(
                                    name = "${config.displayName} Skin",
                                    tokens = config.themeTokens,
                                    surfaceStyle = config.containerSurfaceStyle,
                                    canvasSpec = config.canvasSpec,
                                )
                                Toast.makeText(context, "Saved Skin Preset", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        canvasPane(
                            Modifier
                                .weight(1.25f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                        )
                        inspectorPane(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        canvasPane(Modifier.fillMaxWidth())
                        inspectorPane(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    if (addTileDialogOpen) {
        AlertDialog(
            onDismissRequest = { addTileDialogOpen = false },
            title = { Text(text = "Add Tile to Canvas") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WidgetModuleType.entries.forEach { module ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val tile = GridTileSpec(
                                    id = "tile_${UUID.randomUUID().toString().take(6)}",
                                    moduleType = module,
                                    col = 0,
                                    row = 0,
                                    colSpan = 2,
                                    rowSpan = 1,
                                    folderId = if (module == WidgetModuleType.SMART_FOLDER) folders.firstOrNull()?.folderId else null,
                                )
                                val updatedSpec = GridLayoutReducer.addTile(config.canvasSpec, tile)
                                onUpdateConfig(config.copy(canvasSpec = updatedSpec))
                                selectedTileId = tile.id
                                addTileDialogOpen = false
                            },
                            label = { Text(text = module.label) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addTileDialogOpen = false }) { Text(text = "Close") }
            },
        )
    }
}
