package com.raindroid.app.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInSkinPacksTest {

    @Test
    fun shipsSixDistinctiveStarterSkinPacks() {
        assertEquals(6, BuiltInSkinPacks.all.size)
        val ids = BuiltInSkinPacks.all.map { it.id }.toSet()
        assertEquals(6, ids.size)
        BuiltInSkinPacks.all.forEach { pack ->
            assertTrue("Pack ${pack.name} must include sample tiles", pack.sampleCanvasSpec.tiles.isNotEmpty())
            assertNotNull(BuiltInSkinPacks.byId(pack.id))
        }
    }

    @Test
    fun oneUiGlassResolvesWithSpecularRimAndPillCorners() {
        val pack = BuiltInSkinPacks.oneUiGlass
        val resolved = BuiltInSkinPacks.resolveTokens(ThemePresetId.ONE_UI_GLASS, isSystemDark = true)
        assertEquals(pack.themeTokens, resolved)
        assertEquals(1f, resolved.borderWidthDp, 0.001f)
        assertEquals(0.50f, resolved.surfaceAlpha, 0.001f)
        assertEquals(24, resolved.cornerRadiusDp)
    }

    @Test
    fun obsidianHudUsesFramelessSurfaceAndCircularGauge() {
        val pack = BuiltInSkinPacks.obsidianHud
        assertEquals(SurfaceStyle.FRAMELESS, pack.containerSurfaceStyle)
        assertEquals(MeterStyle.CIRCULAR_GAUGE, pack.themeTokens.meterStyle)
        assertEquals(0f, pack.themeTokens.surfaceAlpha, 0.001f)
    }

    @Test
    fun cyberTelemetryUsesMonospaceAndSegmentedPill() {
        val pack = BuiltInSkinPacks.cyberTelemetry
        assertEquals(FontFamilyChoice.MONO, pack.themeTokens.fontFamily)
        assertEquals(MeterStyle.SEGMENTED_PILL, pack.themeTokens.meterStyle)
        assertEquals("#000000", pack.themeTokens.backgroundHex)
    }

    @Test
    fun albumAdaptiveGuaranteesReadableContrast() {
        val tokens = BuiltInSkinPacks.resolveTokens(
            presetId = ThemePresetId.ALBUM_ADAPTIVE,
            isSystemDark = true,
            albumAccentHex = "#F97316",
            albumSurfaceHex = "#F8FAFC",
        )
        val surface = ColorMath.parseHex(tokens.surfaceHex)
        val ink = ColorMath.parseHex(tokens.onSurfaceHex)
        assertTrue(ColorMath.contrastRatio(ink, surface) >= 4.5)
    }
}
