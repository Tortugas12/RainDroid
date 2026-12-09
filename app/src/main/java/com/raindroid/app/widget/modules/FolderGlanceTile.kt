package com.raindroid.app.widget.modules

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.FolderPresentationMode
import com.raindroid.app.widget.OpenShortcutActionCallback
import com.raindroid.app.widget.QuickDockCardStyle
import com.raindroid.app.widget.QuickDockTileConfig
import com.raindroid.app.widget.TileMetrics
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.ToggleInlineFolderActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetBitmapMemory
import com.raindroid.app.widget.WidgetDirectIntents

data class GlanceFolderItemDisplay(
    val itemId: String,
    val itemType: DeckItemType,
    val label: String,
    val packageName: String = "",
    val activityName: String = "",
    val shortcutUri: String = "",
    val iconKey: String = "shortcut",
)

data class GlanceFolderDisplay(
    val folderId: String,
    val name: String,
    val iconName: String,
    val tintHex: String,
    val presentationMode: FolderPresentationMode,
    val items: List<GlanceFolderItemDisplay>,
)

@Composable
fun FolderGlanceTile(
    appearance: ResolvedCardAppearance,
    folder: GlanceFolderDisplay?,
    dockConfig: QuickDockTileConfig,
    appWidgetId: Int,
    expandedFolderId: String?,
    appIcons: Map<String, Bitmap>,
    tileId: String = "",
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val widgetWidthDp = LocalSize.current.width.value
    val adaptiveCols = WidgetBitmapMemory.calculateAdaptiveColumnCount(
        widthDp = widgetWidthDp,
        minCellWidthDp = 68f,
        minColumns = 2,
        maxColumns = 5,
    )

    if (folder == null) {
        RainGlanceTileContainer(
            appearance = appearance,
            defaultTitle = "Quick Dock",
            iconRes = RainDroidIcons.Folder,
            modifier = modifier,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(26.dp)
                        .cornerRadius(8.dp)
                        .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.18f))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Folder),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(15.dp),
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = "Create a Smart Folder in Vault",
                    maxLines = 2,
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = (11f * appearance.textScale.multiplier).sp,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
        return
    }

    val launchableItems = folder.items.filter {
        it.itemType == DeckItemType.APP || it.itemType == DeckItemType.SHORTCUT
    }
    val isInlineCompact = folder.presentationMode == FolderPresentationMode.INLINE_EXPANSION &&
        dockConfig.cardStyle == QuickDockCardStyle.COMPACT_BUTTON
    val isExpanded = isInlineCompact && expandedFolderId == folder.folderId
    val folderTint = appearance.accentArgb

    val popupAction = WidgetDirectIntents.openSmartFolder(
        appContext = appContext,
        folderId = folder.folderId,
        appWidgetId = appWidgetId,
        tileId = tileId,
    )
    val triggerAction = if (isInlineCompact) {
        actionRunCallback<ToggleInlineFolderActionCallback>(
            actionParametersOf(WidgetActionKeys.FOLDER_ID to folder.folderId),
        )
    } else {
        popupAction
    }

    if (dockConfig.cardStyle == QuickDockCardStyle.COMPACT_BUTTON || isInlineCompact) {
        RainGlanceTileContainer(
            appearance = appearance,
            defaultTitle = folder.name,
            iconRes = if (isExpanded) RainDroidIcons.FolderOpen else RainDroidIcons.byKey(folder.iconName),
            modifier = modifier,
            onClick = triggerAction,
        ) {
            OpenDockButtonRow(
                appearance = appearance,
                metrics = metrics,
                folderTint = folderTint,
                iconRes = if (isExpanded) RainDroidIcons.FolderOpen else RainDroidIcons.byKey(folder.iconName),
                label = if (isInlineCompact) folder.name else "Open Dock",
                withGlassRim = false,
            )

            if (isExpanded && folder.items.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.height(8.dp))
                val rows = folder.items.take(adaptiveCols * 2).chunked(adaptiveCols)
                rows.forEachIndexed { rowIdx, rowItems ->
                    if (rowIdx > 0) Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        rowItems.forEach { item ->
                            val itemClick = when (item.itemType) {
                                DeckItemType.APP -> WidgetDirectIntents.launchApp(
                                    appContext = appContext,
                                    packageName = item.packageName,
                                    activityName = item.activityName,
                                )
                                DeckItemType.SHORTCUT -> actionRunCallback<OpenShortcutActionCallback>(
                                    actionParametersOf(WidgetActionKeys.SHORTCUT_URI to item.shortcutUri),
                                )
                                DeckItemType.INTERNAL_WIDGET, DeckItemType.EXTERNAL_APPWIDGET_HOOK -> popupAction
                            }
                            val bmp = if (item.itemType == DeckItemType.APP) appIcons[item.packageName] else null
                            Column(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .cornerRadius(10.dp)
                                    .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.08f)))
                                    .clickable(itemClick)
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (bmp != null && !bmp.isRecycled) {
                                    Image(
                                        provider = ImageProvider(bmp),
                                        contentDescription = item.label,
                                        modifier = GlanceModifier.size(22.dp),
                                    )
                                } else {
                                    Image(
                                        provider = ImageProvider(RainDroidIcons.byKey(item.iconKey)),
                                        contentDescription = item.label,
                                        colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                                        modifier = GlanceModifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = GlanceModifier.height(3.dp))
                                Text(
                                    text = item.label,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                                        fontSize = 10.sp,
                                    ),
                                )
                            }
                            Spacer(modifier = GlanceModifier.width(4.dp))
                        }
                    }
                }
            }
        }
        return
    }

    val hasNestedWidgets = folder.items.any {
        it.itemType == DeckItemType.INTERNAL_WIDGET || it.itemType == DeckItemType.EXTERNAL_APPWIDGET_HOOK
    }
    if (launchableItems.isEmpty() && !hasNestedWidgets) {
        RainGlanceTileContainer(
            appearance = appearance,
            defaultTitle = folder.name,
            iconRes = RainDroidIcons.byKey(folder.iconName),
            modifier = modifier,
            onClick = popupAction,
        ) {
            OpenDockButtonRow(
                appearance = appearance,
                metrics = metrics,
                folderTint = folderTint,
                iconRes = RainDroidIcons.byKey(folder.iconName),
                label = "Tap to pick apps",
                withGlassRim = false,
            )
        }
        return
    }

    val showLabels = dockConfig.showAppLabels && metrics.innerHeightDp >= 88f
    val shelfInnerWidthDp = (metrics.innerWidthDp - 16f).coerceAtLeast(80f)
    val maxSlotsCap = dockConfig.maxSlots.coerceIn(2, 12)
    val baseMaxCols = (shelfInnerWidthDp / 58f).toInt().coerceIn(2, 6)
    val prelimRowCount = if (metrics.innerHeightDp >= 136f && launchableItems.size > baseMaxCols) {
        ((metrics.innerHeightDp - 16f) / (if (showLabels) 72f else 58f)).toInt().coerceIn(1, 3)
    } else {
        1
    }
    val prelimCapacity = (baseMaxCols * prelimRowCount).coerceAtMost(maxSlotsCap)
    val prelimNeedsOverflow = launchableItems.size > prelimCapacity || hasNestedWidgets
    val rightPillWidthDp = if (prelimNeedsOverflow) metrics.scaledDp(74f, 62f, 88f) else 0f

    val availableCols = ((shelfInnerWidthDp - rightPillWidthDp) / 56f).toInt().coerceIn(2, 6)
    val singleRowVisibleCount = minOf(availableCols, launchableItems.size.coerceAtLeast(1))
    val tileSizeDp = metrics.fitDockTileSizeDp(
        slotCount = singleRowVisibleCount,
        showLabels = showLabels,
        reserveRightPillDp = rightPillWidthDp,
    )
    val rowUnitHeightDp = tileSizeDp + if (showLabels) 16f else 6f
    val canMultiRow = metrics.innerHeightDp >= rowUnitHeightDp * 2f + 16f && launchableItems.size > availableCols
    val rowCount = if (canMultiRow) {
        ((metrics.innerHeightDp - 16f) / rowUnitHeightDp).toInt().coerceIn(2, 3)
    } else {
        1
    }
    val totalCapacity = (availableCols * rowCount).coerceAtMost(maxSlotsCap)
    val visibleApps = launchableItems.take(totalCapacity)
    val effectiveCols = minOf(availableCols, visibleApps.size.coerceAtLeast(1))
    val rawFinalTileSizeDp = if (effectiveCols != singleRowVisibleCount) {
        metrics.fitDockTileSizeDp(
            slotCount = effectiveCols,
            showLabels = showLabels,
            reserveRightPillDp = rightPillWidthDp,
        )
    } else {
        tileSizeDp
    }
    val shelfVertPadDp = if (metrics.isUltraCompactHeight) 4f else 7f
    val topChromeDp = if (metrics.isUltraCompactHeight) 0f else 7f
    val labelReserveDp = if (showLabels) 16f else 0f
    val maxHeightPerRowDp = ((metrics.innerHeightDp - topChromeDp - (rowCount - 1) * 6f) / rowCount - shelfVertPadDp * 2f - labelReserveDp)
        .coerceAtLeast(30f)
    val finalTileSizeDp = minOf(rawFinalTileSizeDp, maxHeightPerRowDp).coerceAtLeast(30f)
    val appIconSize = (finalTileSizeDp * 0.74f).dp
    val fallbackIconSize = (finalTileSizeDp * 0.52f).dp
    val tileCorner = (finalTileSizeDp * 0.28f).coerceIn(12f, 18f).dp
    val labelSp = metrics.scaledSp(10f, 9f, 11.5f, appearance.textScale.multiplier)
    val nestedWidgetCount = folder.items.count {
        it.itemType == DeckItemType.INTERNAL_WIDGET || it.itemType == DeckItemType.EXTERNAL_APPWIDGET_HOOK
    }
    val extraCount = (launchableItems.size - visibleApps.size).coerceAtLeast(0) + nestedWidgetCount
    val needsOverflow = extraCount > 0 || hasNestedWidgets
    val appRows = visibleApps.chunked(effectiveCols)
    val pillHeightDp = finalTileSizeDp

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = folder.name,
        iconRes = RainDroidIcons.byKey(folder.iconName),
        verticalAlignment = if (appRows.size > 1) Alignment.Top else Alignment.CenterVertically,
        modifier = modifier,
        onClick = popupAction,
    ) {
        if (!metrics.isUltraCompactHeight) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .cornerRadius(1.dp)
                    .background(Color(ColorMath.withAlpha(folderTint, 0.55f))),
            ) {}
            Spacer(modifier = GlanceModifier.height(5.dp))
        }

        appRows.forEachIndexed { rowIdx, rowApps ->
            if (rowIdx > 0) Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(16.dp)
                    .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.07f)))
                    .padding(horizontal = 8.dp, vertical = if (metrics.isUltraCompactHeight) 4.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                rowApps.forEach { item ->
                    val itemClick = when (item.itemType) {
                        DeckItemType.APP -> WidgetDirectIntents.launchApp(
                            appContext = appContext,
                            packageName = item.packageName,
                            activityName = item.activityName,
                        )
                        DeckItemType.SHORTCUT -> actionRunCallback<OpenShortcutActionCallback>(
                            actionParametersOf(WidgetActionKeys.SHORTCUT_URI to item.shortcutUri),
                        )
                        DeckItemType.INTERNAL_WIDGET, DeckItemType.EXTERNAL_APPWIDGET_HOOK -> popupAction
                    }
                    val bmp = if (item.itemType == DeckItemType.APP) appIcons[item.packageName] else null
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .size(finalTileSizeDp.dp)
                                .cornerRadius(tileCorner)
                                .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.12f)))
                                .clickable(itemClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.itemType == DeckItemType.APP && bmp != null && !bmp.isRecycled) {
                                Image(
                                    provider = ImageProvider(bmp),
                                    contentDescription = item.label,
                                    modifier = GlanceModifier.size(appIconSize),
                                )
                            } else {
                                Image(
                                    provider = ImageProvider(RainDroidIcons.byKey(item.iconKey)),
                                    contentDescription = item.label,
                                    colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                                    modifier = GlanceModifier.size(fallbackIconSize),
                                )
                            }
                        }
                        if (showLabels) {
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(
                                text = item.label,
                                maxLines = 1,
                                style = TextStyle(
                                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                    fontSize = labelSp.sp,
                                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                        }
                    }
                }

                if (needsOverflow && rowIdx == appRows.lastIndex) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Column(
                        modifier = GlanceModifier
                            .width(rightPillWidthDp.coerceAtLeast(62f).dp)
                            .height(pillHeightDp.dp)
                            .cornerRadius(14.dp)
                            .background(Color(ColorMath.withAlpha(folderTint, 0.22f)))
                            .clickable(popupAction)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            provider = ImageProvider(RainDroidIcons.byKey(folder.iconName)),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                            modifier = GlanceModifier.size(metrics.scaledDp(13f, 11f, 17f).dp),
                        )
                        Text(
                            text = "+${extraCount.coerceAtLeast(1)}",
                            maxLines = 1,
                            style = TextStyle(
                                color = folderTint.toGlanceColorProvider(),
                                fontSize = metrics.scaledSp(11.5f, 10f, 14f).sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                        if (!metrics.isUltraCompactHeight && pillHeightDp >= 46f) {
                            Text(
                                text = "Dock",
                                maxLines = 1,
                                style = TextStyle(
                                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                                    fontSize = 8.5.sp,
                                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenDockButtonRow(
    appearance: ResolvedCardAppearance,
    metrics: TileMetrics,
    folderTint: Int,
    iconRes: Int,
    label: String,
    withGlassRim: Boolean,
    pillHeight: Dp = 34.dp,
    onClickModifier: GlanceModifier = GlanceModifier,
) {
    val badgeSize = if (withGlassRim) metrics.scaledDp(22f, 18f, 28f).dp else metrics.scaledDp(30f, 24f, 40f).dp
    val badgeIconSize = if (withGlassRim) metrics.scaledDp(13f, 11f, 17f).dp else metrics.scaledDp(17f, 14f, 23f).dp
    val labelSp = if (withGlassRim) {
        metrics.scaledSp(12f, 10.5f, 15f, appearance.textScale.multiplier)
    } else {
        metrics.scaledSp(13f, 11f, 16.5f, appearance.textScale.multiplier)
    }

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (appearance.showIcons) {
                Box(
                    modifier = GlanceModifier
                        .size(badgeSize)
                        .cornerRadius(if (withGlassRim) 7.dp else 9.dp)
                        .background(Color(ColorMath.withAlpha(folderTint, 0.18f))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(iconRes),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(badgeIconSize),
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Text(
                text = label,
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                    fontSize = labelSp.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Image(
                provider = ImageProvider(RainDroidIcons.ChevronRight),
                contentDescription = label,
                colorFilter = ColorFilter.tint(appearance.mutedTextArgb.toGlanceColorProvider()),
                modifier = GlanceModifier.size(15.dp),
            )
        }
    }

    if (withGlassRim) {
        Box(
            modifier = onClickModifier
                .fillMaxWidth()
                .height(pillHeight)
                .cornerRadius(12.dp)
                .background(Color(ColorMath.withAlpha(appearance.borderArgb, 0.38f)))
                .padding(1.dp),
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(11.dp)
                    .background(Color(ColorMath.withAlpha(appearance.backgroundArgb, 0.90f)))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                rowContent()
            }
        }
    } else {
        rowContent()
    }
}
