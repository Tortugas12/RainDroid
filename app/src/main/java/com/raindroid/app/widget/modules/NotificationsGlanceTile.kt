package com.raindroid.app.widget.modules

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun NotificationsGlanceTile(
    appearance: ResolvedCardAppearance,
    notifications: List<NotificationSummaryItem>,
    listenerConnected: Boolean,
    appWidgetId: Int,
    tileId: String,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val showPreview = metrics.innerHeightDp >= 78f
    val rowHeightDp = if (showPreview) metrics.scaledDp(32f, 26f, 40f) else metrics.scaledDp(19f, 16f, 25f)
    val maxRows = metrics.maxListRows(rowHeightDp, maxCap = 8)
    val titleSp = metrics.scaledSp(12.5f, 10.5f, 15.5f, appearance.textScale.multiplier)
    val previewSp = metrics.scaledSp(11f, 9.5f, 13.5f, appearance.textScale.multiplier)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Notifications",
        iconRes = RainDroidIcons.Notifications,
        verticalAlignment = if (listenerConnected && notifications.isNotEmpty()) Alignment.Top else Alignment.CenterVertically,
        modifier = modifier.clickable(
            WidgetDirectIntents.openCardDetail(
                appContext = appContext,
                moduleType = WidgetModuleType.NOTIFICATIONS,
                appWidgetId = appWidgetId,
                tileId = tileId,
            ),
        ),
    ) {
        if (!listenerConnected) {
            NotificationStatusRow(
                appearance = appearance,
                title = "Enable Notification Access",
                hint = if (sizeClass.isCompactHeight) null else "Tap to enable",
            )
            return@RainGlanceTileContainer
        }

        if (notifications.isEmpty()) {
            NotificationStatusRow(
                appearance = appearance,
                title = "All caught up",
                hint = null,
            )
            return@RainGlanceTileContainer
        }

        notifications.take(maxRows).forEachIndexed { idx, item ->
            if (idx > 0) Spacer(modifier = GlanceModifier.height(4.dp))
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                Text(
                    text = item.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = titleSp.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                if (item.preview.isNotBlank() && showPreview) {
                    Text(
                        text = item.preview,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.mutedTextArgb.toGlanceColorProvider(),
                            fontSize = previewSp.sp,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationStatusRow(
    appearance: ResolvedCardAppearance,
    title: String,
    hint: String?,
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
                provider = ImageProvider(RainDroidIcons.Notifications),
                contentDescription = null,
                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                modifier = GlanceModifier.size(15.dp),
            )
        }
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title,
                maxLines = 1,
                style = TextStyle(
                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                    fontSize = (12f * appearance.textScale.multiplier).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            if (hint != null) {
                Text(
                    text = hint,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = (10f * appearance.textScale.multiplier).sp,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}
