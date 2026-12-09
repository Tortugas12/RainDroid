package com.raindroid.app.widget.modules

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.repo.DeviceTelemetrySnapshot
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun BatteryDetailGlanceTile(
    appearance: ResolvedCardAppearance,
    telemetry: DeviceTelemetrySnapshot,
    batteryRingBitmap: Bitmap?,
    appWidgetId: Int,
    tileId: String,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val openDetailAction = WidgetDirectIntents.openCardDetail(
        appContext = appContext,
        moduleType = WidgetModuleType.BATTERY_DETAIL,
        appWidgetId = appWidgetId,
        tileId = tileId,
    )
    val ringDpFloat = minOf(metrics.innerHeightDp - 4f, metrics.innerWidthDp * 0.40f).coerceIn(36f, 84f)
    val ringSize = ringDpFloat.dp
    val pctSp = metrics.scaledSp(20f, 15f, 30f, appearance.textScale.multiplier)
    val subtitleSp = metrics.scaledSp(11.5f, 9.5f, 14.5f, appearance.textScale.multiplier)
    val remainingTextW = metrics.innerWidthDp - ringDpFloat - 8f
    val subtitle = if (remainingTextW < 105f) {
        if (telemetry.isCharging) "Charging" else "On Battery"
    } else {
        if (telemetry.isCharging) "Charging · ${telemetry.networkLabel}" else "On Battery · ${telemetry.networkLabel}"
    }

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Battery",
        iconRes = RainDroidIcons.Battery,
        modifier = modifier,
        onClick = openDetailAction,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (batteryRingBitmap != null && !batteryRingBitmap.isRecycled) {
                Image(
                    provider = ImageProvider(batteryRingBitmap),
                    contentDescription = "Battery ${telemetry.batteryPercent}%",
                    modifier = GlanceModifier.size(ringSize),
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "${telemetry.batteryPercent}%",
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = pctSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                Text(
                    text = subtitle,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = subtitleSp.sp,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}
