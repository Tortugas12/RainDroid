package com.raindroid.app.widget.modules

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.OpenClockAppActionCallback
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ClockGlanceTile(
    appearance: ResolvedCardAppearance,
    use24Hour: Boolean,
    clockStyle: String,
    locale: Locale = Locale.US,
    now: LocalDateTime = LocalDateTime.now(),
    modifier: GlanceModifier = GlanceModifier,
) {
    val timePattern = if (use24Hour) "HH:mm" else "h:mm"
    val timeText = now.format(DateTimeFormatter.ofPattern(timePattern, locale))
    val amPm = if (use24Hour) "" else now.format(DateTimeFormatter.ofPattern("a", locale))
    val datePattern = if (clockStyle == "EDITORIAL_TRACKED") "EEE  ·  MMM d" else "EEE, MMM d"
    val dateText = now.format(DateTimeFormatter.ofPattern(datePattern, locale)).uppercase(locale)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Clock",
        iconRes = RainDroidIcons.Clock,
        modifier = modifier
            .fillMaxWidth()
            .clickable(actionRunCallback<OpenClockAppActionCallback>()),
    ) {
        Text(
            text = if (amPm.isNotEmpty()) "$timeText $amPm" else timeText,
            maxLines = 1,
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = (28f * appearance.textScale.multiplier).sp,
                fontWeight = if (clockStyle == "EDITORIAL_TRACKED") FontWeight.Normal else FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = dateText,
            maxLines = 1,
            style = TextStyle(
                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                fontSize = (11f * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Medium,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
    }
}
