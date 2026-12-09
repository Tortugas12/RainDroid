package com.raindroid.app.widget.modules

import android.appwidget.AppWidgetManager
import android.content.Context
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
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetDirectIntents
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
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val remSec = timer.effectiveRemainingSeconds(nowMs)
    val mins = remSec / 60
    val secs = remSec % 60
    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)
    val timerSp = metrics.scaledSp(24f, 17f, 36f, appearance.textScale.multiplier)
    val btnHorizPad = metrics.scaledDp(9f, 6f, 14f).dp
    val btnVertPad = metrics.scaledDp(5f, 3f, 8f).dp
    val btnIconDp = metrics.scaledDp(13f, 11f, 17f).dp
    val btnTextSp = metrics.scaledSp(10.5f, 9.5f, 13f)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Focus Timer",
        iconRes = RainDroidIcons.SleepTimer,
        modifier = modifier,
        onClick = WidgetDirectIntents.openCardDetail(
            appContext = appContext,
            moduleType = WidgetModuleType.FOCUS_TIMER,
            appWidgetId = appWidgetId,
            tileId = tileId,
        ),
    ) {
        Text(
            text = formatted,
            maxLines = 1,
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = timerSp.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        Spacer(modifier = GlanceModifier.height(if (metrics.isCompactHeight) 4.dp else 6.dp))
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
                    .padding(horizontal = btnHorizPad, vertical = btnVertPad),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(if (timer.isRunning) RainDroidIcons.Pause else RainDroidIcons.Play),
                        contentDescription = if (timer.isRunning) "Pause Focus" else "Start Focus",
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(btnIconDp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = if (timer.isRunning) "Pause" else "Start",
                        style = TextStyle(
                            color = appearance.accentArgb.toGlanceColorProvider(),
                            fontSize = btnTextSp.sp,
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
                    .padding(horizontal = btnHorizPad, vertical = btnVertPad),
            ) {
                Text(
                    text = "Reset",
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = btnTextSp.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}
