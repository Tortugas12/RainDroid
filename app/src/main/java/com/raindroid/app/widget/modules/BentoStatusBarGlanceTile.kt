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
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.FontFamilyChoice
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
    val isMono = appearance.fontFamily == FontFamilyChoice.MONO
    val timeMaxSp = if (isMono) 19f else 22f
    val timeSp = metrics.scaledSp(19f, 15f, timeMaxSp, appearance.textScale.multiplier)
    val dateSp = metrics.scaledSp(11f, 9.5f, 13f, appearance.textScale.multiplier)
    val pillIconDp = metrics.scaledDp(13f, 11f, 16f).dp
    val pillTextSp = metrics.scaledSp(10.5f, 9.5f, 12.5f, appearance.textScale.multiplier)
    val pillHorizPad = metrics.scaledDp(7f, 5.5f, 10f).dp
    val pillVertPad = metrics.scaledDp(4.5f, 3.5f, 7f).dp
    val pillBg = Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.11f))
    val stackDateBelow = metrics.innerHeightDp >= 52f && metrics.innerWidthDp < 360f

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
            if (stackDateBelow) {
                Column(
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
            } else {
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
                    if (metrics.innerWidthDp >= 290f) {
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
            }

            if (weather != null) {
                Row(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(pillBg)
                        .clickable(WidgetDirectIntents.openCardDetail(appContext, WidgetModuleType.WEATHER, appWidgetId, tileId))
                        .padding(horizontal = pillHorizPad, vertical = pillVertPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.forWmoWeatherCode(weather.weatherCode, weather.isDay)),
                        contentDescription = weather.conditionLabel,
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(pillIconDp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = weather.currentTempFormatted(useCelsius),
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = pillTextSp.sp,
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
                        .padding(horizontal = pillHorizPad, vertical = pillVertPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Battery),
                        contentDescription = "Battery ${telemetry.batteryPercent}%",
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(pillIconDp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "${telemetry.batteryPercent}%",
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = pillTextSp.sp,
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
                    .padding(horizontal = pillHorizPad, vertical = pillVertPad),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(RainDroidIcons.Notifications),
                    contentDescription = "Notifications",
                    colorFilter = ColorFilter.tint(appearance.onSurfaceArgb.toGlanceColorProvider()),
                    modifier = GlanceModifier.size(pillIconDp),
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
                                fontSize = metrics.scaledSp(10f, 9f, 12.5f).sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }
}
