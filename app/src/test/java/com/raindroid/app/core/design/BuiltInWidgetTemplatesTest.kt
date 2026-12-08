package com.raindroid.app.core.design

import com.raindroid.app.widget.WidgetModuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInWidgetTemplatesTest {

    @Test
    fun shipsSevenPreMadeWidgetTemplatesWithValidLayouts() {
        assertEquals(7, BuiltInWidgetTemplates.all.size)
        val ids = BuiltInWidgetTemplates.all.map { it.designId }.toSet()
        assertEquals(7, ids.size)
        BuiltInWidgetTemplates.all.forEach { tpl ->
            assertNotNull(BuiltInWidgetTemplates.byId(tpl.designId))
            assertTrue("Template ${tpl.name} must contain tiles", tpl.canvasSpec.tiles.isNotEmpty())
        }
    }

    @Test
    fun exposesSixteenBuiltInCardsAndHumanReadableEnumLabels() {
        assertEquals(16, WidgetModuleType.entries.size)
        SurfaceStyle.entries.forEach { assertFalse(it.displayName.contains("_")) }
        MeterStyle.entries.forEach { assertFalse(it.displayName.contains("_")) }
        FontFamilyChoice.entries.forEach { assertFalse(it.displayName.contains("_")) }
        TextScaleChoice.entries.forEach { assertFalse(it.displayName.contains("_")) }
        HorizontalAlignChoice.entries.forEach { assertFalse(it.displayName.contains("_")) }
        DensityChoice.entries.forEach { assertFalse(it.displayName.contains("_")) }
        ThemePresetId.entries.forEach { assertFalse(it.displayName.contains("_")) }
    }
}
