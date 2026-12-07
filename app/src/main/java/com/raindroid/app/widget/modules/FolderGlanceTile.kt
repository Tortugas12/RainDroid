package com.raindroid.app.widget.modules

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
            Text(
                text = "Create a Smart Folder in Vault",
                maxLines = 2,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = (11f * appearance.textScale.multiplier).sp,
                ),
            )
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

    val useCompactMode = dockConfig.cardStyle == QuickDockCardStyle.COMPACT_BUTTON || launchableItems.isEmpty()

    if (useCompactMode) {
        RainGlanceTileContainer(
            appearance = appearance,
            defaultTitle = folder.name,
            iconRes = if (isExpanded) RainDroidIcons.FolderOpen else RainDroidIcons.byKey(folder.iconName),
            modifier = modifier.clickable(triggerAction),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (appearance.showIcons) {
                    Box(
                        modifier = GlanceModifier
                            .size(32.dp)
                            .cornerRadius(10.dp)
                            .background(Color(ColorMath.withAlpha(folderTint, 0.18f))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            provider = ImageProvider(
                                if (isExpanded) RainDroidIcons.FolderOpen else RainDroidIcons.byKey(folder.iconName),
                            ),
                            contentDescription = folder.name,
                            colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                            modifier = GlanceModifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                }
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = folder.name,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = (13f * appearance.textScale.multiplier).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                    val subtitle = when {
                        isInlineCompact -> "${folder.items.size} items · Inline tray"
                        dockConfig.cardStyle == QuickDockCardStyle.COMPACT_BUTTON && folder.items.isNotEmpty() -> "Open Dock"
                        folder.items.isNotEmpty() -> "${folder.items.size} items · Open Dock"
                        else -> "Tap to open dock"
                    }
                    Text(
                        text = subtitle,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.mutedTextArgb.toGlanceColorProvider(),
                            fontSize = (10f * appearance.textScale.multiplier).sp,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
                Image(
                    provider = ImageProvider(RainDroidIcons.ChevronRight),
                    contentDescription = "Open Dock",
                    colorFilter = ColorFilter.tint(appearance.mutedTextArgb.toGlanceColorProvider()),
                    modifier = GlanceModifier.size(16.dp),
                )
            }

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

    val visibleApps = launchableItems.take(dockConfig.maxSlots.coerceIn(1, 5))
    val hiddenCount = (folder.items.size - visibleApps.size).coerceAtLeast(0)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = folder.name,
        iconRes = RainDroidIcons.byKey(folder.iconName),
        modifier = modifier.clickable(popupAction),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            visibleApps.forEachIndexed { idx, item ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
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
                        .cornerRadius(12.dp)
                        .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.08f)))
                        .clickable(itemClick)
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (item.itemType == DeckItemType.APP) {
                        if (bmp != null && !bmp.isRecycled) {
                            Image(
                                provider = ImageProvider(bmp),
                                contentDescription = item.label,
                                modifier = GlanceModifier.size(24.dp),
                            )
                        } else {
                            Image(
                                provider = ImageProvider(RainDroidIcons.byKey(item.iconKey)),
                                contentDescription = item.label,
                                colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                                modifier = GlanceModifier.size(22.dp),
                            )
                        }
                    } else {
                        Image(
                            provider = ImageProvider(RainDroidIcons.byKey(item.iconKey)),
                            contentDescription = item.label,
                            colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                            modifier = GlanceModifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = item.label,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = 9.5f.sp,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
            Spacer(modifier = GlanceModifier.width(5.dp))
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .cornerRadius(12.dp)
                    .background(Color(ColorMath.withAlpha(folderTint, 0.18f)))
                    .clickable(popupAction)
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    provider = ImageProvider(RainDroidIcons.byKey(folder.iconName)),
                    contentDescription = "Open Dock",
                    colorFilter = ColorFilter.tint(folderTint.toGlanceColorProvider()),
                    modifier = GlanceModifier.size(22.dp),
                )
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = if (hiddenCount > 0) "+$hiddenCount Dock" else "Dock",
                    maxLines = 1,
                    style = TextStyle(
                        color = folderTint.toGlanceColorProvider(),
                        fontSize = 9.5f.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}
