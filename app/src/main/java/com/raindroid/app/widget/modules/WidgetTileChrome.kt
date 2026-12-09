package com.raindroid.app.widget.modules

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.raindroid.app.core.design.FontFamilyChoice
import com.raindroid.app.core.design.HorizontalAlignChoice
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.widget.WidgetBitmapMemory

val LocalTileSlotDp = compositionLocalOf { 220f to 100f }

fun Int.toGlanceColorProvider(): ColorProvider = ColorProvider(Color(this))

fun FontFamilyChoice.toGlanceFontFamily(): FontFamily = when (this) {
    FontFamilyChoice.SANS -> FontFamily.SansSerif
    FontFamilyChoice.MONO -> FontFamily.Monospace
    FontFamilyChoice.SERIF -> FontFamily.Serif
    FontFamilyChoice.CONDENSED -> FontFamily.SansSerif
}

fun HorizontalAlignChoice.toGlanceHorizontalAlignment(): Alignment.Horizontal = when (this) {
    HorizontalAlignChoice.START -> Alignment.Start
    HorizontalAlignChoice.CENTER -> Alignment.CenterHorizontally
    HorizontalAlignChoice.END -> Alignment.End
}

/**
 * Unified Rainmeter-style tile container honoring FRAMELESS (0% fill, 0dp border),
 * FROSTED_GLASS, SOLID_CARD, GRADIENT, and per-card density while preserving the caller's
 * exact width/height modifiers inside proportional 2D grid bands.
 */
@Composable
fun RainGlanceTileContainer(
    appearance: ResolvedCardAppearance,
    defaultTitle: String,
    @DrawableRes iconRes: Int,
    modifier: GlanceModifier = GlanceModifier,
    onClick: Action? = null,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pad = appearance.density.paddingDp.dp
    val radius = appearance.cornerRadiusDp.dp
    val isFrameless = appearance.surfaceStyle == SurfaceStyle.FRAMELESS
    val hasBorder = appearance.borderWidthDp > 0f && appearance.borderArgb != 0

    if (isFrameless) {
        val colMod = if (onClick != null) modifier.clickable(onClick).padding(pad) else modifier.padding(pad)
        Column(
            modifier = colMod,
            horizontalAlignment = appearance.horizontalAlignment.toGlanceHorizontalAlignment(),
            verticalAlignment = verticalAlignment,
        ) {
            TileHeaderIfEnabled(appearance, defaultTitle, iconRes)
            content()
        }
    } else if (!hasBorder) {
        val surfaceMod = if (onClick != null) {
            modifier.cornerRadius(radius).background(Color(appearance.backgroundArgb)).clickable(onClick).padding(pad)
        } else {
            modifier.cornerRadius(radius).background(Color(appearance.backgroundArgb)).padding(pad)
        }
        Column(
            modifier = surfaceMod,
            horizontalAlignment = appearance.horizontalAlignment.toGlanceHorizontalAlignment(),
            verticalAlignment = verticalAlignment,
        ) {
            TileHeaderIfEnabled(appearance, defaultTitle, iconRes)
            content()
        }
    } else {
        val (slotW, slotH) = LocalTileSlotDp.current
        val glassBmp = WidgetBitmapMemory.renderGlassCardBitmap(
            widthDp = slotW,
            heightDp = slotH,
            cornerRadiusDp = appearance.cornerRadiusDp,
            backgroundArgb = appearance.backgroundArgb,
            borderArgb = appearance.borderArgb,
            isFrostedGlass = appearance.surfaceStyle == SurfaceStyle.FROSTED_GLASS,
        )
        if (glassBmp != null && !glassBmp.isRecycled) {
            Box(
                modifier = modifier.cornerRadius(radius),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(glassBmp),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = GlanceModifier.fillMaxSize(),
                )
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .let { if (onClick != null) it.clickable(onClick) else it }
                        .padding(pad),
                    horizontalAlignment = appearance.horizontalAlignment.toGlanceHorizontalAlignment(),
                    verticalAlignment = verticalAlignment,
                ) {
                    TileHeaderIfEnabled(appearance, defaultTitle, iconRes)
                    content()
                }
            }
        } else {
            val fallbackMod = modifier
                .cornerRadius(radius)
                .background(Color(appearance.backgroundArgb))
                .let { if (onClick != null) it.clickable(onClick) else it }
                .padding(pad)
            Column(
                modifier = fallbackMod,
                horizontalAlignment = appearance.horizontalAlignment.toGlanceHorizontalAlignment(),
                verticalAlignment = verticalAlignment,
            ) {
                TileHeaderIfEnabled(appearance, defaultTitle, iconRes)
                content()
            }
        }
    }
}

@Composable
private fun TileHeaderIfEnabled(
    appearance: ResolvedCardAppearance,
    defaultTitle: String,
    @DrawableRes iconRes: Int,
) {
    if (!appearance.showHeader) return
    val headerTitle = appearance.customTitle?.takeIf { it.isNotBlank() } ?: defaultTitle
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (appearance.showIcons) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                modifier = GlanceModifier.size(14.dp),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
        }
        Text(
            text = headerTitle.uppercase(),
            maxLines = 1,
            style = TextStyle(
                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                fontSize = (10f * appearance.textScale.multiplier).sp,
                fontWeight = FontWeight.Medium,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
    }
    Spacer(modifier = GlanceModifier.height(4.dp))
}
