package com.raindroid.app.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.SkinPack
import com.raindroid.app.core.design.WidgetDesignTemplate
import com.raindroid.app.data.repo.InstalledAppInfo
import com.raindroid.app.widget.CommandDockTileConfig
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.PinnedDockApp
import com.raindroid.app.widget.TileConfigCodec
import com.raindroid.app.widget.WidgetModuleType
import kotlin.math.roundToInt

/**
 * 1-screen Bento Quick Setup panel inside [WidgetCanvasActivity] so configuring a widget
 * takes seconds: preset strip, 4-app quick-launch dock picker, and skin/opacity controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BentoQuickSetupSheet(
    config: DecodedWidgetConfig,
    installedApps: List<InstalledAppInfo>,
    appsLoading: Boolean,
    onApplyTemplate: (WidgetDesignTemplate) -> Unit,
    onUpdateConfig: (DecodedWidgetConfig) -> Unit,
    onApplySkinPack: (SkinPack) -> Unit,
    onSwitchToLayoutEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dockTile = config.canvasSpec.tiles.firstOrNull { it.moduleType == WidgetModuleType.COMMAND_PILL }
    val dockConfig = remember(dockTile?.customConfigJson) {
        TileConfigCodec.decodeCommandDock(dockTile?.customConfigJson)
    }

    fun updateDockConfig(next: CommandDockTileConfig) {
        val encoded = TileConfigCodec.encodeCommandDock(next)
        val currentSpec = config.canvasSpec
        val nextSpec = if (dockTile != null) {
            GridLayoutReducer.updateTileCustomConfig(currentSpec, dockTile.id, encoded, dockTile.folderId, false)
        } else {
            val added = GridTileSpec(
                id = "command_dock_${currentSpec.tiles.size + 1}",
                moduleType = WidgetModuleType.COMMAND_PILL,
                col = 0,
                row = currentSpec.minRows,
                colSpan = currentSpec.columnsPhone.coerceAtLeast(4),
                rowSpan = 1,
                customConfigJson = encoded,
            )
            currentSpec.copy(
                minRows = (currentSpec.minRows + 1).coerceAtMost(GridLayoutReducer.MAX_ROWS),
                tiles = currentSpec.tiles + added,
            )
        }
        onUpdateConfig(config.copy(canvasSpec = nextSpec))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Section 1 — Preset Strip
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "1. Widget Preset", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BuiltInWidgetTemplates.all.forEach { tpl ->
                    val isActive = config.displayName == tpl.name ||
                        (config.archetype == tpl.archetype && config.canvasSpec.tiles.size == tpl.canvasSpec.tiles.size)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (isActive) 2.dp else 1.dp,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .width(168.dp)
                            .clickable { onApplyTemplate(tpl) },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = tpl.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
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
                        }
                    }
                }
            }
        }

        // Section 2 — 4 Quick-Launch Dock Apps (Inline Picker)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "2. Quick-Launch Dock Apps (${dockConfig.dockApps.size}/4)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                DockAppPickerSection(
                    dockConfig = dockConfig,
                    installedApps = installedApps,
                    appsLoading = appsLoading,
                    onDockConfigChange = ::updateDockConfig,
                )
            }
        }

        // Section 3 — Look & Feel
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "3. Look & Feel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BuiltInSkinPacks.all.forEach { pack ->
                        FilterChip(
                            selected = config.themeTokens.accentHex.equals(pack.themeTokens.accentHex, ignoreCase = true) &&
                                config.containerSurfaceStyle == pack.containerSurfaceStyle,
                            onClick = { onApplySkinPack(pack) },
                            label = { Text(text = pack.name) },
                        )
                    }
                }
                val alpha = config.themeTokens.surfaceAlpha.coerceIn(0.35f, 0.95f)
                Text(
                    text = "Glass Opacity (${(alpha * 100f).roundToInt()}%)",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = alpha,
                    onValueChange = { nextAlpha ->
                        onUpdateConfig(
                            config.copy(themeTokens = config.themeTokens.copy(surfaceAlpha = nextAlpha.coerceIn(0.35f, 0.95f))),
                        )
                    },
                    valueRange = 0.35f..0.95f,
                )
                Button(
                    onClick = onSwitchToLayoutEditor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Customize Layout (Drag & Resize)")
                }
            }
        }
    }
}

/**
 * Shared inline 4-app quick-launch dock picker used by both [BentoQuickSetupSheet]
 * and [TileStyleInspectorPanel] (`WidgetModuleType.COMMAND_PILL`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DockAppPickerSection(
    dockConfig: CommandDockTileConfig,
    installedApps: List<InstalledAppInfo>,
    appsLoading: Boolean = false,
    onDockConfigChange: (CommandDockTileConfig) -> Unit,
) {
    var pickerOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "Show Search / Command Pill", style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked = dockConfig.showSearchPill,
            onCheckedChange = { checked -> onDockConfigChange(dockConfig.copy(showSearchPill = checked)) },
        )
    }

    if (dockConfig.dockApps.isEmpty()) {
        Text(
            text = "Pick up to 4 apps for your bottom dock bar",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            dockConfig.dockApps.forEachIndexed { idx, app ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (idx > 0) {
                            Text(
                                text = "←",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clickable {
                                    val mutable = dockConfig.dockApps.toMutableList()
                                    val swapped = mutable[idx - 1]
                                    mutable[idx - 1] = app
                                    mutable[idx] = swapped
                                    onDockConfigChange(dockConfig.copy(dockApps = mutable))
                                },
                            )
                        }
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (idx < dockConfig.dockApps.lastIndex) {
                            Text(
                                text = "→",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clickable {
                                    val mutable = dockConfig.dockApps.toMutableList()
                                    val swapped = mutable[idx + 1]
                                    mutable[idx + 1] = app
                                    mutable[idx] = swapped
                                    onDockConfigChange(dockConfig.copy(dockApps = mutable))
                                },
                            )
                        }
                        Text(
                            text = "×",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                onDockConfigChange(
                                    dockConfig.copy(dockApps = dockConfig.dockApps.filterIndexed { i, _ -> i != idx }),
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    OutlinedButton(
        onClick = { pickerOpen = true },
        enabled = dockConfig.dockApps.size < 4,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (dockConfig.dockApps.size >= 4) {
                "Dock Full (4/4 Apps)"
            } else {
                "+ Add App (${dockConfig.dockApps.size}/4)"
            },
        )
    }

    if (pickerOpen) {
        val selectedPkgs = remember(dockConfig.dockApps) { dockConfig.dockApps.map { it.packageName }.toSet() }
        val filtered = remember(installedApps, searchQuery, selectedPkgs) {
            val q = searchQuery.trim()
            installedApps.filter { app ->
                app.packageName !in selectedPkgs &&
                    (q.isEmpty() || app.label.contains(q, ignoreCase = true) || app.packageName.contains(q, ignoreCase = true))
            }
        }
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text(text = "Add Quick-Launch App") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text(text = "Search apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (appsLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else if (filtered.isEmpty()) {
                        Text(
                            text = "No matching apps found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                            items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val nextApps = (dockConfig.dockApps + PinnedDockApp(
                                                packageName = app.packageName,
                                                activityName = app.activityName,
                                                label = app.label,
                                            )).take(4)
                                            onDockConfigChange(dockConfig.copy(dockApps = nextApps))
                                            pickerOpen = false
                                            searchQuery = ""
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickerOpen = false }) {
                    Text(text = "Close")
                }
            },
        )
    }
}
