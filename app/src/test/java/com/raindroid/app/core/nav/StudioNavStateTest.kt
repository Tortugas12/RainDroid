package com.raindroid.app.core.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioNavStateTest {

    @Test
    fun enforcesThreeStudioDestinationsAndFiveSettingsDomains() {
        assertEquals(3, StudioDestination.entries.size)
        assertEquals(5, SettingsCategory.entries.size)
    }

    @Test
    fun phoneBackNavigationPopsSettingsSubscreenBeforeRoot() {
        val initial = StudioNavState()
        val opened = initial.openSettingsCategory(SettingsCategory.MEDIA_AUDIO)
        assertEquals(StudioDestination.SETTINGS, opened.destination)
        assertEquals(SettingsCategory.MEDIA_AUDIO, opened.selectedSettingsCategory)

        val (afterBack, consumed) = opened.navigateBackOnPhone()
        assertTrue(consumed)
        assertNull(afterBack.selectedSettingsCategory)

        val (_, secondConsumed) = afterBack.navigateBackOnPhone()
        assertFalse(secondConsumed)
    }
}
