package com.raindroid.app.core.design

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build

/**
 * Extracts harmonious theme tokens from the active Android system wallpaper using
 * WallpaperManager.getWallpaperColors(FLAG_SYSTEM) (API 27+) with guaranteed WCAG AA contrast.
 */
object WallpaperChameleonExtractor {

    fun extractTokens(context: Context, isSystemDark: Boolean): ThemeTokens {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val colors = runCatching {
                WallpaperManager.getInstance(context.applicationContext)
                    .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
            if (colors != null) {
                val primaryArgb = colors.primaryColor.toArgb()
                val secondaryArgb = colors.secondaryColor?.toArgb() ?: primaryArgb
                val tertiaryArgb = colors.tertiaryColor?.toArgb() ?: secondaryArgb
                val supportsDarkText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
                } else {
                    ColorMath.relativeLuminance(primaryArgb) > 0.52
                }
                return fromWallpaperArgb(
                    primaryArgb = primaryArgb,
                    secondaryArgb = secondaryArgb,
                    tertiaryArgb = tertiaryArgb,
                    preferLightSurface = supportsDarkText && !isSystemDark,
                )
            }
        }
        return defaultFallbackTokens(isSystemDark)
    }

    /**
     * Pure deterministic generator producing WCAG-AA-verified Wallpaper Chameleon tokens from
     * extracted wallpaper primary/secondary/tertiary ARGB colors.
     */
    fun fromWallpaperArgb(
        primaryArgb: Int,
        secondaryArgb: Int,
        tertiaryArgb: Int,
        preferLightSurface: Boolean = false,
    ): ThemeTokens {
        val (h1, s1, _) = ColorMath.argbToHsl(primaryArgb)
        val (h2, s2, _) = ColorMath.argbToHsl(secondaryArgb)
        val (h3, s3, _) = ColorMath.argbToHsl(tertiaryArgb)

        val bgArgb: Int
        val gradEndArgb: Int
        val surfArgb: Int
        val accentArgb: Int
        val secondaryAccentArgb: Int
        val borderArgb: Int
        val isDark: Boolean

        if (preferLightSurface) {
            isDark = false
            bgArgb = ColorMath.hslToArgb(h1, (s1 * 0.22f).coerceIn(0.05f, 0.24f), 0.96f)
            gradEndArgb = ColorMath.hslToArgb(h2, (s2 * 0.25f).coerceIn(0.06f, 0.26f), 0.91f)
            surfArgb = ColorMath.hslToArgb(h1, (s1 * 0.14f).coerceIn(0.03f, 0.16f), 0.99f)
            accentArgb = ColorMath.hslToArgb(h1, s1.coerceIn(0.48f, 0.85f), 0.42f)
            secondaryAccentArgb = ColorMath.hslToArgb(
                if (s2 > 0.15f) h2 else (h1 + 36f) % 360f,
                s2.coerceIn(0.42f, 0.80f),
                0.44f,
            )
            borderArgb = ColorMath.hslToArgb(h1, (s1 * 0.24f).coerceIn(0.08f, 0.28f), 0.82f)
        } else {
            isDark = true
            bgArgb = ColorMath.hslToArgb(h1, (s1 * 0.34f).coerceIn(0.10f, 0.36f), 0.08f)
            gradEndArgb = ColorMath.hslToArgb(h2, (s2 * 0.36f).coerceIn(0.12f, 0.38f), 0.14f)
            surfArgb = ColorMath.hslToArgb(h1, (s1 * 0.30f).coerceIn(0.10f, 0.32f), 0.12f)
            accentArgb = ColorMath.hslToArgb(h1, s1.coerceIn(0.55f, 0.92f), 0.62f)
            secondaryAccentArgb = ColorMath.hslToArgb(
                if (s3 > 0.15f) h3 else if (s2 > 0.15f) h2 else (h1 + 38f) % 360f,
                maxOf(s2, s3).coerceIn(0.50f, 0.88f),
                0.66f,
            )
            borderArgb = ColorMath.hslToArgb(h1, (s1 * 0.36f).coerceIn(0.14f, 0.40f), 0.26f)
        }

        val onSurfaceArgb = ColorMath.ensureReadableText(
            preferredTextArgb = if (isDark) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt(),
            surfaceArgb = surfArgb,
            minContrast = 4.5,
        )
        val mutedArgb = ColorMath.ensureReadableMutedText(
            preferredMutedArgb = if (isDark) 0xFFCBD5E1.toInt() else 0xFF475569.toInt(),
            surfaceArgb = surfArgb,
            minContrast = 3.5,
        )

        return ThemeTokens(
            presetId = ThemePresetId.WALLPAPER_CHAMELEON,
            backgroundHex = ColorMath.toHexRgb(bgArgb),
            gradientEndHex = ColorMath.toHexRgb(gradEndArgb),
            surfaceHex = ColorMath.toHexRgb(surfArgb),
            surfaceAlpha = if (isDark) 0.78f else 0.92f,
            accentHex = ColorMath.toHexRgb(accentArgb),
            secondaryAccentHex = ColorMath.toHexRgb(secondaryAccentArgb),
            onSurfaceHex = ColorMath.toHexRgb(onSurfaceArgb),
            mutedTextHex = ColorMath.toHexRgb(mutedArgb),
            borderHex = ColorMath.toHexRgb(borderArgb),
            borderWidthDp = 1f,
            cornerRadiusDp = 18,
            isDark = isDark,
        ).clamped()
    }

    fun defaultFallbackTokens(isSystemDark: Boolean): ThemeTokens {
        return fromWallpaperArgb(
            primaryArgb = if (isSystemDark) 0xFF2563EB.toInt() else 0xFF0284C7.toInt(),
            secondaryArgb = 0xFF6366F1.toInt(),
            tertiaryArgb = 0xFF38BDF8.toInt(),
            preferLightSurface = !isSystemDark,
        )
    }
}
