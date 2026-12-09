package com.raindroid.app.ui.canvas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.FontFamilyChoice
import com.raindroid.app.core.design.HorizontalAlignChoice
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.TextScaleChoice
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.repo.InstalledAppInfo
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.MediaTileConfig
import com.raindroid.app.widget.PinnedDockApp
import com.raindroid.app.widget.QuickDockCardStyle
import com.raindroid.app.widget.TileConfigCodec
import com.raindroid.app.widget.WeatherTileConfig
import com.raindroid.app.widget.WidgetModuleType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioCardTab(
    config: DecodedWidgetConfig,
    tile: GridTileSpec?,
    isDesktopGrid: Boolean,
    folders: List<SmartFolderEntity>,
    allFolderItems: List<DeckFolderItemEntity>,
    installedApps: List<InstalledAppInfo>,
    appsLoading: Boolean,
    onUpdateConfig: (DecodedWidgetConfig) -> Unit,
    onSelectTile: (String?) -> Unit,
    onOpenAddCard: () -> Unit,
    onCreateFolder: (name: String, tileId: String) -> Unit,
    onAddAppToFolder: (folderId: String, app: InstalledAppInfo) -> Unit,
    onReorderFolderItem: (folderId: String, fromIndex: Int, toIndex: Int) -> Unit,
    onRemoveFolderItem: (itemId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tile == null) {
        Column(modifier = modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Tap any card on the preview above to configure it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onOpenAddCard) { Text("+ Add Card") }
        }
        return
    }
    val updateData: (String?, String?, Boolean) -> Unit = { customJson, folderId, updateFolder ->
        onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.updateTileCustomConfig(config.canvasSpec, tile.id, customJson, folderId, updateFolder)))
    }
    val ov = tile.styleOverride ?: CardStyleOverride()
    val updateOverride: (CardStyleOverride) -> Unit = { next ->
        onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.updateTileStyle(config.canvasSpec, tile.id, next)))
    }
    var customLookExpanded by remember(tile.id) { mutableStateOf(ov.hasVisualOverrides()) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = tile.moduleType.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                Text(text = "${tile.colSpan}×${tile.rowSpan}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = {
                val (nextSpec, newId) = GridLayoutReducer.duplicateTile(config.canvasSpec, tile.id, isDesktop = isDesktopGrid)
                onUpdateConfig(config.copy(canvasSpec = nextSpec)); onSelectTile(newId)
            }) { Icon(painter = painterResource(RainDroidIcons.Copy), contentDescription = "Duplicate Card", modifier = Modifier.size(18.dp)) }
            IconButton(onClick = {
                onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.removeTile(config.canvasSpec, tile.id))); onSelectTile(null)
            }) { Icon(painter = painterResource(RainDroidIcons.Delete), contentDescription = "Delete Card", modifier = Modifier.size(18.dp)) }
        }

        StudioCardResizeControls(
            tile = tile, maxColumns = GridLayoutReducer.effectiveColumns(config.canvasSpec, isDesktopGrid),
            onResize = { nextCols, nextRows ->
                onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.resizeTile(spec = config.canvasSpec, tileId = tile.id, newColSpan = nextCols, newRowSpan = nextRows, newCol = tile.col, newRow = tile.row, isDesktop = isDesktopGrid)))
            },
        )

        CardContentSection(tile, folders, allFolderItems, installedApps, appsLoading, updateData, { onCreateFolder(it, tile.id) }, onAddAppToFolder, onReorderFolderItem, onRemoveFolderItem)

        HorizontalDivider()
        Text(text = "Card Layout", style = MaterialTheme.typography.labelLarge)
        Text(text = "Text Size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = ov.textScale == null,
                onClick = { updateOverride(ov.copy(textScale = null)) },
                label = { Text("Theme") },
            )
            TextScaleChoice.entries.forEach { s ->
                FilterChip(
                    selected = ov.textScale == s,
                    onClick = { updateOverride(ov.copy(textScale = s)) },
                    label = { Text(s.displayName) },
                )
            }
        }
        Text(text = "Text Alignment", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HorizontalAlignChoice.entries.forEach { a ->
                FilterChip(
                    selected = ov.horizontalAlignment == a,
                    onClick = { updateOverride(ov.copy(horizontalAlignment = a)) },
                    label = { Text(a.displayName) },
                )
            }
        }
        if (tile.moduleType == WidgetModuleType.TELEMETRY || tile.moduleType == WidgetModuleType.BATTERY_DETAIL) {
            Text(text = "Meter Style", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = ov.meterStyle == null,
                    onClick = { updateOverride(ov.copy(meterStyle = null)) },
                    label = { Text("Theme") },
                )
                MeterStyle.entries.forEach { m ->
                    FilterChip(
                        selected = ov.meterStyle == m,
                        onClick = { updateOverride(ov.copy(meterStyle = m)) },
                        label = { Text(m.displayName) },
                    )
                }
            }
        }

        HorizontalDivider()
        CardSwitchRow("Custom Look for This Card", customLookExpanded) { enabled ->
            customLookExpanded = enabled
            if (!enabled) onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.updateTileStyle(config.canvasSpec, tile.id, ov.clearedVisualOverrides())))
            else if (!ov.hasVisualOverrides()) updateOverride(ov.copy(surfaceStyle = ov.effectiveSurfaceStyle(config.themeTokens, config.containerSurfaceStyle)))
        }
        if (customLookExpanded) {
            Text(text = "Surface", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SurfaceStyle.glanceSupported.forEach { s ->
                    FilterChip(selected = ov.effectiveSurfaceStyle(config.themeTokens, config.containerSurfaceStyle) == s, onClick = { updateOverride(ov.copy(surfaceStyle = s)) }, label = { Text(s.displayName) })
                }
            }
            val effAlpha = ov.effectiveAlpha(config.themeTokens, config.containerSurfaceStyle)
            Text(text = "Opacity (${(effAlpha * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
            @Suppress("DEPRECATION")
            Slider(value = effAlpha, onValueChange = { updateOverride(ov.copy(backgroundAlpha = it)) }, valueRange = 0f..1f)
            val effRadius = ov.effectiveCornerRadiusDp(config.themeTokens)
            Text(text = "Corner Radius (${effRadius}dp)", style = MaterialTheme.typography.bodySmall)
            @Suppress("DEPRECATION")
            Slider(value = effRadius.toFloat(), onValueChange = { updateOverride(ov.copy(cornerRadiusDp = it.toInt())) }, valueRange = 0f..32f)
            CardSwitchRow("1dp Rim", ov.effectiveBorderWidthDp(config.themeTokens, config.containerSurfaceStyle) > 0f) { on ->
                updateOverride(ov.copy(borderWidthDp = if (on) 1f else 0f))
            }
            Text(text = "Font", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FontFamilyChoice.glanceSupported.forEach { f ->
                    FilterChip(selected = ov.effectiveFontFamily(config.themeTokens) == f, onClick = { updateOverride(ov.copy(fontFamily = f)) }, label = { Text(f.displayName) })
                }
            }
            OutlinedTextField(value = ov.customTitle.orEmpty(), onValueChange = { txt -> updateOverride(ov.copy(customTitle = txt.ifBlank { null })) }, label = { Text("Custom Header Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    customLookExpanded = false
                    onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.updateTileStyle(config.canvasSpec, tile.id, ov.clearedVisualOverrides())))
                }, modifier = Modifier.weight(1f)) { Text("Reset to Widget Theme") }
                OutlinedButton(onClick = { onUpdateConfig(config.copy(canvasSpec = GridLayoutReducer.applyCardVisualStyleToAll(config.canvasSpec, ov))) }, modifier = Modifier.weight(1f)) { Text("Apply Look to All Cards") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardContentSection(
    tile: GridTileSpec, folders: List<SmartFolderEntity>, allFolderItems: List<DeckFolderItemEntity>,
    installedApps: List<InstalledAppInfo>, appsLoading: Boolean, updateData: (String?, String?, Boolean) -> Unit,
    onCreateFolder: (String) -> Unit, onAddAppToFolder: (String, InstalledAppInfo) -> Unit,
    onReorderFolderItem: (String, Int, Int) -> Unit, onRemoveFolderItem: (String) -> Unit,
) {
    when (tile.moduleType) {
        WidgetModuleType.SMART_FOLDER -> {
            var newFolderOpen by remember { mutableStateOf(false) }
            var addAppOpen by remember { mutableStateOf(false) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Smart Folder", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { newFolderOpen = true }) { Text("+ New Folder") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                folders.forEach { f -> FilterChip(selected = tile.folderId == f.folderId, onClick = { updateData(tile.customConfigJson, f.folderId, true) }, label = { Text(f.name) }) }
            }
            val activeFolderId = tile.folderId
            if (!activeFolderId.isNullOrBlank()) {
                val items = remember(allFolderItems, activeFolderId) { allFolderItems.filter { it.folderId == activeFolderId }.sortedBy { it.sortOrder } }
                items.forEachIndexed { idx, item ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = item.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (idx > 0) Text("▲", modifier = Modifier.clickable { onReorderFolderItem(activeFolderId, idx, idx - 1) }.padding(4.dp))
                        if (idx < items.lastIndex) Text("▼", modifier = Modifier.clickable { onReorderFolderItem(activeFolderId, idx, idx + 1) }.padding(4.dp))
                        Text("✕", modifier = Modifier.clickable { onRemoveFolderItem(item.itemId) }.padding(4.dp))
                    }
                }
                OutlinedButton(onClick = { addAppOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Add App") }
                if (addAppOpen) AppSearchPickerDialog("Add App to Folder", installedApps, appsLoading, { addAppOpen = false }) { app -> onAddAppToFolder(activeFolderId, app); addAppOpen = false }
            }
            if (newFolderOpen) {
                var name by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { newFolderOpen = false }, title = { Text("New Smart Folder") },
                    text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Folder Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                    confirmButton = { TextButton(onClick = { if (name.isNotBlank()) { onCreateFolder(name.trim()); newFolderOpen = false } }) { Text("Create") } },
                    dismissButton = { TextButton(onClick = { newFolderOpen = false }) { Text("Cancel") } },
                )
            }
            val dockCfg = TileConfigCodec.decodeQuickDock(tile.customConfigJson)
            Text(text = "Dock Style", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickDockCardStyle.entries.forEach { s -> FilterChip(selected = dockCfg.cardStyle == s, onClick = { updateData(TileConfigCodec.encodeQuickDock(dockCfg.copy(cardStyle = s)), tile.folderId, false) }, label = { Text(s.displayName) }) }
            }
            CardSwitchRow("Show App Labels", dockCfg.showAppLabels) { on -> updateData(TileConfigCodec.encodeQuickDock(dockCfg.copy(showAppLabels = on)), tile.folderId, false) }
            Text(
                text = "Icons auto-arrange to fit card size in folder order. Tap card to open Dock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        WidgetModuleType.COMMAND_PILL -> {
            val dockCfg = TileConfigCodec.decodeCommandDock(tile.customConfigJson)
            var pickerOpen by remember { mutableStateOf(false) }
            CardSwitchRow("Show Search Pill", dockCfg.showSearchPill) { on -> updateData(TileConfigCodec.encodeCommandDock(dockCfg.copy(showSearchPill = on)), null, false) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dockCfg.dockApps.forEachIndexed { idx, app -> FilterChip(selected = true, onClick = { updateData(TileConfigCodec.encodeCommandDock(dockCfg.copy(dockApps = dockCfg.dockApps.filterIndexed { i, _ -> i != idx })), null, false) }, label = { Text("${app.label} ✕") }) }
            }
            OutlinedButton(onClick = { pickerOpen = true }, enabled = dockCfg.dockApps.size < 4, modifier = Modifier.fillMaxWidth()) { Text(if (dockCfg.dockApps.size >= 4) "Dock Full (4/4)" else "+ Add App (${dockCfg.dockApps.size}/4)") }
            if (pickerOpen) {
                val chosen = dockCfg.dockApps.map { it.packageName }.toSet()
                AppSearchPickerDialog("Add Dock App", installedApps.filter { it.packageName !in chosen }, appsLoading, { pickerOpen = false }) { app ->
                    updateData(TileConfigCodec.encodeCommandDock(dockCfg.copy(dockApps = (dockCfg.dockApps + PinnedDockApp(app.packageName, app.activityName, app.label)).take(4))), null, false); pickerOpen = false
                }
            }
        }
        WidgetModuleType.MEDIA -> {
            val cfg = TileConfigCodec.decodeMedia(tile.customConfigJson)
            CardSwitchRow("Full-Bleed Album Art Backdrop", cfg.showBlurredArtworkBackdrop) { on -> updateData(TileConfigCodec.encodeMedia(MediaTileConfig(showBlurredArtworkBackdrop = on)), null, false) }
        }
        WidgetModuleType.WEATHER -> {
            val cfg = TileConfigCodec.decodeWeather(tile.customConfigJson)
            CardSwitchRow("Show 3-Day Forecast", cfg.showForecast) { on -> updateData(TileConfigCodec.encodeWeather(WeatherTileConfig(showForecast = on)), null, false) }
        }
        WidgetModuleType.COUNTDOWN -> {
            val cfg = TileConfigCodec.decodeCountdown(tile.customConfigJson)
            OutlinedTextField(value = cfg.eventTitle, onValueChange = { updateData(TileConfigCodec.encodeCountdown(cfg.copy(eventTitle = it)), null, false) }, label = { Text("Milestone Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = cfg.targetDateIso, onValueChange = { updateData(TileConfigCodec.encodeCountdown(cfg.copy(targetDateIso = it)), null, false) }, label = { Text("Target Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        WidgetModuleType.CUSTOM_BANNER -> {
            val cfg = TileConfigCodec.decodeBanner(tile.customConfigJson)
            OutlinedTextField(value = cfg.headline, onValueChange = { updateData(TileConfigCodec.encodeBanner(cfg.copy(headline = it)), null, false) }, label = { Text("Banner Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = cfg.subtitle, onValueChange = { updateData(TileConfigCodec.encodeBanner(cfg.copy(subtitle = it)), null, false) }, label = { Text("Subtitle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        WidgetModuleType.WEBHOOK -> {
            val cfg = TileConfigCodec.decodeWebhook(tile.customConfigJson)
            OutlinedTextField(value = cfg.label, onValueChange = { updateData(TileConfigCodec.encodeWebhook(cfg.copy(label = it)), null, false) }, label = { Text("Action Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = cfg.url, onValueChange = { updateData(TileConfigCodec.encodeWebhook(cfg.copy(url = it)), null, false) }, label = { Text("Webhook URL (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("POST", "GET").forEach { m -> FilterChip(selected = cfg.httpMethod.equals(m, ignoreCase = true), onClick = { updateData(TileConfigCodec.encodeWebhook(cfg.copy(httpMethod = m)), null, false) }, label = { Text(m) }) }
            }
            OutlinedTextField(value = cfg.pingUrl, onValueChange = { updateData(TileConfigCodec.encodeWebhook(cfg.copy(pingUrl = it)), null, false) }, label = { Text("Health Ping URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        else -> Text("Live data card — resize above or drag any edge handle on the preview.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AppSearchPickerDialog(title: String, apps: List<InstalledAppInfo>, appsLoading: Boolean, onDismiss: () -> Unit, onPick: (InstalledAppInfo) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) { val q = query.trim(); if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) } }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (appsLoading) Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
                else LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                    items(filtered, key = { "${it.packageName}/${it.activityName}" }) { app ->
                        Text(text = app.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().clickable { onPick(app) }.padding(vertical = 10.dp, horizontal = 4.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun CardSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.bodySmall); Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
