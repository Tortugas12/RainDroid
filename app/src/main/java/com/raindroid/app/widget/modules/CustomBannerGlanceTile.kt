package com.raindroid.app.widget.modules

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.CustomBannerTileConfig
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun CustomBannerGlanceTile(
    appearance: ResolvedCardAppearance,
    config: CustomBannerTileConfig,
    appWidgetId: Int,
    tileId: String,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Banner",
        iconRes = RainDroidIcons.SkinPack,
        modifier = modifier,
        onClick = WidgetDirectIntents.openCardDetail(
            appContext = appContext,
            moduleType = WidgetModuleType.CUSTOM_BANNER,
            appWidgetId = appWidgetId,
            tileId = tileId,
        ),
    ) {
        Text(
            text = config.headline.ifBlank { "RainDroid HUD" },
            maxLines = if (metrics.isTallHeight) 3 else 2,
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = metrics.scaledSp(22f, 15f, 34f, appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
        if (config.subtitle.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = config.subtitle,
                maxLines = 1,
                style = TextStyle(
                    color = appearance.accentArgb.toGlanceColorProvider(),
                    fontSize = metrics.scaledSp(11.5f, 9.5f, 15f, appearance.textScale.multiplier).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
        }
    }
}
