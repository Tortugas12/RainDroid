package com.raindroid.app.core.design

import com.raindroid.app.widget.GridCanvasSpec
import com.raindroid.app.widget.GridLayoutReducer
import com.raindroid.app.widget.GridTileSpec
import com.raindroid.app.widget.WidgetModuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertEquals(0.0f, resolved.letterSpacingSp, 0.001f)
        assertEquals(false, resolved.showHeader)
        assertEquals("HUD Core", resolved.customTitle)
    }

    @Test
    fun clampedTokensEnforceSafeRanges() {
        val raw = ThemeTokens(
            surfaceAlpha = 5.0f,
            borderWidthDp = 2.5f,
            cornerRadiusDp = 999,
            backdropScrimAlpha = 1.5f,
            letterSpacingSp = 12f,
        ).clamped()
        assertEquals(1.0f, raw.surfaceAlpha, 0.001f)
        assertEquals(1.0f, raw.borderWidthDp, 0.001f)
        assertEquals(36, raw.cornerRadiusDp)
        assertEquals(0.9f, raw.backdropScrimAlpha, 0.001f)
        assertEquals(0.0f, raw.letterSpacingSp, 0.001f)

        val zeroBorder = ThemeTokens(borderWidthDp = -2.0f).clamped()
        assertEquals(0.0f, zeroBorder.borderWidthDp, 0.001f)
    }

    @Suppress("DEPRECATION")
    @Test
    fun glanceParityNormalizesLegacySurfaceAndFont() {
        val tokens = BuiltInSkinPacks.frostedGlassDeck.themeTokens.copy(
            fontFamily = FontFamilyChoice.CONDENSED,
        )
        val resolved = ColorMath.resolveCardAppearance(
            tokens = tokens,
            containerStyle = SurfaceStyle.IMAGE_BACKDROP,
            override = CardStyleOverride(surfaceStyle = SurfaceStyle.GRADIENT),
        )
        assertEquals(SurfaceStyle.SOLID_CARD, resolved.surfaceStyle)
        assertEquals(FontFamilyChoice.SANS, resolved.fontFamily)
        assertEquals(0f, resolved.letterSpacingSp, 0.001f)
    }

    @Test
    fun defaultCardSurfaceStyleInheritsWhenContainerIsFrameless() {
        val tokens = BuiltInSkinPacks.frostedGlassDeck.themeTokens
        val resolved = ColorMath.resolveCardAppearance(
            tokens = tokens,
            containerStyle = SurfaceStyle.FRAMELESS,
            override = null,
        )
        assertEquals(SurfaceStyle.FROSTED_GLASS, resolved.surfaceStyle)
        assertEquals(1.0f, resolved.borderWidthDp, 0.001f)
    }

    @Test
    fun isModifiedFromDefaultDetectsPristineVsEditedPack() {
        val pack = BuiltInSkinPacks.frostedGlassDeck
        assertFalse(BuiltInSkinPacks.isModifiedFromDefault(pack.themeTokens, pack.containerSurfaceStyle))
        assertTrue(
            BuiltInSkinPacks.isModifiedFromDefault(
                pack.themeTokens.copy(accentHex = "#F43F5E"),
                pack.containerSurfaceStyle,
            ),
        )
        assertTrue(
            BuiltInSkinPacks.isModifiedFromDefault(
                pack.themeTokens.copy(surfaceAlpha = 0.55f),
                pack.containerSurfaceStyle,
            ),
        )
        assertTrue(
            BuiltInSkinPacks.isModifiedFromDefault(
                pack.themeTokens.copy(cornerRadiusDp = 12),
                pack.containerSurfaceStyle,
            ),
        )
    }

    @Test
    fun clearAndApplyCardVisualOverridesWorkCleanly() {
        val spec = GridCanvasSpec(
            tiles = listOf(
                GridTileSpec(
                    id = "t1",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.SOLID_CARD,
                        customTitle = "My Clock",
                    ),
                ),
                GridTileSpec(
                    id = "t2",
                    moduleType = WidgetModuleType.WEATHER,
                    col = 2,
                    row = 0,
                    styleOverride = CardStyleOverride(
                        surfaceStyle = SurfaceStyle.FRAMELESS,
                    ),
                ),
            ),
        )
        val cleared = GridLayoutReducer.clearAllCardVisualOverrides(spec)
        assertEquals(CardStyleOverride(customTitle = "My Clock"), cleared.tiles[0].styleOverride)
        assertNull(cleared.tiles[1].styleOverride)

        val applied = GridLayoutReducer.applyCardVisualStyleToAll(
            cleared,
            CardStyleOverride(
                surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                cornerRadiusDp = 24,
                customTitle = "Should Not Copy",
            ),
        )
        assertEquals(SurfaceStyle.FROSTED_GLASS, applied.tiles[0].styleOverride?.surfaceStyle)
        assertEquals("My Clock", applied.tiles[0].styleOverride?.customTitle)
        assertEquals(24, applied.tiles[1].styleOverride?.cornerRadiusDp)
        assertNull(applied.tiles[1].styleOverride?.customTitle)
    }

    @Test
    fun clearedVisualOverridesPreservesLayoutPreferences() {
        val layoutOnly = CardStyleOverride(
            textScale = TextScaleChoice.LARGE,
            meterStyle = MeterStyle.CIRCULAR_GAUGE,
            horizontalAlignment = HorizontalAlignChoice.CENTER,
        )
        assertFalse(layoutOnly.hasVisualOverrides())

        val mixed = layoutOnly.copy(
            surfaceStyle = SurfaceStyle.SOLID_CARD,
            borderWidthDp = 1f,
            backgroundAlpha = 0.85f,
            customTitle = "System",
        )
        assertTrue(mixed.hasVisualOverrides())

        val cleared = mixed.clearedVisualOverrides()
        assertEquals(TextScaleChoice.LARGE, cleared?.textScale)
        assertEquals(MeterStyle.CIRCULAR_GAUGE, cleared?.meterStyle)
        assertEquals(HorizontalAlignChoice.CENTER, cleared?.horizontalAlignment)
        assertEquals("System", cleared?.customTitle)
        assertNull(cleared?.surfaceStyle)
        assertNull(cleared?.borderWidthDp)
        assertNull(cleared?.backgroundAlpha)
    }

    @Test
    fun headerOverrideIsLayoutPreferenceAndPreservedByClearAndApplyAll() {
        val headerOnly = CardStyleOverride(showHeaderOverride = true)
        assertFalse(headerOnly.hasVisualOverrides())

        val hiddenHeader = CardStyleOverride(
            showHeaderOverride = false,
            surfaceStyle = SurfaceStyle.SOLID_CARD,
        )
        assertTrue(hiddenHeader.hasVisualOverrides())
        assertEquals(false, hiddenHeader.clearedVisualOverrides()?.showHeaderOverride)

        val spec = GridCanvasSpec(
            tiles = listOf(
                GridTileSpec(
                    id = "t1",
                    moduleType = WidgetModuleType.CLOCK,
                    col = 0,
                    row = 0,
                    styleOverride = CardStyleOverride(
                        showHeaderOverride = false,
                        customTitle = "Clock",
                        textScale = TextScaleChoice.LARGE,
                        meterStyle = MeterStyle.CIRCULAR_GAUGE,
                        horizontalAlignment = HorizontalAlignChoice.CENTER,
                    ),
                ),
            ),
        )
        val applied = GridLayoutReducer.applyCardVisualStyleToAll(
            spec,
            CardStyleOverride(
                surfaceStyle = SurfaceStyle.FROSTED_GLASS,
                showHeaderOverride = true,
                customTitle = "Ignored",
            ),
        )
        val result = applied.tiles.first().styleOverride
        assertEquals(SurfaceStyle.FROSTED_GLASS, result?.surfaceStyle)
        assertEquals(false, result?.showHeaderOverride)
        assertEquals("Clock", result?.customTitle)
        assertEquals(TextScaleChoice.LARGE, result?.textScale)
        assertEquals(MeterStyle.CIRCULAR_GAUGE, result?.meterStyle)
        assertEquals(HorizontalAlignChoice.CENTER, result?.horizontalAlignment)
    }
}
