package com.raindroid.app.widget.modules

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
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
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun TelemetryGlanceTile(
    appearance: ResolvedCardAppearance,
    telemetry: DeviceTelemetrySnapshot,
    batteryGaugeBitmap: Bitmap?,
    ramGaugeBitmap: Bitmap?,
    storageGaugeBitmap: Bitmap?,
    appWidgetId: Int,
    tileId: String,
    modifier: GlanceModifier = GlanceModifier,
) {
    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Telemetry · ${telemetry.networkLabel}",
        iconRes = RainDroidIcons.Ram,
        modifier = modifier.clickable(
            actionRunCallback<OpenCardDetailPopupActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.MODULE_TYPE to WidgetModuleType.TELEMETRY.name,
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
            ),
        ),
    ) {
        when (appearance.meterStyle) {
            MeterStyle.CIRCULAR_GAUGE -> {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GaugeSlot(
                        bitmap = batteryGaugeBitmap,
                        fallbackLabel = "BAT ${telemetry.batteryPercent}%",
                        appearance = appearance,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    GaugeSlot(
                        bitmap = ramGaugeBitmap,
                        fallbackLabel = "RAM ${telemetry.ramUsedPercent}%",
                        appearance = appearance,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    GaugeSlot(
                        bitmap = storageGaugeBitmap,
                        fallbackLabel = "DSK ${telemetry.storageUsedPercent}%",
                        appearance = appearance,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
            }
            MeterStyle.SEGMENTED_PILL -> {
                SegmentedMeterRow("BAT", telemetry.batteryPercent, appearance)
                Spacer(modifier = GlanceModifier.height(5.dp))
                SegmentedMeterRow("RAM", telemetry.ramUsedPercent, appearance)
                Spacer(modifier = GlanceModifier.height(5.dp))
                SegmentedMeterRow("DSK", telemetry.storageUsedPercent, appearance)
            }
            MeterStyle.TEXT_ONLY -> {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        text = "BAT ${telemetry.batteryPercent}% · RAM ${telemetry.ramUsedPercent}% · DSK ${telemetry.storageUsedPercent}% · ${telemetry.networkLabel}",
                        maxLines = 2,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = (12f * appearance.textScale.multiplier).sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
            MeterStyle.LINEAR_BAR -> {
                LinearMeterRow("BAT", telemetry.batteryPercent, appearance)
                Spacer(modifier = GlanceModifier.height(5.dp))
                LinearMeterRow("RAM", telemetry.ramUsedPercent, appearance)
                Spacer(modifier = GlanceModifier.height(5.dp))
                LinearMeterRow("DSK", telemetry.storageUsedPercent, appearance)
            }
        }
    }
}

@Composable
private fun GaugeSlot(
    bitmap: Bitmap?,
    fallbackLabel: String,
    appearance: ResolvedCardAppearance,
    modifier: GlanceModifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = fallbackLabel,
                modifier = GlanceModifier.size(56.dp),
            )
        } else {
            Text(
                text = fallbackLabel,
                maxLines = 1,
                style = TextStyle(
                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                    fontSize = (11f * appearance.textScale.multiplier).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
        }
    }
}

@Composable
private fun LinearMeterRow(
    label: String,
    percent: Int,
    appearance: ResolvedCardAppearance,
) {
    val clamped = percent.coerceIn(0, 100)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = GlanceModifier.width(34.dp),
            style = TextStyle(
                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                fontSize = (10f * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Medium,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        LinearProgressIndicator(
            progress = clamped / 100f,
            modifier = GlanceModifier
                .defaultWeight()
                .height(5.dp),
            color = appearance.accentArgb.toGlanceColorProvider(),
            backgroundColor = ColorMath.withAlpha(appearance.onSurfaceArgb, 0.16f).toGlanceColorProvider(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = "$clamped%",
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = (10f * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
    }
}

@Composable
private fun SegmentedMeterRow(
    label: String,
    percent: Int,
    appearance: ResolvedCardAppearance,
) {
    val filledSegments = ((percent.coerceIn(0, 100) / 100f) * 8f).toInt().coerceIn(0, 8)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = GlanceModifier.width(34.dp),
            style = TextStyle(
                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                fontSize = (10f * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Medium,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        Row(modifier = GlanceModifier.defaultWeight()) {
            repeat(8) { idx ->
                val active = idx < filledSegments
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(6.dp)
                        .cornerRadius(3.dp)
                        .background(
                            Color(
                                if (active) appearance.accentArgb
                                else ColorMath.withAlpha(appearance.onSurfaceArgb, 0.16f),
                            ),
                        ),
                ) {}
                if (idx < 7) Spacer(modifier = GlanceModifier.width(3.dp))
            }
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = "${percent.coerceIn(0, 100)}%",
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = (10f * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
    }
}
