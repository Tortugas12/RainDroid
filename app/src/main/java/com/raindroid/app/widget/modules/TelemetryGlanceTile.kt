package com.raindroid.app.widget.modules

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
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
import com.raindroid.app.widget.TileMetrics
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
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
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val gaugeDp = metrics.fitGaugeSizeDp(count = 3, gapDp = 6f, minDp = 34f, maxDp = 80f).dp
    val rowSpacingDp = metrics.scaledDp(6f, 3.5f, 10f).dp

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Telemetry · ${telemetry.networkLabel}",
        iconRes = RainDroidIcons.Ram,
        modifier = modifier.clickable(
            WidgetDirectIntents.openCardDetail(
                appContext = appContext,
                moduleType = WidgetModuleType.TELEMETRY,
                appWidgetId = appWidgetId,
                tileId = tileId,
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
                        shortLabel = "BAT",
                        percent = telemetry.batteryPercent,
                        gaugeDp = gaugeDp,
                        appearance = appearance,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    GaugeSlot(
                        bitmap = ramGaugeBitmap,
                        shortLabel = "RAM",
                        percent = telemetry.ramUsedPercent,
                        gaugeDp = gaugeDp,
                        appearance = appearance,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    GaugeSlot(
                        bitmap = storageGaugeBitmap,
                        shortLabel = "DSK",
                        percent = telemetry.storageUsedPercent,
                        gaugeDp = gaugeDp,
                        appearance = appearance,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
            }
            MeterStyle.SEGMENTED_PILL -> {
                SegmentedMeterRow("BAT", telemetry.batteryPercent, appearance, metrics)
                Spacer(modifier = GlanceModifier.height(rowSpacingDp))
                SegmentedMeterRow("RAM", telemetry.ramUsedPercent, appearance, metrics)
                Spacer(modifier = GlanceModifier.height(rowSpacingDp))
                SegmentedMeterRow("DSK", telemetry.storageUsedPercent, appearance, metrics)
            }
            MeterStyle.TEXT_ONLY -> {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        text = "BAT ${telemetry.batteryPercent}% · RAM ${telemetry.ramUsedPercent}% · DSK ${telemetry.storageUsedPercent}% · ${telemetry.networkLabel}",
                        maxLines = 2,
                        style = TextStyle(
                            color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                            fontSize = metrics.scaledSp(12.5f, 10.5f, 16f, appearance.textScale.multiplier).sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
            MeterStyle.LINEAR_BAR -> {
                LinearMeterRow("BAT", telemetry.batteryPercent, appearance, metrics)
                Spacer(modifier = GlanceModifier.height(rowSpacingDp))
                LinearMeterRow("RAM", telemetry.ramUsedPercent, appearance, metrics)
                Spacer(modifier = GlanceModifier.height(rowSpacingDp))
                LinearMeterRow("DSK", telemetry.storageUsedPercent, appearance, metrics)
            }
        }
    }
}

@Composable
private fun GaugeSlot(
    bitmap: Bitmap?,
    shortLabel: String,
    percent: Int,
    gaugeDp: Dp,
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
                contentDescription = "$shortLabel $percent%",
                modifier = GlanceModifier.size(gaugeDp),
            )
        } else {
            Text(
                text = shortLabel,
                maxLines = 1,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = (9.5f * appearance.textScale.multiplier).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            Text(
                text = "$percent%",
                maxLines = 1,
                style = TextStyle(
                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                    fontSize = (12f * appearance.textScale.multiplier).sp,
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
    metrics: TileMetrics,
) {
    val clamped = percent.coerceIn(0, 100)
    val labelSp = metrics.scaledSp(10.5f, 9f, 13.5f, appearance.textScale.multiplier)
    val barHeightDp = metrics.scaledDp(6f, 4f, 9f).dp
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = GlanceModifier.width(34.dp),
            style = TextStyle(
                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                fontSize = labelSp.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        LinearProgressIndicator(
            progress = clamped / 100f,
            modifier = GlanceModifier
                .defaultWeight()
                .height(barHeightDp),
            color = appearance.accentArgb.toGlanceColorProvider(),
            backgroundColor = ColorMath.withAlpha(appearance.onSurfaceArgb, 0.16f).toGlanceColorProvider(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = "$clamped%",
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = labelSp.sp,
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
    metrics: TileMetrics,
) {
    val filledSegments = ((percent.coerceIn(0, 100) / 100f) * 8f).toInt().coerceIn(0, 8)
    val labelSp = metrics.scaledSp(10.5f, 9f, 13.5f, appearance.textScale.multiplier)
    val barHeightDp = metrics.scaledDp(6f, 4f, 9f).dp
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = GlanceModifier.width(34.dp),
            style = TextStyle(
                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                fontSize = labelSp.sp,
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
                        .height(barHeightDp)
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
                fontSize = labelSp.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
    }
}
