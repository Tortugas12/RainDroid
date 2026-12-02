package com.raindroid.app.core.design

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic WCAG AA contrast audit across every ThemePresetId (light & dark),
 * every BuiltInSkinPacks entry, WallpaperChameleonExtractor, and autoFixTextContrast.
 */
class ThemeContrastAuditTest {

    @Test
    fun everyThemePresetMeetsWcagAaInBothLightAndDarkModes() {
        for (preset in ThemePresetId.entries) {
            for (isSystemDark in listOf(false, true)) {
                val tokens = BuiltInSkinPacks.resolveTokens(
                    presetId = preset,
                    isSystemDark = isSystemDark,
                    customTokens = BuiltInSkinPacks.systemDarkTokens,
                    albumAccentHex = "#E11D48",
                    albumSurfaceHex = "#1E1B4B",
                    wallpaperTokens = WallpaperChameleonExtractor.fromWallpaperArgb(
                        primaryArgb = if (isSystemDark) 0xFF0EA5E9.toInt() else 0xFFFDE68A.toInt(),
                        secondaryArgb = 0xFF6366F1.toInt(),
                        tertiaryArgb = 0xFF10B981.toInt(),
                        preferLightSurface = !isSystemDark,
                    ),
                )
                assertPalettePassesWcagAa("Preset=${preset.name} dark=$isSystemDark", ColorMath.auditThemePalette(tokens))
            }
        }
    }

    @Test
    fun everyBuiltInSkinPackMeetsWcagAaContrast() {
        for (pack in BuiltInSkinPacks.all) {
            val palette = ColorMath.auditThemePalette(pack.themeTokens)
            assertPalettePassesWcagAa("SkinPack=${pack.id}", palette)
        }
    }

    @Test
    fun autoFixTextContrastRepairsUnreadableDarkOnDarkCustomThemes() {
        val broken = ThemeTokens(
            presetId = ThemePresetId.CUSTOM,
            backgroundHex = "#0E131B",
            surfaceHex = "#0E131B",
            onSurfaceHex = "#111827", // dark-on-dark bug
            mutedTextHex = "#1F2937", // unreadable muted text
            isDark = true,
        )
        val repaired = ColorMath.autoFixTextContrast(broken)
        val surfArgb = ColorMath.parseHex(repaired.surfaceHex)
        val primaryRatio = ColorMath.contrastRatio(ColorMath.parseHex(repaired.onSurfaceHex), surfArgb)
        val mutedRatio = ColorMath.contrastRatio(ColorMath.parseHex(repaired.mutedTextHex), surfArgb)
        assertTrue("Repaired primary contrast was $primaryRatio", primaryRatio >= 4.5)
        assertTrue("Repaired muted contrast was $mutedRatio", mutedRatio >= 3.0)
    }

    private fun assertPalettePassesWcagAa(label: String, palette: AuditedThemePalette) {
        val bgRatio = ColorMath.contrastRatio(palette.onBackgroundArgb, palette.backgroundArgb)
        val surfRatio = ColorMath.contrastRatio(palette.onSurfaceArgb, palette.surfaceArgb)
        val mutedRatio = ColorMath.contrastRatio(palette.onSurfaceVariantArgb, palette.surfaceArgb)
        val primaryRatio = ColorMath.contrastRatio(palette.onPrimaryArgb, palette.primaryArgb)
        val secondaryRatio = ColorMath.contrastRatio(palette.onSecondaryArgb, palette.secondaryArgb)
        val primaryContRatio = ColorMath.contrastRatio(palette.onPrimaryContainerArgb, palette.primaryContainerArgb)
        val secondaryContRatio = ColorMath.contrastRatio(palette.onSecondaryContainerArgb, palette.secondaryContainerArgb)

        assertTrue("$label onBackground contrast $bgRatio < 4.5", bgRatio >= 4.5)
        assertTrue("$label onSurface contrast $surfRatio < 4.5", surfRatio >= 4.5)
        assertTrue("$label onSurfaceVariant (muted) contrast $mutedRatio < 3.0", mutedRatio >= 3.0)
        assertTrue("$label onPrimary contrast $primaryRatio < 4.5", primaryRatio >= 4.5)
        assertTrue("$label onSecondary contrast $secondaryRatio < 4.5", secondaryRatio >= 4.5)
        assertTrue("$label onPrimaryContainer contrast $primaryContRatio < 4.5", primaryContRatio >= 4.5)
        assertTrue("$label onSecondaryContainer contrast $secondaryContRatio < 4.5", secondaryContRatio >= 4.5)
    }
}
