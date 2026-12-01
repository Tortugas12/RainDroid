package com.raindroid.app.ui.studio

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SkinPack
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.core.ui.RainSectionHeader
import com.raindroid.app.core.ui.RainStatusBanner
import com.raindroid.app.core.ui.StatusSeverity
import com.raindroid.app.data.backup.BackupSerializerV2
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.canvas.WidgetCanvasActivity
import com.raindroid.app.widget.CommandPillReceiver
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.FullDeckReceiver
import com.raindroid.app.widget.ModularGridReceiver
import com.raindroid.app.widget.SmartFolderTileReceiver
import com.raindroid.app.widget.WidgetArchetype
import kotlinx.coroutines.launch

@Composable
fun WidgetsHubScreen(
    container: AppContainer,
    isWideScreen: Boolean,
    onOpenCommandPalette: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val rawConfigs by container.widgetConfigRepository.configsFlow.collectAsState(initial = emptyList())
    val decodedConfigs = remember(rawConfigs) { rawConfigs.map { container.widgetConfigRepository.decode(it) } }
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = null)

    var showPinSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DecodedWidgetConfig?>(null) }
    var importSkinDialogOpen by remember { mutableStateOf(false) }
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    val columns = if (isWideScreen) 3 else 1

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Root header — NO Back button on top-level root (Screen Parity Matrix)
        item(span = { GridItemSpan(columns) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    ) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Logo),
                            contentDescription = "RainDroid",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Widgets",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "Rainmeter-style HUDs & home-screen canvas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenCommandPalette) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Command),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = if (isWideScreen) "Command (Ctrl+K)" else "Command")
                    }
                    Button(onClick = { showPinSheet = true }) {
                        Icon(
                            painter = painterResource(RainDroidIcons.PinWidget),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Add Widget")
                    }
                }
            }
        }

        if (pinFeedback != null) {
            item(span = { GridItemSpan(columns) }) {
                RainStatusBanner(
                    severity = StatusSeverity.INFO,
                    title = "Home Screen Pinning",
                    detail = pinFeedback.orEmpty(),
                    actionLabel = "Dismiss",
                    onAction = { pinFeedback = null },
                )
            }
        }

        // Starter Skin Packs Gallery
        item(span = { GridItemSpan(columns) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainSectionHeader(
                    title = "Rainmeter Starter Skin Packs",
                    subtitle = "1-tap frameless HUDs, frosted glass decks, and cyber telemetry presets",
                    actionLabel = "Import .rainskin",
                    onAction = { importSkinDialogOpen = true },
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(BuiltInSkinPacks.all, key = { it.id }) { pack ->
                        val isActive = prefs?.activeSkinPackId == pack.id
                        SkinPackGalleryCard(
                            pack = pack,
                            isActive = isActive,
                            onApply = {
                                scope.launch {
                                    container.preferencesRepository.update { cur ->
                                        cur.copy(
                                            activeSkinPackId = pack.id,
                                            themePresetId = pack.themePresetId,
                                            globalSurfaceStyle = pack.containerSurfaceStyle,
                                        )
                                    }
                                    container.widgetConfigRepository.applyThemeToAllWidgets(
                                        tokens = pack.themeTokens,
                                        surfaceStyle = pack.containerSurfaceStyle,
                                    )
                                    container.widgetSyncCoordinator.requestRefresh("skin_pack_applied", debounceMs = 0L)
                                    Toast.makeText(context, "Applied ${pack.name}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onExport = {
                                val exported = BackupSerializerV2.exportSkinPack(pack)
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("${pack.id}.rainskin.json", exported))
                                Toast.makeText(context, "Copied ${pack.name} .rainskin.json", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }
            }
        }

        // Placed Widgets Section
        item(span = { GridItemSpan(columns) }) {
            RainSectionHeader(
                title = "Placed Widgets",
                subtitle = "Click any widget to launch the interactive Visual Grid Canvas Editor",
            )
        }

        if (decodedConfigs.isEmpty()) {
            item(span = { GridItemSpan(columns) }) {
                RainEmptyState(
                    iconRes = RainDroidIcons.Widgets,
                    title = "No widgets placed yet",
                    message = "Pin a RainDroid HUD Deck, Modular Grid, Smart Folder, or Command Pill to your home screen, or open a starter preview canvas.",
                    primaryActionLabel = "Add Widget to Home Screen",
                    onPrimaryAction = { showPinSheet = true },
                )
            }
        } else {
            items(decodedConfigs, key = { it.appWidgetId }) { config ->
                PlacedWidgetCard(
                    config = config,
                    onConfigure = {
                        context.startActivity(WidgetCanvasActivity.createIntent(context, config.appWidgetId))
                    },
                    onRename = { renameTarget = config },
                    onExportSkin = {
                        val pack = SkinPack(
                            id = "exported_${config.displayName.lowercase().replace(" ", "_")}",
                            name = config.displayName,
                            tagline = "Exported from RainDroid Studio",
                            themePresetId = config.themeTokens.presetId,
                            containerSurfaceStyle = config.containerSurfaceStyle,
                            themeTokens = config.themeTokens,
                            defaultCardOverride = com.raindroid.app.core.design.CardStyleOverride(),
                            sampleCanvasSpec = config.canvasSpec,
                        )
                        val json = BackupSerializerV2.exportSkinPack(pack)
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("rainskin", json))
                        Toast.makeText(context, "Copied ${config.displayName} .rainskin.json", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = {
                        scope.launch {
                            container.widgetConfigRepository.deleteConfig(config.appWidgetId)
                            container.widgetSyncCoordinator.requestRefresh("widget_deleted")
                        }
                    },
                )
            }
        }
    }

    if (showPinSheet) {
        PinWidgetDialog(
            onDismiss = { showPinSheet = false },
            onPinArchetype = { archetype ->
                val resultMsg = requestPinRainDroidWidget(context, archetype)
                pinFeedback = resultMsg
                showPinSheet = false
            },
            onOpenPreviewCanvas = { archetype ->
                scope.launch {
                    val previewId = -(archetype.ordinal + 100)
                    val pack = BuiltInSkinPacks.byId(prefs?.activeSkinPackId.orEmpty()) ?: BuiltInSkinPacks.obsidianHud
                    container.widgetConfigRepository.getOrCreateConfig(previewId, archetype, pack)
                    showPinSheet = false
                    context.startActivity(WidgetCanvasActivity.createIntent(context, previewId))
                }
            },
        )
    }

    renameTarget?.let { target ->
        var draftName by remember(target.appWidgetId) { mutableStateOf(target.displayName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(text = "Rename Widget") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text(text = "Widget name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = draftName.trim()
                        if (cleaned.isNotEmpty()) {
                            scope.launch {
                                container.widgetConfigRepository.saveConfig(target.copy(displayName = cleaned))
                                container.widgetSyncCoordinator.requestImmediateWidgetRefresh(target.appWidgetId, "widget_renamed")
                            }
                        }
                        renameTarget = null
                    },
                ) {
                    Text(text = "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (importSkinDialogOpen) {
        var rawSkinJson by remember { mutableStateOf("") }
        var errorText by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { importSkinDialogOpen = false },
            title = { Text(text = "Import .rainskin.json") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a RainDroid skin package JSON to save it into your Skin Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = rawSkinJson,
                        onValueChange = {
                            rawSkinJson = it
                            errorText = null
                        },
                        minLines = 4,
                        maxLines = 8,
                        placeholder = { Text(text = "{\"format\":\"rainskin\", ...}") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    errorText?.let { err ->
                        Text(text = err, style = MaterialTheme.typography.bodySmall, color = Color(0xFFEF4444))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = BackupSerializerV2.importSkinPack(rawSkinJson)
                        parsed.onSuccess { pkg ->
                            scope.launch {
                                container.widgetConfigRepository.saveCustomPreset(
                                    name = pkg.name,
                                    tokens = pkg.themeTokens,
                                    surfaceStyle = pkg.containerSurfaceStyle,
                                    defaultCardOverride = pkg.defaultCardOverride,
                                    canvasSpec = pkg.canvasSpec,
                                )
                                Toast.makeText(context, "Imported skin: ${pkg.name}", Toast.LENGTH_SHORT).show()
                                importSkinDialogOpen = false
                            }
                        }.onFailure { err ->
                            errorText = err.message ?: "Invalid skin JSON"
                        }
                    },
                ) {
                    Text(text = "Import Skin")
                }
            },
            dismissButton = {
                TextButton(onClick = { importSkinDialogOpen = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }
}

@Composable
private fun SkinPackGalleryCard(
    pack: SkinPack,
    isActive: Boolean,
    onApply: () -> Unit,
    onExport: () -> Unit,
) {
    val accent = Color(ColorMath.parseHex(pack.themeTokens.accentHex))
    val bg = Color(ColorMath.parseHex(pack.themeTokens.backgroundHex))
    val ink = Color(ColorMath.parseHex(pack.themeTokens.onSurfaceHex))

    RainCard(
        modifier = Modifier.width(236.dp),
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        accentGlow = isActive,
        contentPadding = 14.dp,
    ) {
        // Mini visual swatch bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (pack.containerSurfaceStyle == SurfaceStyle.FRAMELESS) "FRAMELESS HUD" else pack.containerSurfaceStyle.name.replace("_", " "),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accent),
                ) {
                    Text(
                        text = pack.themeTokens.meterStyle.name.substringBefore("_"),
                        style = MaterialTheme.typography.labelMedium,
                        color = ink,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = pack.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = pack.tagline,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(onClick = onApply) {
                Text(text = if (isActive) "Active" else "Apply Pack")
            }
            IconButton(onClick = onExport) {
                Icon(
                    painter = painterResource(RainDroidIcons.Export),
                    contentDescription = "Export .rainskin.json",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PlacedWidgetCard(
    config: DecodedWidgetConfig,
    onConfigure: () -> Unit,
    onRename: () -> Unit,
    onExportSkin: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val surfaceLabel = when (config.containerSurfaceStyle) {
        SurfaceStyle.FRAMELESS -> "Frameless HUD"
        SurfaceStyle.FROSTED_GLASS -> "Frosted Glass"
        SurfaceStyle.SOLID_CARD -> "Solid Card"
        SurfaceStyle.GRADIENT -> "Gradient"
        SurfaceStyle.IMAGE_BACKDROP -> "Image Backdrop"
    }
    val archetypeLabel = config.archetype.defaultDisplayName
    val accent = Color(ColorMath.parseHex(config.themeTokens.accentHex))

    RainCard(
        modifier = Modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        onClick = onConfigure,
        onSecondaryClick = { menuExpanded = true },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.16f),
            ) {
                Icon(
                    painter = painterResource(RainDroidIcons.Widgets),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Zero raw appWidgetId leaks — always displays human-readable widget name
                Text(
                    text = config.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$archetypeLabel · $surfaceLabel · ${config.canvasSpec.tiles.size} tiles",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        painter = painterResource(RainDroidIcons.Edit),
                        contentDescription = "Widget actions",
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(text = "Open Canvas Editor") },
                        onClick = {
                            menuExpanded = false
                            onConfigure()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = "Rename Widget") },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = "Export .rainskin.json") },
                        onClick = {
                            menuExpanded = false
                            onExportSkin()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = "Remove Configuration") },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PinWidgetDialog(
    onDismiss: () -> Unit,
    onPinArchetype: (WidgetArchetype) -> Unit,
    onOpenPreviewCanvas: (WidgetArchetype) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Add Widget to Home Screen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose a RainDroid widget archetype to pin via your launcher or design directly in the Visual Canvas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WidgetArchetype.entries.forEach { archetype ->
                    RainCard(
                        surfaceStyle = SurfaceStyle.SOLID_CARD,
                        cornerRadius = 14.dp,
                        contentPadding = 12.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = archetype.defaultDisplayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = when (archetype) {
                                        WidgetArchetype.FULL_DECK -> "Multi-tile Rainmeter HUD (Clock, Weather, Telemetry, Media)"
                                        WidgetArchetype.MODULAR_GRID -> "Compact modular tile canvas"
                                        WidgetArchetype.SMART_FOLDER_TILE -> "Compact tile launching translucent Smart Folder overlay"
                                        WidgetArchetype.COMMAND_PILL -> "1-tap floating Spotlight launcher"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Button(onClick = { onPinArchetype(archetype) }) {
                                    Text(text = "Pin")
                                }
                                TextButton(onClick = { onOpenPreviewCanvas(archetype) }) {
                                    Text(text = "Design")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Close")
            }
        },
    )
}

fun requestPinRainDroidWidget(context: Context, archetype: WidgetArchetype): String {
    val manager = AppWidgetManager.getInstance(context)
    val receiverClass = when (archetype) {
        WidgetArchetype.FULL_DECK -> FullDeckReceiver::class.java
        WidgetArchetype.MODULAR_GRID -> ModularGridReceiver::class.java
        WidgetArchetype.SMART_FOLDER_TILE -> SmartFolderTileReceiver::class.java
        WidgetArchetype.COMMAND_PILL -> CommandPillReceiver::class.java
    }
    return if (manager.isRequestPinAppWidgetSupported) {
        val provider = ComponentName(context, receiverClass)
        val ok = manager.requestPinAppWidget(provider, null, null)
        if (ok) {
            "Requested home screen pin for ${archetype.defaultDisplayName}."
        } else {
            "Your launcher declined automatic pinning. Long-press your home screen and add ${archetype.defaultDisplayName} from Widgets."
        }
    } else {
        "This launcher does not support 1-tap widget pinning. Long-press your home screen -> Widgets -> RainDroid."
    }
}
