package com.raindroid.app.widget.modules

import android.app.PendingIntent
import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.fillMaxSize
import com.raindroid.app.BuildConfig
import com.raindroid.app.R
import com.raindroid.app.core.design.HorizontalAlignChoice
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.ui.popup.CardDetailPopupActivity
import com.raindroid.app.widget.OpenCardDetailPopupActionCallback
import com.raindroid.app.widget.TileHeightTier
import com.raindroid.app.widget.TileSizeClass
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
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val timeFormat = if (use24Hour) "HH:mm" else "h:mm a"
    val dateFormat = if (clockStyle == "EDITORIAL_TRACKED") "EEE  ·  MMM d" else "EEE, MMM d"
    val timeSp = when (sizeClass.heightTier) {
        TileHeightTier.COMPACT -> 21f
        TileHeightTier.STANDARD -> 26f
        TileHeightTier.TALL -> 30f
    } * appearance.textScale.multiplier
    val dateSp = (if (sizeClass.isCompactHeight) 10f else 11.5f) * appearance.textScale.multiplier
    val gravity = when (appearance.horizontalAlignment) {
        HorizontalAlignChoice.START -> Gravity.START or Gravity.CENTER_VERTICAL
        HorizontalAlignChoice.CENTER -> Gravity.CENTER
        HorizontalAlignChoice.END -> Gravity.END or Gravity.CENTER_VERTICAL
    }

    val openClockAction = actionRunCallback<OpenCardDetailPopupActionCallback>(
        actionParametersOf(
            WidgetActionKeys.MODULE_TYPE to WidgetModuleType.CLOCK.name,
            WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
            WidgetActionKeys.TILE_ID to tileId,
        ),
    )

    val remoteViews = RemoteViews(packageName, R.layout.glance_digital_clock).apply {
        setInt(R.id.glance_clock_root, "setGravity", gravity)

        setCharSequence(R.id.glance_clock_time, "setFormat12Hour", timeFormat)
        setCharSequence(R.id.glance_clock_time, "setFormat24Hour", timeFormat)
        setTextColor(R.id.glance_clock_time, appearance.onSurfaceArgb)
        setTextViewTextSize(R.id.glance_clock_time, TypedValue.COMPLEX_UNIT_SP, timeSp)

        setCharSequence(R.id.glance_clock_date, "setFormat12Hour", dateFormat)
        setCharSequence(R.id.glance_clock_date, "setFormat24Hour", dateFormat)
        setTextColor(R.id.glance_clock_date, appearance.mutedTextArgb)
        setTextViewTextSize(R.id.glance_clock_date, TypedValue.COMPLEX_UNIT_SP, dateSp)

        if (appContext != null) {
            val intent = CardDetailPopupActivity.createIntent(
                context = appContext,
                moduleTypeName = WidgetModuleType.CLOCK.name,
                appWidgetId = appWidgetId,
                tileId = tileId,
            )
            val reqCode = (appWidgetId * 31) xor tileId.hashCode()
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            setOnClickPendingIntent(R.id.glance_clock_root, pendingIntent)
            setOnClickPendingIntent(R.id.glance_clock_time, pendingIntent)
            setOnClickPendingIntent(R.id.glance_clock_date, pendingIntent)
        }
    }

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Clock",
        iconRes = RainDroidIcons.Clock,
        modifier = modifier,
        onClick = openClockAction,
    ) {
        AndroidRemoteViews(
            remoteViews = remoteViews,
            modifier = GlanceModifier.fillMaxSize(),
        )
    }
}
