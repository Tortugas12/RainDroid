package com.raindroid.app.widget.modules

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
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
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun BatteryDetailGlanceTile(
    appearance: ResolvedCardAppearance,
    telemetry: DeviceTelemetrySnapshot,
    batteryRingBitmap: Bitmap?,
    appWidgetId: Int,
    tileId: String,
    modifier: GlanceModifier = GlanceModifier,
) {
    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Battery",
        iconRes = RainDroidIcons.Battery,
        modifier = modifier.clickable(
            actionRunCallback<OpenCardDetailPopupActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.MODULE_TYPE to WidgetModuleType.BATTERY_DETAIL.name,
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
            ),
        ),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (batteryRingBitmap != null && !batteryRingBitmap.isRecycled) {
                Image(
                    provider = ImageProvider(batteryRingBitmap),
                    contentDescription = "Battery ${telemetry.batteryPercent}%",
                    modifier = GlanceModifier.size(56.dp),
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "${telemetry.batteryPercent}%",
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = (20f * appearance.textScale.multiplier).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                Text(
                    text = if (telemetry.isCharging) "Charging · ${telemetry.networkLabel}" else "On Battery · ${telemetry.networkLabel}",
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = (10f * appearance.textScale.multiplier).sp,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}
