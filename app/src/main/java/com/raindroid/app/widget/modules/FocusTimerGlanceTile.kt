package com.raindroid.app.widget.modules

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.FocusTimerActionCallback
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetModuleType
import java.util.Locale

data class FocusTimerSnapshot(
    val isRunning: Boolean = false,
    val endEpochMs: Long = 0L,
    val remainingSeconds: Int = 25 * 60,
    val durationSeconds: Int = 25 * 60,
) {
    fun effectiveRemainingSeconds(nowMs: Long): Int {
        return if (isRunning && endEpochMs > 0L) {
            ((endEpochMs - nowMs) / 1000L).toInt().coerceAtLeast(0)
        } else {
            remainingSeconds.coerceAtLeast(0)
        }
    }
}

@Composable
fun FocusTimerGlanceTile(
    appearance: ResolvedCardAppearance,
    timer: FocusTimerSnapshot,
    nowMs: Long = System.currentTimeMillis(),
    appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    tileId: String = "",
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    modifier: GlanceModifier = GlanceModifier,
) {
    val remSec = timer.effectiveRemainingSeconds(nowMs)
    val mins = remSec / 60
    val secs = remSec % 60
    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Focus Timer",
        iconRes = RainDroidIcons.SleepTimer,
        modifier = modifier.clickable(
            actionRunCallback<OpenCardDetailPopupActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.MODULE_TYPE to WidgetModuleType.FOCUS_TIMER.name,
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
            ),
        ),
    ) {
        val timeFontSize = if (sizeClass.isCompactHeight) 18f else 22f
        Text(
            text = formatted,
            maxLines = 1,
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = (timeFontSize * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        Spacer(modifier = GlanceModifier.height(if (sizeClass.isCompactHeight) 4.dp else 6.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .cornerRadius(8.dp)
                    .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.22f)))
                    .clickable(
                        actionRunCallback<FocusTimerActionCallback>(
                            actionParametersOf(WidgetActionKeys.FOCUS_ACTION to "TOGGLE"),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(if (timer.isRunning) RainDroidIcons.Pause else RainDroidIcons.Play),
                        contentDescription = if (timer.isRunning) "Pause Focus" else "Start Focus",
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(12.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = if (timer.isRunning) "Pause" else "Start",
                        style = TextStyle(
                            color = appearance.accentArgb.toGlanceColorProvider(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .cornerRadius(8.dp)
                    .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.10f)))
                    .clickable(
                        actionRunCallback<FocusTimerActionCallback>(
                            actionParametersOf(WidgetActionKeys.FOCUS_ACTION to "RESET"),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Reset",
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}
