package com.raindroid.app.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModelsTest {

    @Test
    fun framelessSurfaceForcesZeroAlphaAndZeroBorder() {
        val tokens = BuiltInSkinPacks.frostedGlassDeck.themeTokens
        val resolved = ColorMath.resolveCardAppearance(
            tokens = tokens,
            containerStyle = SurfaceStyle.FROSTED_GLASS,
            override = CardStyleOverride(
                surfaceStyle = SurfaceStyle.FRAMELESS,
                backgroundAlpha = 0.9f,
                borderWidthDp = 2f,
            ),
        )
        assertEquals(SurfaceStyle.FRAMELESS, resolved.surfaceStyle)
        assertEquals(0, (resolved.backgroundArgb ushr 24) and 0xFF)
        assertEquals(0f, resolved.borderWidthDp, 0.001f)
        assertEquals(0, resolved.borderArgb)
    }

    @Test
    fun colorMathEnsureReadableTextMeetsWcagAa() {
        val darkSurface = ColorMath.parseHex("#0E131B")
        val poorInk = ColorMath.parseHex("#1A2230")
        val readable = ColorMath.ensureReadableText(poorInk, darkSurface)
        assertTrue(ColorMath.contrastRatio(readable, darkSurface) >= 4.5)

        val lightSurface = ColorMath.parseHex("#FFFFFF")
        val readableLight = ColorMath.ensureReadableText(ColorMath.parseHex("#F1F5F9"), lightSurface)
        assertTrue(ColorMath.contrastRatio(readableLight, lightSurface) >= 4.5)
    }

    @Test
    fun perCardOverrideOverridesMeterTypographyAndAlignment() {
        val tokens = BuiltInSkinPacks.systemDarkTokens
        val resolved = ColorMath.resolveCardAppearance(
            tokens = tokens,
            containerStyle = SurfaceStyle.SOLID_CARD,
            override = CardStyleOverride(
                meterStyle = MeterStyle.CIRCULAR_GAUGE,
                fontFamily = FontFamilyChoice.MONO,
                textScale = TextScaleChoice.DISPLAY,
                horizontalAlignment = HorizontalAlignChoice.CENTER,
                letterSpacingSp = 1.5f,
                showHeader = false,
                customTitle = "HUD Core",
            ),
        )
        assertEquals(MeterStyle.CIRCULAR_GAUGE, resolved.meterStyle)
        assertEquals(FontFamilyChoice.MONO, resolved.fontFamily)
        assertEquals(TextScaleChoice.DISPLAY, resolved.textScale)
        assertEquals(HorizontalAlignChoice.CENTER, resolved.horizontalAlignment)
        assertEquals(1.5f, resolved.letterSpacingSp, 0.001f)
        assertEquals(false, resolved.showHeader)
        assertEquals("HUD Core", resolved.customTitle)
    }

    @Test
    fun clampedTokensEnforceSafeRanges() {
        val raw = ThemeTokens(
            surfaceAlpha = 5.0f,
            borderWidthDp = -2.0f,
            cornerRadiusDp = 999,
            backdropScrimAlpha = 1.5f,
            letterSpacingSp = 12f,
        ).clamped()
        assertEquals(1.0f, raw.surfaceAlpha, 0.001f)
        assertEquals(0.0f, raw.borderWidthDp, 0.001f)
        assertEquals(36, raw.cornerRadiusDp)
        assertEquals(0.9f, raw.backdropScrimAlpha, 0.001f)
        assertEquals(4.0f, raw.letterSpacingSp, 0.001f)
    }
}
