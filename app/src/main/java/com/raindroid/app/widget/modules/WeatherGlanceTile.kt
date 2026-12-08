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
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WeatherGlanceTile(
    appearance: ResolvedCardAppearance,
    snapshot: WeatherSnapshot?,
    useCelsius: Boolean,
    lastError: String,
    appWidgetId: Int,
    tileId: String,
    showForecast: Boolean = true,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    locale: Locale = Locale.US,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val weatherIcon = if (snapshot != null) {
        RainDroidIcons.forWmoWeatherCode(snapshot.weatherCode, snapshot.isDay)
    } else {
        RainDroidIcons.WeatherPartly
    }
    val openWeatherAction = WidgetDirectIntents.openCardDetail(
        appContext = appContext,
        moduleType = WidgetModuleType.WEATHER,
        appWidgetId = appWidgetId,
        tileId = tileId,
    )

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = snapshot?.locationLabel ?: "Weather",
        iconRes = weatherIcon,
        modifier = modifier,
        onClick = openWeatherAction,
    ) {
        if (snapshot == null) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = appearance.horizontalAlignment.toGlanceHorizontalAlignment(),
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
                        provider = ImageProvider(RainDroidIcons.WeatherPartly),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(15.dp),
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = if (lastError.isNotBlank()) "Weather sync pending" else "Waiting for forecast",
                    maxLines = 2,
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = (12f * appearance.textScale.multiplier).sp,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
            return@RainGlanceTileContainer
        }

        val iconSize = (24f * metrics.scaleFactor).coerceIn(20f, 36f).dp
        val tempSp = (22f * metrics.scaleFactor).coerceIn(17f, 28f) * appearance.textScale.multiplier

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = appearance.horizontalAlignment.toGlanceHorizontalAlignment(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (appearance.showIcons) {
                Image(
                    provider = ImageProvider(weatherIcon),
                    contentDescription = snapshot.conditionLabel,
                    colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                    modifier = GlanceModifier.size(iconSize),
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Column {
                Text(
                    text = snapshot.currentTempFormatted(useCelsius),
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = tempSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                if (!(sizeClass.isCompactHeight && sizeClass.isNarrowWidth)) {
                    Text(
                        text = snapshot.conditionLabel,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.mutedTextArgb.toGlanceColorProvider(),
                            fontSize = (11.5f * appearance.textScale.multiplier).sp,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
        }

        if (showForecast && snapshot.daily.isNotEmpty() && metrics.innerHeightDp >= 106f) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                snapshot.daily.take(3).forEach { day ->
                    val shortDay = runCatching {
                        LocalDate.parse(day.dateIso).format(DateTimeFormatter.ofPattern("EEE", locale))
                    }.getOrDefault(day.dateIso.takeLast(2))
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = shortDay,
                            maxLines = 1,
                            style = TextStyle(
                                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                fontSize = (10f * appearance.textScale.multiplier).sp,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                        if (appearance.showIcons) {
                            Image(
                                provider = ImageProvider(RainDroidIcons.forWmoWeatherCode(day.weatherCode, true)),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                                modifier = GlanceModifier.size(14.dp),
                            )
                        }
                        Text(
                            text = "${snapshot.formatTemp(day.maxTempC, useCelsius).removeSuffix("°C").removeSuffix("°F")}/${snapshot.formatTemp(day.minTempC, useCelsius).removeSuffix("°C").removeSuffix("°F")}",
                            maxLines = 1,
                            style = TextStyle(
                                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                                fontSize = (10f * appearance.textScale.multiplier).sp,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                    }
                }
            }
        }
    }
}
