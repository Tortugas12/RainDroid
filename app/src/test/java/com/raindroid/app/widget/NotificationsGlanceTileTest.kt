package com.raindroid.app.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.widget.modules.NotificationsGlanceTile
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationsGlanceTileTest {

    private val appearance = ColorMath.resolveCardAppearance(
        tokens = BuiltInSkinPacks.resolveTokens(ThemePresetId.ONE_UI_GLASS, isSystemDark = true),
        containerStyle = SurfaceStyle.FROSTED_GLASS,
        override = null,
    )

    @Test
    fun rendersGroupedBadgeCountsWithoutBusyMessageText() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(240.dp, 110.dp))
        val items = listOf(
            NotificationSummaryItem("k1", "com.chat.app", "Chat", "Alex", "Busy message 1", 300L),
            NotificationSummaryItem("k2", "com.chat.app", "Chat", "Sam", "Busy message 2", 200L),
            NotificationSummaryItem("k3", "com.mail.app", "Mail", "Invoice", "Receipt", 100L),
        )
        provideComposable {
            NotificationsGlanceTile(
                appearance = appearance,
                notifications = items,
                listenerConnected = true,
                appWidgetId = 0,
                tileId = "notif_1",
                sizeClass = TileSizeClass.fromDimensions(240f, 110f),
            )
        }
        onNode(hasText("2")).assertExists()
        onNode(hasText("1")).assertExists()
        onNode(hasText("Busy message 1")).assertDoesNotExist()
    }

    @Test
    fun rendersOverflowBadgeWhenMoreAppsThanGridCapacity() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(120.dp, 72.dp))
        val items = (1..8).map { idx ->
            NotificationSummaryItem("k$idx", "com.app.$idx", "App $idx", "Title $idx", "Body $idx", idx * 100L)
        }
        provideComposable {
            NotificationsGlanceTile(
                appearance = appearance,
                notifications = items,
                listenerConnected = true,
                appWidgetId = 0,
                tileId = "notif_2",
                sizeClass = TileSizeClass.fromDimensions(120f, 72f),
            )
        }
        val grid = TileSizeClass.fromDimensions(120f, 72f).metrics().computeAutoNotificationGrid()
        val expectedOverflow = items.size - (grid.capacity - 1).coerceAtLeast(1)
        assertTrue(expectedOverflow > 0)
        onNode(hasText("+$expectedOverflow")).assertExists()
    }

    @Test
    fun autoNotificationGridScalesWithTileDimensions() {
        val compact = TileSizeClass.fromDimensions(120f, 68f).metrics().computeAutoNotificationGrid()
        val wide = TileSizeClass.fromDimensions(320f, 140f).metrics().computeAutoNotificationGrid()
        assertTrue(compact.capacity >= 1)
        assertTrue(wide.capacity > compact.capacity)
    }
}
