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

    val bg = resolved.backgroundHex.toComposeColor(0xFF0D1117.toInt())
    val surface = resolved.surfaceHex.toComposeColor(0xFF161B22.toInt())
    val accent = resolved.accentHex.toComposeColor(0xFF6366F1.toInt())
    val secondary = resolved.secondaryAccentHex.toComposeColor(0xFF38BDF8.toInt())
    val onSurface = resolved.onSurfaceHex.toComposeColor(0xFFF8FAFC.toInt())
    val muted = resolved.mutedTextHex.toComposeColor(0xFF94A3B8.toInt())
    val border = resolved.borderHex.toComposeColor(0xFF303B4E.toInt())

    val colorScheme = if (resolved.isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(ColorMath.ensureReadableText(0xFFFFFFFF.toInt(), ColorMath.parseHex(resolved.accentHex))),
            secondary = secondary,
            onSecondary = Color(ColorMath.ensureReadableText(0xFF0F172A.toInt(), ColorMath.parseHex(resolved.secondaryAccentHex))),
            background = bg,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surface.copy(alpha = 0.85f),
            onSurfaceVariant = muted,
            outline = border,
            outlineVariant = border.copy(alpha = 0.55f),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color(ColorMath.ensureReadableText(0xFFFFFFFF.toInt(), ColorMath.parseHex(resolved.accentHex))),
            secondary = secondary,
            onSecondary = Color(ColorMath.ensureReadableText(0xFFFFFFFF.toInt(), ColorMath.parseHex(resolved.secondaryAccentHex))),
            background = bg,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = bg,
            onSurfaceVariant = muted,
            outline = border,
            outlineVariant = border.copy(alpha = 0.6f),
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
