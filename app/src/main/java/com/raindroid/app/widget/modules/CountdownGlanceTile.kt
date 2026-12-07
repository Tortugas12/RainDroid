package com.raindroid.app.widget.modules

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.CountdownTileConfig
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetModuleType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun CountdownGlanceTile(
    appearance: ResolvedCardAppearance,
    config: CountdownTileConfig,
    appWidgetId: Int,
    tileId: String,
    today: LocalDate = LocalDate.now(),
    modifier: GlanceModifier = GlanceModifier,
) {
    val targetDate = runCatching { LocalDate.parse(config.targetDateIso) }.getOrNull() ?: today.plusDays(30)
    val daysDiff = ChronoUnit.DAYS.between(today, targetDate)
    val headline = when {
        daysDiff > 0L -> "${daysDiff}d"
        daysDiff == 0L -> "Today"
        else -> "+${-daysDiff}d"
    }

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = config.eventTitle.ifBlank { "Countdown" },
        iconRes = RainDroidIcons.Calendar,
        modifier = modifier.clickable(
            actionRunCallback<OpenCardDetailPopupActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.MODULE_TYPE to WidgetModuleType.COUNTDOWN.name,
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
            ),
        ),
    ) {
        Text(
            text = headline,
            maxLines = 1,
            style = TextStyle(
                color = appearance.accentArgb.toGlanceColorProvider(),
                fontSize = (24f * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = config.eventTitle.ifBlank { targetDate.toString() },
            maxLines = 1,
            style = TextStyle(
                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                fontSize = (11f * appearance.textScale.multiplier).sp,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
    }
}
