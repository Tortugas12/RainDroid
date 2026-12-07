package com.raindroid.app.widget.modules

import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import com.raindroid.app.BuildConfig
import com.raindroid.app.R
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun ClockGlanceTile(
    appearance: ResolvedCardAppearance,
    use24Hour: Boolean,
    clockStyle: String,
    appWidgetId: Int,
    tileId: String,
    packageName: String = BuildConfig.APPLICATION_ID,
    modifier: GlanceModifier = GlanceModifier,
) {
    val timeFormat = if (use24Hour) "HH:mm" else "h:mm a"
    val dateFormat = if (clockStyle == "EDITORIAL_TRACKED") "EEE  ·  MMM d" else "EEE, MMM d"

    val remoteViews = RemoteViews(packageName, R.layout.glance_digital_clock).apply {
        setCharSequence(R.id.glance_clock_time, "setFormat12Hour", timeFormat)
        setCharSequence(R.id.glance_clock_time, "setFormat24Hour", timeFormat)
        setTextColor(R.id.glance_clock_time, appearance.onSurfaceArgb)
        setTextViewTextSize(R.id.glance_clock_time, TypedValue.COMPLEX_UNIT_SP, 26f * appearance.textScale.multiplier)

        setCharSequence(R.id.glance_clock_date, "setFormat12Hour", dateFormat)
        setCharSequence(R.id.glance_clock_date, "setFormat24Hour", dateFormat)
        setTextColor(R.id.glance_clock_date, appearance.mutedTextArgb)
        setTextViewTextSize(R.id.glance_clock_date, TypedValue.COMPLEX_UNIT_SP, 11f * appearance.textScale.multiplier)
    }

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Clock",
        iconRes = RainDroidIcons.Clock,
        modifier = modifier.clickable(
            actionRunCallback<OpenCardDetailPopupActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.MODULE_TYPE to WidgetModuleType.CLOCK.name,
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
            ),
        ),
    ) {
        AndroidRemoteViews(remoteViews = remoteViews)
    }
}
