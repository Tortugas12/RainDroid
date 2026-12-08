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

private sealed interface DockGridSlot {
    data class AppSlot(val item: GlanceFolderItemDisplay) : DockGridSlot
    data class OverflowSlot(val count: Int) : DockGridSlot
}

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
    val folderTint = ColorMath.parseHex(folder.tintHex, appearance.accentArgb)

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
                folderTint = folderTint,
                iconRes = RainDroidIcons.byKey(folder.iconName),
                label = "Tap to pick apps",
                withGlassRim = false,
            )
        }
        return
    }

    val showLabels = dockConfig.showAppLabels && metrics.innerHeightDp >= 92f
    val tileSizeDp = when {
        metrics.innerHeightDp < 70f -> 36f
        showLabels -> 40f
        else -> 44f
    }
    val appIconSize = (tileSizeDp * 0.64f).dp
    val fallbackIconSize = (tileSizeDp * 0.50f).dp
    val cols = (metrics.innerWidthDp / (tileSizeDp + 10f)).toInt().coerceIn(2, 6)
    val rowHeightNeed = tileSizeDp + if (showLabels) 16f else 6f
    val rows = (metrics.innerHeightDp / rowHeightNeed).toInt().coerceIn(1, 3)
    val totalCapacity = (cols * rows).coerceAtMost(dockConfig.maxSlots.coerceIn(2, 12))
    val needsOverflow = launchableItems.size > totalCapacity || hasNestedWidgets
    val appSlots = if (needsOverflow) (totalCapacity - 1).coerceAtLeast(1) else totalCapacity
    val visibleApps = launchableItems.take(appSlots)
    val extraCount = (launchableItems.size - visibleApps.size).coerceAtLeast(0) +
        folder.items.count {
            it.itemType == DeckItemType.INTERNAL_WIDGET || it.itemType == DeckItemType.EXTERNAL_APPWIDGET_HOOK
        }

    val allSlots: List<DockGridSlot> = buildList {
        visibleApps.forEach { add(DockGridSlot.AppSlot(it)) }
        if (needsOverflow) add(DockGridSlot.OverflowSlot(extraCount.coerceAtLeast(1)))
    }
    val gridRows = allSlots.chunked(cols)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = folder.name,
        iconRes = RainDroidIcons.byKey(folder.iconName),
        verticalAlignment = if (gridRows.size > 1) Alignment.Top else Alignment.CenterVertically,
        modifier = modifier,
        onClick = popupAction,
    ) {
        gridRows.forEachIndexed { rowIdx, rowSlots ->
            if (rowIdx > 0) Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                rowSlots.forEach { slot ->
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (slot) {
                            is DockGridSlot.AppSlot -> {
                                val item = slot.item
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
                                Box(
                                    modifier = GlanceModifier
                                        .size(tileSizeDp.dp)
                                        .cornerRadius(13.dp)
                                        .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.10f)))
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
                                            fontSize = 9.5.sp,
                                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                        ),
                                    )
                                }
                            }
                            is DockGridSlot.OverflowSlot -> {
                                Box(
                                    modifier = GlanceModifier
                                        .size(tileSizeDp.dp)
                                        .cornerRadius(13.dp)
                                        .background(Color(ColorMath.withAlpha(folderTint, 0.22f)))
                                        .clickable(popupAction),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "+${slot.count}",
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = folderTint.toGlanceColorProvider(),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                        ),
                                    )
                                }
                                if (showLabels) {
                                    Spacer(modifier = GlanceModifier.height(2.dp))
                                    Text(
                                        text = "Dock",
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                            fontSize = 9.5.sp,
                                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
                val emptyTrailing = cols - rowSlots.size
                repeat(emptyTrailing) {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
private fun OpenDockButtonRow(
    appearance: ResolvedCardAppearance,
    folderTint: Int,
    iconRes: Int,
    label: String,
    withGlassRim: Boolean,
    pillHeight: Dp = 34.dp,
    onClickModifier: GlanceModifier = GlanceModifier,
) {
    val badgeSize = if (withGlassRim) 22.dp else 30.dp
    val badgeIconSize = if (withGlassRim) 13.dp else 17.dp
    val labelSp = (if (withGlassRim) 12f else 13f) * appearance.textScale.multiplier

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
