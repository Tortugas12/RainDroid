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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.data.repo.WeatherSnapshot
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun BentoStatusBarGlanceTile(
    appearance: ResolvedCardAppearance,
    use24Hour: Boolean,
    weather: WeatherSnapshot?,
    useCelsius: Boolean,
    telemetry: DeviceTelemetrySnapshot,
    notifications: List<NotificationSummaryItem>,
    appWidgetId: Int,
    tileId: String,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    locale: Locale = Locale.US,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val now = LocalDateTime.now()
    val timeText = now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", locale))
    val dateText = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    val timeSp = (20f * metrics.scaleFactor).coerceIn(16f, 24f) * appearance.textScale.multiplier
    val dateSp = (11.5f * metrics.scaleFactor) * appearance.textScale.multiplier
    val pillBg = Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.11f))

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Status",
        iconRes = RainDroidIcons.Clock,
        modifier = modifier,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(WidgetDirectIntents.openCardDetail(appContext, WidgetModuleType.CLOCK, appWidgetId, tileId)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = timeText,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = timeSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                if (metrics.innerWidthDp >= 240f) {
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = dateText,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.mutedTextArgb.toGlanceColorProvider(),
                            fontSize = dateSp.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }

            if (weather != null) {
                Row(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(pillBg)
                        .clickable(WidgetDirectIntents.openCardDetail(appContext, WidgetModuleType.WEATHER, appWidgetId, tileId))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.forWmoWeatherCode(weather.weatherCode, weather.isDay)),
                        contentDescription = weather.conditionLabel,
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(13.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = weather.currentTempFormatted(useCelsius),
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
            }

            if (metrics.innerWidthDp >= 200f) {
                Row(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(pillBg)
                        .clickable(WidgetDirectIntents.openCardDetail(appContext, WidgetModuleType.BATTERY_DETAIL, appWidgetId, tileId))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Battery),
                        contentDescription = "Battery ${telemetry.batteryPercent}%",
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(13.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "${telemetry.batteryPercent}%",
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
            }

            Row(
                modifier = GlanceModifier
                    .cornerRadius(12.dp)
                    .background(pillBg)
                    .clickable(WidgetDirectIntents.openCardDetail(appContext, WidgetModuleType.NOTIFICATIONS, appWidgetId, tileId))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(RainDroidIcons.Notifications),
                    contentDescription = "Notifications",
                    colorFilter = ColorFilter.tint(appearance.onSurfaceArgb.toGlanceColorProvider()),
                    modifier = GlanceModifier.size(14.dp),
                )
                if (notifications.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(8.dp)
                            .background(Color(appearance.accentArgb))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${notifications.size}",
                            maxLines = 1,
                            style = TextStyle(
                                color = 0xFF0F172A.toInt().toGlanceColorProvider(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }
}
