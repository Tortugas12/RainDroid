package com.raindroid.app.data.repo

import com.raindroid.app.data.prefs.NotificationFilterMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {

    private val sample = listOf(
        NotificationSummaryItem("k1", "com.chat.app", "Chat", "Alex", "Are we still on for 5pm?", 300L),
        NotificationSummaryItem("k2", "com.mail.app", "Mail", "Invoice", "Receipt attached", 200L),
        NotificationSummaryItem("k3", "com.game.app", "Game", "Energy full", "Come play!", 400L),
    )

    @Test
    fun blockModeExcludesBlockedPackages() {
        val result = NotificationFilterEngine.apply(
            rawItems = sample,
            privacyMode = false,
            filterMode = NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED,
            filterPackages = setOf("com.game.app"),
        )
        assertEquals(listOf("com.chat.app", "com.mail.app"), result.map { it.packageName })
    }

    @Test
    fun allowModeIncludesOnlySelectedPackages() {
        val result = NotificationFilterEngine.apply(
            rawItems = sample,
            privacyMode = false,
            filterMode = NotificationFilterMode.ONLY_ALLOWED,
            filterPackages = setOf("com.mail.app"),
        )
        assertEquals(listOf("com.mail.app"), result.map { it.packageName })
    }

    @Test
    fun privacyModeRedactsTitleAndPreview() {
        val result = NotificationFilterEngine.apply(
            rawItems = sample,
            privacyMode = true,
            filterMode = NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED,
            filterPackages = emptySet(),
        )
        assertTrue(result.all { it.isRedacted })
        assertTrue(result.none { it.preview.contains("5pm") || it.preview.contains("Receipt") })
        assertEquals("Game", result.first().title)
    }
}
