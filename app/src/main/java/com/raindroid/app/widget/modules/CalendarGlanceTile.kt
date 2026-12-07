package com.raindroid.app.widget.modules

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
import com.raindroid.app.data.repo.CalendarEventItem
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.TileHeightTier
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetModuleType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarGlanceTile(
    appearance: ResolvedCardAppearance,
    events: List<CalendarEventItem>,
    hasPermission: Boolean,
    use24Hour: Boolean,
    appWidgetId: Int,
    tileId: String,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    locale: Locale = Locale.US,
    modifier: GlanceModifier = GlanceModifier,
) {
    val timeFmt = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale)
    val dayFmt = DateTimeFormatter.ofPattern("MMM d", locale)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Calendar",
        iconRes = RainDroidIcons.Calendar,
        verticalAlignment = Alignment.Top,
        modifier = modifier.clickable(
            actionRunCallback<OpenCardDetailPopupActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.MODULE_TYPE to WidgetModuleType.CALENDAR.name,
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
            ),
        ),
    ) {
        if (!hasPermission) {
            CalendarStatusRow(
                appearance = appearance,
                title = "Grant Calendar access",
                hint = if (sizeClass.isCompactHeight) null else "Tap to enable",
            )
            return@RainGlanceTileContainer
        }

        if (events.isEmpty()) {
            CalendarStatusRow(
                appearance = appearance,
                title = "Clear schedule ahead",
                hint = null,
            )
            return@RainGlanceTileContainer
        }

        val maxRows = when (sizeClass.heightTier) {
            TileHeightTier.COMPACT -> 1
            TileHeightTier.STANDARD -> 2
            TileHeightTier.TALL -> 4
        }
        events.take(maxRows).forEachIndexed { idx, event ->
            if (idx > 0) Spacer(modifier = GlanceModifier.height(4.dp))
            val timeLabel = if (event.allDay) {
                event.startDate.format(dayFmt)
            } else {
                Instant.ofEpochMilli(event.startEpochMs)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFmt)
            }
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Text(
                    text = timeLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.accentArgb.toGlanceColorProvider(),
                        fontSize = (11f * appearance.textScale.multiplier).sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = event.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = (12f * appearance.textScale.multiplier).sp,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}

@Composable
private fun CalendarStatusRow(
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
                provider = ImageProvider(RainDroidIcons.Calendar),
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
