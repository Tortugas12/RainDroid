package com.raindroid.app.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalRainThemeTokens = staticCompositionLocalOf { BuiltInSkinPacks.systemDarkTokens }

fun FontFamilyChoice.toComposeFontFamily(): FontFamily = when (this) {
    FontFamilyChoice.SANS -> FontFamily.SansSerif
    FontFamilyChoice.MONO -> FontFamily.Monospace
    FontFamilyChoice.SERIF -> FontFamily.Serif
    FontFamilyChoice.CONDENSED -> FontFamily.SansSerif
}

fun Int.toComposeColor(): Color = Color(this)

fun String.toComposeColor(fallbackArgb: Int = 0xFF0D1117.toInt()): Color =
    Color(ColorMath.parseHex(this, fallbackArgb))

@Composable
fun RainDroidTheme(
    tokens: ThemeTokens? = null,
    content: @Composable () -> Unit,
) {
    val isSystemDark = isSystemInDarkTheme()
    val resolved = (tokens ?: BuiltInSkinPacks.resolveTokens(ThemePresetId.FOLLOW_SYSTEM, isSystemDark)).clamped()
    val palette = ColorMath.auditThemePalette(resolved)

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = Color(palette.primaryArgb),
            onPrimary = Color(palette.onPrimaryArgb),
            primaryContainer = Color(palette.primaryContainerArgb),
            onPrimaryContainer = Color(palette.onPrimaryContainerArgb),
            secondary = Color(palette.secondaryArgb),
            onSecondary = Color(palette.onSecondaryArgb),
            secondaryContainer = Color(palette.secondaryContainerArgb),
            onSecondaryContainer = Color(palette.onSecondaryContainerArgb),
            background = Color(palette.backgroundArgb),
            onBackground = Color(palette.onBackgroundArgb),
            surface = Color(palette.surfaceArgb),
            onSurface = Color(palette.onSurfaceArgb),
            surfaceVariant = Color(palette.surfaceVariantArgb),
            onSurfaceVariant = Color(palette.onSurfaceVariantArgb),
            outline = Color(palette.outlineArgb),
            outlineVariant = Color(palette.outlineVariantArgb),
            surfaceContainerLowest = Color(palette.surfaceContainerLowestArgb),
            surfaceContainerLow = Color(palette.surfaceContainerLowArgb),
            surfaceContainer = Color(palette.surfaceContainerArgb),
            surfaceContainerHigh = Color(palette.surfaceContainerHighArgb),
            surfaceContainerHighest = Color(palette.surfaceContainerHighestArgb),
        )
    } else {
        lightColorScheme(
            primary = Color(palette.primaryArgb),
            onPrimary = Color(palette.onPrimaryArgb),
            primaryContainer = Color(palette.primaryContainerArgb),
            onPrimaryContainer = Color(palette.onPrimaryContainerArgb),
            secondary = Color(palette.secondaryArgb),
            onSecondary = Color(palette.onSecondaryArgb),
            secondaryContainer = Color(palette.secondaryContainerArgb),
            onSecondaryContainer = Color(palette.onSecondaryContainerArgb),
            background = Color(palette.backgroundArgb),
            onBackground = Color(palette.onBackgroundArgb),
            surface = Color(palette.surfaceArgb),
            onSurface = Color(palette.onSurfaceArgb),
            surfaceVariant = Color(palette.surfaceVariantArgb),
            onSurfaceVariant = Color(palette.onSurfaceVariantArgb),
            outline = Color(palette.outlineArgb),
            outlineVariant = Color(palette.outlineVariantArgb),
            surfaceContainerLowest = Color(palette.surfaceContainerLowestArgb),
            surfaceContainerLow = Color(palette.surfaceContainerLowArgb),
            surfaceContainer = Color(palette.surfaceContainerArgb),
            surfaceContainerHigh = Color(palette.surfaceContainerHighArgb),
            surfaceContainerHighest = Color(palette.surfaceContainerHighestArgb),
        )
    }

    val family = resolved.fontFamily.toComposeFontFamily()
    val scale = resolved.textScale.multiplier
    val tracking = resolved.letterSpacingSp.sp

    val typography = Typography(
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Light,
            fontSize = (32f * scale).sp,
            letterSpacing = tracking,
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * scale).sp,
            letterSpacing = tracking,
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * scale).sp,
            letterSpacing = tracking,
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * scale).sp,
            letterSpacing = tracking,
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * scale).sp,
            letterSpacing = tracking,
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * scale).sp,
            letterSpacing = tracking,
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (13f * scale).sp,
            letterSpacing = tracking,
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * scale).sp,
            letterSpacing = tracking,
        ),
    )

    CompositionLocalProvider(LocalRainThemeTokens provides resolved) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
