package com.raindroid.app.ui.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.DensityChoice
import com.raindroid.app.core.design.FontFamilyChoice
import com.raindroid.app.core.design.HorizontalAlignChoice
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.SkinPack
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.TextScaleChoice
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.widget.CountdownTileConfig
import com.raindroid.app.widget.CustomBannerTileConfig
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.MediaTileConfig
import com.raindroid.app.widget.QuickDockCardStyle
import com.raindroid.app.widget.QuickDockTileConfig
import com.raindroid.app.widget.StackPagerStyle
import com.raindroid.app.widget.TileConfigCodec
import com.raindroid.app.widget.WeatherTileConfig
import com.raindroid.app.widget.WidgetModuleType

enum class InspectorTab(val title: String) {
    SURFACE("Surface"),
    TYPE_METER("Type & Meter"),
    CARD_DATA("Card Data"),
}

/**
 * Compact 3-tab translucent Style & Data Inspector supporting:
 * - Surface style, opacity, corner radius, showHeader (off by default), showIcons
 * - Typography, alignment, meter style, density
 * - Per-card data (Smart Folder, Countdown, Custom Banner, Media backdrop, Webhook/Server config)
 * - Stacked Multi-Page Widget Slots (up to 3 stacked cards per grid slot)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TileStyleInspectorPanel(
    config: DecodedWidgetConfig,
    tile: GridTileSpec,
    folders: List<SmartFolderEntity>,
    onUpdateTileOverride: (String, CardStyleOverride) -> Unit,
    onUpdateTileData: (tileId: String, customJson: String?, folderId: String?, updateFolder: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onUpdateTileStack: (tileId: String, stackedModules: List<WidgetModuleType>) -> Unit = { _, _ -> },
    onUpdateStackPagerStyle: (tileId: String, style: StackPagerStyle) -> Unit = { _, _ -> },
    initialTab: InspectorTab = InspectorTab.SURFACE,
) {
    var tabIdx by remember(tile.id, initialTab) { mutableIntStateOf(initialTab.ordinal) }
    val ov = tile.styleOverride ?: CardStyleOverride()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "${tile.moduleType.label} · ${tile.colSpan}×${tile.rowSpan}",
            style = MaterialTheme.typography.titleMedium,
        )

        @Suppress("DEPRECATION")
        TabRow(selectedTabIndex = tabIdx) {
            InspectorTab.entries.forEachIndexed { idx, tab ->
                Tab(
                    selected = tabIdx == idx,
                    onClick = { tabIdx = idx },
                    text = { Text(text = tab.title) },
                )
            }
        }

        when (InspectorTab.entries[tabIdx]) {
            InspectorTab.SURFACE -> {
                Text(text = "Card Surface", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SurfaceStyle.entries.forEach { surface ->
                        FilterChip(
                            selected = ov.effectiveSurfaceStyle(config.containerSurfaceStyle) == surface,
                            onClick = { onUpdateTileOverride(tile.id, ov.copy(surfaceStyle = surface)) },
                            label = { Text(text = surface.displayName) },
                        )
                    }
                }

                val effAlpha = ov.effectiveAlpha(config.themeTokens, config.containerSurfaceStyle)
                if (ov.effectiveSurfaceStyle(config.containerSurfaceStyle) != SurfaceStyle.FRAMELESS) {
                    Text(text = "Opacity (${(effAlpha * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
                    @Suppress("DEPRECATION")
                    Slider(
                        value = effAlpha,
                        onValueChange = { onUpdateTileOverride(tile.id, ov.copy(backgroundAlpha = it)) },
                        valueRange = 0f..1f,
                    )

                    val effRadius = ov.effectiveCornerRadiusDp(config.themeTokens)
                    Text(text = "Corner Radius (${effRadius}dp)", style = MaterialTheme.typography.bodySmall)
                    @Suppress("DEPRECATION")
                    Slider(
                        value = effRadius.toFloat(),
                        onValueChange = { onUpdateTileOverride(tile.id, ov.copy(cornerRadiusDp = it.toInt())) },
                        valueRange = 0f..32f,
                    )
                }

                InspectorSwitchRow(
                    label = "Show Card Header",
                    checked = ov.showHeader,
                    onCheckedChange = { onUpdateTileOverride(tile.id, ov.copy(showHeader = it)) },
                )
                InspectorSwitchRow(
                    label = "Show Vector Icons",
                    checked = ov.showIcons,
                    onCheckedChange = { onUpdateTileOverride(tile.id, ov.copy(showIcons = it)) },
                )
            }

            InspectorTab.TYPE_METER -> {
                OutlinedTextField(
                    value = ov.customTitle.orEmpty(),
                    onValueChange = { txt -> onUpdateTileOverride(tile.id, ov.copy(customTitle = txt.ifBlank { null })) },
                    label = { Text(text = "Custom Header Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(text = "Typography", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontFamilyChoice.entries.forEach { family ->
                        FilterChip(
                            selected = ov.effectiveFontFamily(config.themeTokens) == family,
                            onClick = { onUpdateTileOverride(tile.id, ov.copy(fontFamily = family)) },
                            label = { Text(text = family.displayName) },
                        )
                    }
                }

                Text(text = "Text Scale & Alignment", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextScaleChoice.entries.forEach { scale ->
                        FilterChip(
                            selected = ov.effectiveTextScale(config.themeTokens) == scale,
                            onClick = { onUpdateTileOverride(tile.id, ov.copy(textScale = scale)) },
                            label = { Text(text = scale.displayName) },
                        )
                    }
                    HorizontalAlignChoice.entries.forEach { align ->
                        FilterChip(
                            selected = ov.horizontalAlignment == align,
                            onClick = { onUpdateTileOverride(tile.id, ov.copy(horizontalAlignment = align)) },
                            label = { Text(text = align.displayName) },
                        )
                    }
                }

                Text(text = "Meter Style & Density", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MeterStyle.entries.forEach { meter ->
                        FilterChip(
                            selected = ov.effectiveMeterStyle(config.themeTokens) == meter,
                            onClick = { onUpdateTileOverride(tile.id, ov.copy(meterStyle = meter)) },
                            label = { Text(text = meter.displayName) },
                        )
                    }
                    DensityChoice.entries.forEach { density ->
                        FilterChip(
                            selected = ov.density == density,
                            onClick = { onUpdateTileOverride(tile.id, ov.copy(density = density)) },
                            label = { Text(text = density.displayName) },
                        )
                    }
                }
            }

            InspectorTab.CARD_DATA -> {
                when (tile.moduleType) {
                    WidgetModuleType.SMART_FOLDER -> {
                        Text(text = "Linked Smart Folder", style = MaterialTheme.typography.labelLarge)
                        if (folders.isEmpty()) {
                            Text(
                                text = "Create a Smart Folder in Folders & Vault to bind items here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                folders.forEach { folder ->
                                    FilterChip(
                                        selected = tile.folderId == folder.folderId,
                                        onClick = {
                                            onUpdateTileData(tile.id, tile.customConfigJson, folder.folderId, true)
                                        },
                                        label = { Text(text = folder.name) },
                                    )
                                }
                            }
                        }

                        val dockCfg = TileConfigCodec.decodeQuickDock(tile.customConfigJson)
                        Text(text = "Card Layout", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickDockCardStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = dockCfg.cardStyle == style,
                                    onClick = {
                                        onUpdateTileData(
                                            tile.id,
                                            TileConfigCodec.encodeQuickDock(dockCfg.copy(cardStyle = style)),
                                            tile.folderId,
                                            false,
                                        )
                                    },
                                    label = { Text(text = style.displayName) },
                                )
                            }
                        }

                        if (dockCfg.cardStyle == QuickDockCardStyle.LAUNCHER_STRIP) {
                            Text(text = "Max Direct Apps", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(2, 3, 4, 5).forEach { count ->
                                    FilterChip(
                                        selected = dockCfg.maxSlots == count,
                                        onClick = {
                                            onUpdateTileData(
                                                tile.id,
                                                TileConfigCodec.encodeQuickDock(QuickDockTileConfig(dockCfg.cardStyle, count)),
                                                tile.folderId,
                                                false,
                                            )
                                        },
                                        label = { Text(text = "$count") },
                                    )
                                }
                            }
                        }
                    }

                    WidgetModuleType.WEATHER -> {
                        val cfg = TileConfigCodec.decodeWeather(tile.customConfigJson)
                        InspectorSwitchRow(
                            label = "Show 3-Day Forecast",
                            checked = cfg.showForecast,
                            onCheckedChange = { enabled ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeWeather(WeatherTileConfig(showForecast = enabled)),
                                    null,
                                    false,
                                )
                            },
                        )
                    }

                    WidgetModuleType.COUNTDOWN -> {
                        val cfg = TileConfigCodec.decodeCountdown(tile.customConfigJson)
                        OutlinedTextField(
                            value = cfg.eventTitle,
                            onValueChange = { nextTitle ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeCountdown(cfg.copy(eventTitle = nextTitle)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Milestone Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = cfg.targetDateIso,
                            onValueChange = { nextDate ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeCountdown(CountdownTileConfig(cfg.eventTitle, nextDate)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Target Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    WidgetModuleType.CUSTOM_BANNER -> {
                        val cfg = TileConfigCodec.decodeBanner(tile.customConfigJson)
                        OutlinedTextField(
                            value = cfg.headline,
                            onValueChange = { next ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeBanner(cfg.copy(headline = next)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Banner Headline") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = cfg.subtitle,
                            onValueChange = { next ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeBanner(CustomBannerTileConfig(cfg.headline, next)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Subtitle") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    WidgetModuleType.MEDIA -> {
                        val cfg = TileConfigCodec.decodeMedia(tile.customConfigJson)
                        InspectorSwitchRow(
                            label = "Soft Album-Art Backdrop (Wide Cards)",
                            checked = cfg.showBlurredArtworkBackdrop,
                            onCheckedChange = { enabled ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeMedia(MediaTileConfig(showBlurredArtworkBackdrop = enabled)),
                                    null,
                                    false,
                                )
                            },
                        )
                        Text(
                            text = "Tap album art on the widget to open the active player, or tap the Source Pill for the floating Media Hub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    WidgetModuleType.WEBHOOK -> {
                        val cfg = TileConfigCodec.decodeWebhook(tile.customConfigJson)
                        OutlinedTextField(
                            value = cfg.label,
                            onValueChange = { next ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeWebhook(cfg.copy(label = next)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Action Label (e.g. Toggle Office Lights)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = cfg.url,
                            onValueChange = { next ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeWebhook(cfg.copy(url = next)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Webhook URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("POST", "GET").forEach { method ->
                                FilterChip(
                                    selected = cfg.httpMethod.equals(method, ignoreCase = true),
                                    onClick = {
                                        onUpdateTileData(
                                            tile.id,
                                            TileConfigCodec.encodeWebhook(cfg.copy(httpMethod = method)),
                                            null,
                                            false,
                                        )
                                    },
                                    label = { Text(text = method) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = cfg.authHeaderName,
                            onValueChange = { next ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeWebhook(cfg.copy(authHeaderName = next)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Optional Auth Header (e.g. Authorization)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        var revealAuthToken by remember(tile.id) { mutableStateOf(false) }
                        if (revealAuthToken || cfg.authHeaderValue.isBlank()) {
                            OutlinedTextField(
                                value = cfg.authHeaderValue,
                                onValueChange = { next ->
                                    onUpdateTileData(
                                        tile.id,
                                        TileConfigCodec.encodeWebhook(cfg.copy(authHeaderValue = next)),
                                        null,
                                        false,
                                    )
                                },
                                label = { Text(text = "Optional Auth Token (stored locally)") },
                                trailingIcon = if (cfg.authHeaderValue.isNotBlank()) {
                                    {
                                        androidx.compose.material3.TextButton(onClick = { revealAuthToken = false }) {
                                            Text(text = "Mask")
                                        }
                                    }
                                } else {
                                    null
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            OutlinedTextField(
                                value = "•".repeat(cfg.authHeaderValue.length.coerceIn(8, 24)),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(text = "Auth Token (masked)") },
                                trailingIcon = {
                                    androidx.compose.material3.TextButton(onClick = { revealAuthToken = true }) {
                                        Text(text = "Edit")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        OutlinedTextField(
                            value = cfg.pingUrl,
                            onValueChange = { next ->
                                onUpdateTileData(
                                    tile.id,
                                    TileConfigCodec.encodeWebhook(cfg.copy(pingUrl = next)),
                                    null,
                                    false,
                                )
                            },
                            label = { Text(text = "Optional Health Ping URL (Unraid/Docker/HA)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    else -> {
                        Text(
                            text = "This card binds directly to live device & RainDroid data. Drag its outer edge handles on the canvas to resize it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Stacked Multi-Page Widget Slot Editor (Phase 3.5 — up to 3 stacked cards per slot)
                val currentStack = tile.effectiveStack()
                Text(
                    text = "Stacked Slot Pages (${currentStack.size}/3)",
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = "Stack up to 3 cards in this slot and tap the prev/next arrows on your home screen to switch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WidgetModuleType.entries.forEach { candidate ->
                        val isPrimary = candidate == tile.moduleType
                        val inStack = candidate in currentStack
                        FilterChip(
                            selected = inStack,
                            onClick = {
                                if (isPrimary) return@FilterChip
                                val next = if (inStack) {
                                    currentStack.filterNot { it == candidate }
                                } else if (currentStack.size < 3) {
                                    currentStack + candidate
                                } else {
                                    currentStack
                                }
                                onUpdateTileStack(tile.id, next)
                            },
                            label = {
                                Text(
                                    text = if (isPrimary) "${candidate.label} (Base)" else candidate.label,
                                )
                            },
                        )
                    }
                }
                if (currentStack.size > 1) {
                    Text(text = "Pager Control Style", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StackPagerStyle.entries.forEach { style ->
                            FilterChip(
                                selected = tile.stackPagerStyle == style,
                                onClick = { onUpdateStackPagerStyle(tile.id, style) },
                                label = { Text(text = style.displayName) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetSkinSettingsPanel(
    config: DecodedWidgetConfig,
    onApplySkinPack: (SkinPack) -> Unit,
    onUpdateContainerSurface: (SurfaceStyle) -> Unit,
    onUpdateContainerAlpha: (Float) -> Unit,
    onUpdateContainerRadius: (Int) -> Unit,
    onToggleSettingsGear: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpenCustomColorStudio: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Widget Skin & Surface", style = MaterialTheme.typography.titleMedium)

        Text(text = "Starter Skin Packs", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BuiltInSkinPacks.all.forEach { pack ->
                FilterChip(
                    selected = config.themeTokens.presetId == pack.themePresetId &&
                        config.containerSurfaceStyle == pack.containerSurfaceStyle,
                    onClick = { onApplySkinPack(pack) },
                    label = { Text(text = pack.name) },
                )
            }
        }

        if (onOpenCustomColorStudio != null) {
            OutlinedButton(
                onClick = onOpenCustomColorStudio,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "Edit Colors (Custom Theme Studio)")
            }
        }

        Text(text = "Container Surface", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SurfaceStyle.entries.forEach { surface ->
                FilterChip(
                    selected = config.containerSurfaceStyle == surface,
                    onClick = { onUpdateContainerSurface(surface) },
                    label = { Text(text = surface.displayName) },
                )
            }
        }

        if (config.containerSurfaceStyle != SurfaceStyle.FRAMELESS) {
            Text(text = "Container Opacity (${(config.themeTokens.surfaceAlpha * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
            @Suppress("DEPRECATION")
            Slider(
                value = config.themeTokens.surfaceAlpha,
                onValueChange = onUpdateContainerAlpha,
                valueRange = 0f..1f,
            )

            Text(text = "Corner Radius (${config.themeTokens.cornerRadiusDp}dp)", style = MaterialTheme.typography.bodySmall)
            @Suppress("DEPRECATION")
            Slider(
                value = config.themeTokens.cornerRadiusDp.toFloat(),
                onValueChange = { onUpdateContainerRadius(it.toInt()) },
                valueRange = 0f..32f,
            )
        }

        InspectorSwitchRow(
            label = "Show Subtle Corner Gear Icon",
            checked = config.showSettingsGear,
            onCheckedChange = onToggleSettingsGear,
        )
    }
}

@Composable
private fun InspectorSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
