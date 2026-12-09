package com.raindroid.app.widget.modules

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.CountdownTileConfig
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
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
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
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
        modifier = modifier,
        onClick = WidgetDirectIntents.openCardDetail(
            appContext = appContext,
            moduleType = WidgetModuleType.COUNTDOWN,
            appWidgetId = appWidgetId,
            tileId = tileId,
        ),
    ) {
        Text(
            text = headline,
            maxLines = 1,
            style = TextStyle(
                color = appearance.accentArgb.toGlanceColorProvider(),
                fontSize = metrics.scaledSp(26f, 18f, 40f, appearance.textScale.multiplier).sp,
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
                fontSize = metrics.scaledSp(11.5f, 9.5f, 15f, appearance.textScale.multiplier).sp,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        if (metrics.isTallHeight && config.eventTitle.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = targetDate.toString(),
                maxLines = 1,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = metrics.scaledSp(10f, 9f, 12.5f).sp,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
        }
    }
}
