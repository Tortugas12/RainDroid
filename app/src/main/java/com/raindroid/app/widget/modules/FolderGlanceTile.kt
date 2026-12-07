package com.raindroid.app.widget.modules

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
import com.raindroid.app.widget.LaunchAppActionCallback
import com.raindroid.app.widget.OpenShortcutActionCallback
import com.raindroid.app.widget.OpenSmartFolderPopupActionCallback
import com.raindroid.app.widget.QuickDockCardStyle
import com.raindroid.app.widget.QuickDockTileConfig
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.ToggleInlineFolderActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetBitmapMemory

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
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    modifier: GlanceModifier = GlanceModifier,
) {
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

    val popupAction = actionRunCallback<OpenSmartFolderPopupActionCallback>(
        actionParametersOf(
            WidgetActionKeys.FOLDER_ID to folder.folderId,
            WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
        ),
    )
    val triggerAction = if (isInlineCompact) {
        actionRunCallback<ToggleInlineFolderActionCallback>(
            actionParametersOf(WidgetActionKeys.FOLDER_ID to folder.folderId),
        )
    } else {
        popupAction
    }

    val showLauncherStrip = dockConfig.cardStyle == QuickDockCardStyle.LAUNCHER_STRIP &&
        launchableItems.isNotEmpty() &&
        !sizeClass.isCompactHeight

    if (!showLauncherStrip) {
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
                                DeckItemType.APP -> actionRunCallback<LaunchAppActionCallback>(
                                    actionParametersOf(
                                        WidgetActionKeys.PACKAGE_NAME to item.packageName,
                                        WidgetActionKeys.ACTIVITY_NAME to item.activityName,
                                    ),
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

    val maxIconsForWidth = if (sizeClass.isNarrowWidth) 2 else if (sizeClass.isWideWidth) 5 else 4
    val visibleApps = launchableItems.take(dockConfig.maxSlots.coerceIn(1, maxIconsForWidth))
    val appTileHeight = if (sizeClass.isTallHeight) 48.dp else 40.dp
    val appIconSize = if (sizeClass.isTallHeight) 30.dp else 26.dp
    val fallbackIconSize = if (sizeClass.isTallHeight) 26.dp else 22.dp
    val stripGap = if (sizeClass.isTallHeight) 8.dp else 6.dp
    val pillHeight = if (sizeClass.isTallHeight) 36.dp else 32.dp

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = folder.name,
        iconRes = RainDroidIcons.byKey(folder.iconName),
        modifier = modifier,
        onClick = popupAction,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            visibleApps.forEachIndexed { idx, item ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                val itemClick = when (item.itemType) {
                    DeckItemType.APP -> actionRunCallback<LaunchAppActionCallback>(
                        actionParametersOf(
                            WidgetActionKeys.PACKAGE_NAME to item.packageName,
                            WidgetActionKeys.ACTIVITY_NAME to item.activityName,
                        ),
                    )
                    DeckItemType.SHORTCUT -> actionRunCallback<OpenShortcutActionCallback>(
                        actionParametersOf(WidgetActionKeys.SHORTCUT_URI to item.shortcutUri),
                    )
                    DeckItemType.INTERNAL_WIDGET, DeckItemType.EXTERNAL_APPWIDGET_HOOK -> popupAction
                }
                val bmp = if (item.itemType == DeckItemType.APP) appIcons[item.packageName] else null
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(appTileHeight)
                        .cornerRadius(12.dp)
                        .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.09f)))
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
            }
        }
        Spacer(modifier = GlanceModifier.height(stripGap))
        OpenDockButtonRow(
            appearance = appearance,
            folderTint = folderTint,
            iconRes = RainDroidIcons.byKey(folder.iconName),
            label = "Open Dock",
            withGlassRim = true,
            pillHeight = pillHeight,
            onClickModifier = GlanceModifier.clickable(popupAction),
        )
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
