package com.raindroid.app.ui.studio

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.WidgetDesignTemplate
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.core.ui.RainSectionHeader
import com.raindroid.app.core.ui.RainStatusBanner
import com.raindroid.app.core.ui.StatusSeverity
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.canvas.CanvasMiniaturePreview
import com.raindroid.app.ui.canvas.WidgetCanvasActivity
import com.raindroid.app.widget.CommandPillReceiver
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.FullDeckReceiver
import com.raindroid.app.widget.ModularGridReceiver
import com.raindroid.app.widget.SmartFolderTileReceiver
import com.raindroid.app.widget.WidgetArchetype
import kotlinx.coroutines.launch

/**
 * Graphical Visual Widget Browser (rev_01 Phase 4):
 * Displays real CanvasMiniaturePreview thumbnails across three sections:
 * 1. My Custom Widgets (SavedWidgetDesignEntity library)
 * 2. Active on Home Screen (Placed widgets)
 * 3. Pre-Made Templates (6 curated BuiltInWidgetTemplates)
 *
 * Technical .rainskin.json import/export lives cleanly inside Settings -> Backup & System.
 */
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
    val activeConfigs = remember(rawConfigs) {
        rawConfigs
            .filter { it.appWidgetId > 0 }
            .map { container.widgetConfigRepository.decode(it) }
    }
    val rawSavedDesigns by container.widgetConfigRepository.savedDesignsFlow.collectAsState(initial = emptyList())
    val savedDesigns = remember(rawSavedDesigns) {
        rawSavedDesigns.map { container.widgetConfigRepository.decodeSavedDesign(it) }
    }
    val smartDeckProfiles by container.smartDeckEngine.profilesFlow.collectAsState(initial = emptyList())
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(
        initial = com.raindroid.app.data.prefs.AppPreferencesSnapshot(),
    )

    var showNewWidgetDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DecodedWidgetConfig?>(null) }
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.primary,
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
                            text = "Visual HUD library & home-screen studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                    Button(onClick = { showNewWidgetDialog = true }) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Add),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "New Widget")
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

        // Smart Decks — Context-Aware Auto-Switching Profiles Card (Phase 3.2)
        if (smartDeckProfiles.isNotEmpty()) {
            item(span = { GridItemSpan(columns) }) {
                SmartDecksHubCard(
                    profiles = smartDeckProfiles,
                    activeProfileId = prefs.activeSmartDeckProfileId,
                    autoSwitchEnabled = prefs.smartDecksAutoSwitchEnabled,
                    onToggleAutoSwitch = { enabled ->
                        scope.launch {
                            container.preferencesRepository.update { it.copy(smartDecksAutoSwitchEnabled = enabled) }
                            if (enabled) container.smartDeckEngine.evaluateNow("user_toggled_auto")
                        }
                    },
                    onSelectProfile = { profile ->
                        scope.launch {
                            container.smartDeckEngine.activateProfile(profile.profileId, reason = "widgets_hub")
                            Toast.makeText(context, "Activated ${profile.name} deck", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }

        // Section 1: My Custom Widgets (Reusable Library)
        item(span = { GridItemSpan(columns) }) {
            RainSectionHeader(
                title = "My Custom Widgets",
                subtitle = "Reusable designs ready to place on your home screen",
                actionLabel = "Design Blank",
                onAction = {
                    context.startActivity(
                        WidgetCanvasActivity.createIntent(
                            context = context,
                            appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                            startInEditor = true,
                        ),
                    )
                },
            )
        }

        if (savedDesigns.isEmpty()) {
            item(span = { GridItemSpan(columns) }) {
                RainCard(
                    modifier = Modifier.fillMaxWidth(),
                    surfaceStyle = SurfaceStyle.SOLID_CARD,
                    contentPadding = 14.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Build your personal widget library",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Customize any template below or tap Save to Library inside the Canvas Editor to reuse designs anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        FilledTonalButton(
                            onClick = {
                                context.startActivity(
                                    WidgetCanvasActivity.createIntent(
                                        context = context,
                                        appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                                        startInEditor = true,
                                    ),
                                )
                            },
                        ) {
                            Text(text = "Create")
                        }
                    }
                }
            }
        } else {
            items(savedDesigns, key = { "saved_${it.designId}" }) { design ->
                VisualDesignCard(
                    template = design,
                    primaryLabel = "Edit",
                    secondaryLabel = "Pin",
                    onPrimary = {
                        context.startActivity(
                            WidgetCanvasActivity.createIntent(
                                context = context,
                                appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                                templateId = design.designId,
                                startInEditor = true,
                            ),
                        )
                    },
                    onSecondary = {
                        scope.launch {
                            container.preferencesRepository.setPendingPinDesign(design.designId)
                            pinFeedback = requestPinRainDroidWidget(context, design.archetype, design.designId)
                        }
                    },
                    onDelete = {
                        scope.launch {
                            container.widgetConfigRepository.deleteSavedDesign(design.designId)
                            Toast.makeText(context, "Removed ${design.name}", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }

        // Section 2: Active on Home Screen
        item(span = { GridItemSpan(columns) }) {
            RainSectionHeader(
                title = "Active on Home Screen",
                subtitle = "Tap any live widget to edit its layout, cards, or skin",
            )
        }

        if (activeConfigs.isEmpty()) {
            item(span = { GridItemSpan(columns) }) {
                RainEmptyState(
                    iconRes = RainDroidIcons.Widgets,
                    title = "No widgets placed yet",
                    message = "Pin a RainDroid widget from the launcher or tap New Widget below — the Placement Picker will open automatically.",
                    primaryActionLabel = "Pin Widget to Home Screen",
                    onPrimaryAction = { showNewWidgetDialog = true },
                )
            }
        } else {
            items(activeConfigs, key = { "active_${it.appWidgetId}" }) { config ->
                ActiveWidgetVisualCard(
                    config = config,
                    onConfigure = {
                        context.startActivity(WidgetCanvasActivity.createIntent(context, config.appWidgetId))
                    },
                    onRename = { renameTarget = config },
                    onSaveToLibrary = {
                        scope.launch {
                            container.widgetConfigRepository.saveWidgetDesign(config)
                            Toast.makeText(context, "Saved ${config.displayName} to My Custom Widgets", Toast.LENGTH_SHORT).show()
                        }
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

        // Section 3: Pre-Made Templates (6 Curated Designs)
        item(span = { GridItemSpan(columns) }) {
            RainSectionHeader(
                title = "Pre-Made Templates",
                subtitle = "Curated frameless HUDs, media decks, and telemetry layouts",
            )
        }

        items(BuiltInWidgetTemplates.all, key = { "tpl_${it.designId}" }) { template ->
            VisualDesignCard(
                template = template,
                primaryLabel = "Customize",
                secondaryLabel = "Pin",
                onPrimary = {
                    context.startActivity(
                        WidgetCanvasActivity.createIntent(
                            context = context,
                            appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                            templateId = template.designId,
                            startInEditor = true,
                        ),
                    )
                },
                onSecondary = {
                    scope.launch {
                        container.preferencesRepository.setPendingPinDesign(template.designId)
                        pinFeedback = requestPinRainDroidWidget(context, template.archetype, template.designId)
                    }
                },
                onDelete = null,
            )
        }
    }

    if (showNewWidgetDialog) {
        NewWidgetDialog(
            onDismiss = { showNewWidgetDialog = false },
            onDesignCustom = {
                showNewWidgetDialog = false
                context.startActivity(
                    WidgetCanvasActivity.createIntent(
                        context = context,
                        appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                        startInEditor = true,
                    ),
                )
            },
            onPinArchetype = { archetype ->
                pinFeedback = requestPinRainDroidWidget(context, archetype)
                showNewWidgetDialog = false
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
}

@Composable
private fun VisualDesignCard(
    template: WidgetDesignTemplate,
    primaryLabel: String,
    secondaryLabel: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    RainCard(
        modifier = Modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        onClick = onPrimary,
        contentPadding = 12.dp,
    ) {
        CanvasMiniaturePreview(
            canvasSpec = template.canvasSpec,
            themeTokens = template.themeTokens,
            containerSurfaceStyle = template.containerSurfaceStyle,
            height = 122.dp,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = template.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Text(
                    text = template.category,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onPrimary,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = primaryLabel)
            }
            OutlinedButton(
                onClick = onSecondary,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = secondaryLabel)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(RainDroidIcons.Delete),
                        contentDescription = "Delete saved widget",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveWidgetVisualCard(
    config: DecodedWidgetConfig,
    onConfigure: () -> Unit,
    onRename: () -> Unit,
    onSaveToLibrary: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    RainCard(
        modifier = Modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        onClick = onConfigure,
        onSecondaryClick = { menuExpanded = true },
        contentPadding = 12.dp,
    ) {
        CanvasMiniaturePreview(
            canvasSpec = config.canvasSpec,
            themeTokens = config.themeTokens,
            containerSurfaceStyle = config.containerSurfaceStyle,
            height = 122.dp,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = config.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${config.archetype.defaultDisplayName} · ${config.containerSurfaceStyle.displayName} · ${config.canvasSpec.tiles.size} cards",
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
                        text = { Text(text = "Save to My Custom Widgets") },
                        onClick = {
                            menuExpanded = false
                            onSaveToLibrary()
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
private fun NewWidgetDialog(
    onDismiss: () -> Unit,
    onDesignCustom: () -> Unit,
    onPinArchetype: (WidgetArchetype) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "New RainDroid Widget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RainCard(
                    surfaceStyle = SurfaceStyle.SOLID_CARD,
                    cornerRadius = 14.dp,
                    contentPadding = 12.dp,
                    onClick = onDesignCustom,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Design Custom Widget", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Build in the visual canvas and save to your library",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(onClick = onDesignCustom) {
                            Text(text = "Open")
                        }
                    }
                }

                Text(
                    text = "Or Pin Directly to Home Screen",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                WidgetArchetype.entries.forEach { archetype ->
                    RainCard(
                        surfaceStyle = SurfaceStyle.SOLID_CARD,
                        cornerRadius = 14.dp,
                        contentPadding = 10.dp,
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
                                        WidgetArchetype.FULL_DECK -> "Multi-card HUD (Clock, Weather, Telemetry, Media)"
                                        WidgetArchetype.MODULAR_GRID -> "Compact modular tile canvas"
                                        WidgetArchetype.SMART_FOLDER_TILE -> "Compact tile launching translucent Smart Folder"
                                        WidgetArchetype.COMMAND_PILL -> "1-tap floating Spotlight launcher"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = { onPinArchetype(archetype) }) {
                                Text(text = "Pin")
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SmartDecksHubCard(
    profiles: List<com.raindroid.app.data.db.SmartDeckProfileEntity>,
    activeProfileId: String,
    autoSwitchEnabled: Boolean,
    onToggleAutoSwitch: (Boolean) -> Unit,
    onSelectProfile: (com.raindroid.app.data.db.SmartDeckProfileEntity) -> Unit,
) {
    RainCard(
        modifier = Modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        contentPadding = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Smart Decks", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (autoSwitchEnabled) {
                        "Auto-switching by Time, Bluetooth Audio & External Display"
                    } else {
                        "Tap a deck profile to switch themes & widgets instantly"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Auto",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(6.dp))
                androidx.compose.material3.Switch(
                    checked = autoSwitchEnabled,
                    onCheckedChange = onToggleAutoSwitch,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            profiles.forEach { profile ->
                androidx.compose.material3.FilterChip(
                    selected = profile.profileId == activeProfileId,
                    onClick = { onSelectProfile(profile) },
                    label = { Text(text = profile.name) },
                )
            }
        }
    }
}

fun requestPinRainDroidWidget(
    context: Context,
    archetype: WidgetArchetype,
    designId: String? = null,
): String {
    val manager = AppWidgetManager.getInstance(context)
    val receiverClass = when (archetype) {
        WidgetArchetype.FULL_DECK -> FullDeckReceiver::class.java
        WidgetArchetype.MODULAR_GRID -> ModularGridReceiver::class.java
        WidgetArchetype.SMART_FOLDER_TILE -> SmartFolderTileReceiver::class.java
        WidgetArchetype.COMMAND_PILL -> CommandPillReceiver::class.java
    }
    return if (manager.isRequestPinAppWidgetSupported) {
        val provider = ComponentName(context, receiverClass)
        val callbackIntent = android.content.Intent(context, com.raindroid.app.widget.PinWidgetConfirmedReceiver::class.java).apply {
            if (!designId.isNullOrBlank()) {
                putExtra(com.raindroid.app.widget.PinWidgetConfirmedReceiver.EXTRA_DESIGN_ID, designId)
            }
            putExtra(com.raindroid.app.widget.PinWidgetConfirmedReceiver.EXTRA_ARCHETYPE, archetype.name)
        }
        val requestCode = (designId?.hashCode() ?: archetype.ordinal) and 0x7FFFFFFF
        val callbackPendingIntent = android.app.PendingIntent.getBroadcast(
            context,
            requestCode,
            callbackIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE,
        )
        val ok = manager.requestPinAppWidget(provider, null, callbackPendingIntent)
        if (ok) {
            "Requested home screen pin for ${archetype.defaultDisplayName}."
        } else {
            "Your launcher declined automatic pinning. Long-press your home screen and add ${archetype.defaultDisplayName} from Widgets."
        }
    } else {
        "This launcher does not support 1-tap widget pinning. Long-press your home screen -> Widgets -> RainDroid."
    }
}
