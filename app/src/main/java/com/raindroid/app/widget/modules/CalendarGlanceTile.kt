package com.raindroid.app.widget.modules

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.repo.CalendarEventItem
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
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
            Text(
                text = "Grant Calendar access in Settings",
                maxLines = 2,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = (11f * appearance.textScale.multiplier).sp,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            return@RainGlanceTileContainer
        }

        if (events.isEmpty()) {
            Text(
                text = "Clear schedule ahead",
                maxLines = 1,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = (12f * appearance.textScale.multiplier).sp,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            return@RainGlanceTileContainer
        }

        events.take(3).forEachIndexed { idx, event ->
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
