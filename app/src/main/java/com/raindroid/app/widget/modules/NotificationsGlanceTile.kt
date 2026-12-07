package com.raindroid.app.widget.modules

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun NotificationsGlanceTile(
    appearance: ResolvedCardAppearance,
    notifications: List<NotificationSummaryItem>,
    listenerConnected: Boolean,
    appWidgetId: Int,
    tileId: String,
    modifier: GlanceModifier = GlanceModifier,
) {
    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Notifications",
        iconRes = RainDroidIcons.Notifications,
        modifier = modifier.clickable(
            actionRunCallback<OpenCardDetailPopupActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.MODULE_TYPE to WidgetModuleType.NOTIFICATIONS.name,
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
            ),
        ),
    ) {
        if (!listenerConnected) {
            Text(
                text = "Enable Notification Access in Settings",
                maxLines = 2,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = (11f * appearance.textScale.multiplier).sp,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            return@RainGlanceTileContainer
        }

        if (notifications.isEmpty()) {
            Text(
                text = "All caught up",
                maxLines = 1,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = (12f * appearance.textScale.multiplier).sp,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            return@RainGlanceTileContainer
        }

        notifications.take(3).forEachIndexed { idx, item ->
            if (idx > 0) Spacer(modifier = GlanceModifier.height(4.dp))
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                Text(
                    text = item.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = (12f * appearance.textScale.multiplier).sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                if (item.preview.isNotBlank()) {
                    Text(
                        text = item.preview,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.mutedTextArgb.toGlanceColorProvider(),
                            fontSize = (11f * appearance.textScale.multiplier).sp,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
        }
    }
}
