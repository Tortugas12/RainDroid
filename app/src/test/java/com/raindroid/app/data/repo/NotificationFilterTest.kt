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

    @Test
    fun groupByAppGroupsCountsAndSortsNewestFirst() {
        val items = listOf(
            NotificationSummaryItem("k1", "com.chat.app", "Chat", "Alex", "First", 100L),
            NotificationSummaryItem("k2", "com.mail.app", "Mail", "Invoice", "Receipt", 250L),
            NotificationSummaryItem("k3", "com.chat.app", "Chat", "Sam", "Newest chat", 400L),
            NotificationSummaryItem("k4", "com.chat.app", "Chat", "Taylor", "Middle", 200L, isClearable = false),
        )
        val groups = NotificationFilterEngine.groupByApp(items)
        assertEquals(listOf("com.chat.app", "com.mail.app"), groups.map { it.packageName })
        assertEquals(3, groups.first().count)
        assertEquals("k3", groups.first().latestItem.key)
        assertEquals(listOf("k3", "k1"), groups.first().clearableKeys)
        assertTrue(groups.first().hasClearable)
        assertEquals(1, groups[1].count)
    }

    @Test
    fun formatBadgeCountCapsAt99Plus() {
        assertEquals("0", NotificationFilterEngine.formatBadgeCount(0))
        assertEquals("1", NotificationFilterEngine.formatBadgeCount(1))
        assertEquals("99", NotificationFilterEngine.formatBadgeCount(99))
        assertEquals("99+", NotificationFilterEngine.formatBadgeCount(100))
        assertEquals("99+", NotificationFilterEngine.formatBadgeCount(240))
    }

    @Test
    fun applyAndGroupByAppOrderByShadeRankAscendingThenPostTimeDescending() {
        val rankedItems = listOf(
            NotificationSummaryItem("k_low", "com.low.app", "Low", "Newer Low", "Body", 900L, shadeRank = 5),
            NotificationSummaryItem("k_high", "com.high.app", "High", "Older High", "Body", 100L, shadeRank = 1),
            NotificationSummaryItem("k_mid", "com.mid.app", "Mid", "Mid", "Body", 500L, shadeRank = 3),
        )
        val filtered = NotificationFilterEngine.apply(
            rawItems = rankedItems,
            privacyMode = false,
            filterMode = NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED,
            filterPackages = emptySet(),
        )
        assertEquals(listOf("com.high.app", "com.mid.app", "com.low.app"), filtered.map { it.packageName })

        val groups = NotificationFilterEngine.groupByApp(filtered)
        assertEquals(listOf("com.high.app", "com.mid.app", "com.low.app"), groups.map { it.packageName })
    }

    @Test
    fun autoCancelFlagPreservedThroughFilterAndGroup() {
        val items = listOf(
            NotificationSummaryItem("k_auto", "com.chat.app", "Chat", "Alex", "Hi", 200L, isAutoCancel = true),
            NotificationSummaryItem("k_keep", "com.mail.app", "Mail", "Receipt", "PDF", 100L, isAutoCancel = false),
        )
        val filtered = NotificationFilterEngine.apply(
            rawItems = items,
            privacyMode = true,
            filterMode = NotificationFilterMode.ALLOW_ALL_EXCEPT_BLOCKED,
            filterPackages = emptySet(),
        )
        assertTrue(filtered.first { it.key == "k_auto" }.isAutoCancel)
        assertTrue(!filtered.first { it.key == "k_keep" }.isAutoCancel)

        val groups = NotificationFilterEngine.groupByApp(filtered)
        assertTrue(groups.first { it.packageName == "com.chat.app" }.latestItem.isAutoCancel)
        assertTrue(!groups.first { it.packageName == "com.mail.app" }.latestItem.isAutoCancel)
    }
}
