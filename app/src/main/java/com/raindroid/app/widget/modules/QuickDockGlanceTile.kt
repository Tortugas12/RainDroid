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
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.widget.LaunchAppActionCallback
import com.raindroid.app.widget.OpenShortcutActionCallback
import com.raindroid.app.widget.OpenSmartFolderPopupActionCallback
import com.raindroid.app.widget.WidgetActionKeys

@Composable
fun QuickDockGlanceTile(
    appearance: ResolvedCardAppearance,
    folder: GlanceFolderDisplay?,
    appWidgetId: Int,
    appIcons: Map<String, Bitmap>,
    maxSlots: Int = 5,
    modifier: GlanceModifier = GlanceModifier,
) {
    val items = folder?.items.orEmpty().take(maxSlots.coerceIn(2, 6))

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = folder?.name ?: "Quick Dock",
        iconRes = RainDroidIcons.Shortcut,
        modifier = modifier.fillMaxSize(),
    ) {
        if (items.isEmpty()) {
            Text(
                text = "Add apps or links to a Smart Folder",
                maxLines = 2,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = (11f * appearance.textScale.multiplier).sp,
                ),
            )
            return@RainGlanceTileContainer
        }

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { idx, item ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                val clickAction = when (item.itemType) {
                    DeckItemType.APP -> actionRunCallback<LaunchAppActionCallback>(
                        actionParametersOf(
                            WidgetActionKeys.PACKAGE_NAME to item.packageName,
                            WidgetActionKeys.ACTIVITY_NAME to item.activityName,
                        ),
                    )
                    DeckItemType.SHORTCUT -> actionRunCallback<OpenShortcutActionCallback>(
                        actionParametersOf(WidgetActionKeys.SHORTCUT_URI to item.shortcutUri),
                    )
                    DeckItemType.INTERNAL_WIDGET, DeckItemType.EXTERNAL_APPWIDGET_HOOK ->
                        actionRunCallback<OpenSmartFolderPopupActionCallback>(
                            actionParametersOf(
                                WidgetActionKeys.FOLDER_ID to (folder?.folderId.orEmpty()),
                                WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                            ),
                        )
                }
                val bmp = if (item.itemType == DeckItemType.APP) appIcons[item.packageName] else null
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(10.dp)
                        .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.08f)))
                        .clickable(clickAction)
                        .padding(vertical = 6.dp, horizontal = 4.dp),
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
                            colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                            modifier = GlanceModifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = item.label,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = 9.sp,
                        ),
                    )
                }
            }
        }
    }
}
