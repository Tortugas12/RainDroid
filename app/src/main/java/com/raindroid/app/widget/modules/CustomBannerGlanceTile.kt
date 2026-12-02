package com.raindroid.app.widget.modules

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.CustomBannerTileConfig

@Composable
fun CustomBannerGlanceTile(
    appearance: ResolvedCardAppearance,
    config: CustomBannerTileConfig,
    modifier: GlanceModifier = GlanceModifier,
) {
    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Banner",
        iconRes = RainDroidIcons.SkinPack,
        modifier = modifier.fillMaxSize(),
    ) {
        Text(
            text = config.headline.ifBlank { "RainDroid HUD" },
            maxLines = 2,
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = (20f * appearance.textScale.multiplier).sp,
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
                    fontSize = (11f * appearance.textScale.multiplier).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
        }
    }
}
