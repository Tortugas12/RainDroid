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
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AnalogClockGlanceTile(
    appearance: ResolvedCardAppearance,
    dialBitmap: Bitmap?,
    appWidgetId: Int,
    tileId: String,
    locale: Locale = Locale.US,
    now: LocalDateTime = LocalDateTime.now(),
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val dialDp = (minOf(metrics.innerWidthDp, metrics.innerHeightDp) * 0.88f).coerceIn(44f, 132f).dp
    val fallbackTimeSp = metrics.scaledSp(24f, 16f, 36f, appearance.textScale.multiplier)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Analog Clock",
        iconRes = RainDroidIcons.Clock,
        modifier = modifier,
        onClick = WidgetDirectIntents.openCardDetail(
            appContext = appContext,
            moduleType = WidgetModuleType.ANALOG_CLOCK,
            appWidgetId = appWidgetId,
            tileId = tileId,
        ),
    ) {
        Box(
            modifier = GlanceModifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (dialBitmap != null && !dialBitmap.isRecycled) {
                Image(
                    provider = ImageProvider(dialBitmap),
                    contentDescription = "Analog Clock",
                    modifier = GlanceModifier.size(dialDp),
                )
            } else {
                Text(
                    text = now.format(DateTimeFormatter.ofPattern("h:mm", locale)),
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = fallbackTimeSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}
