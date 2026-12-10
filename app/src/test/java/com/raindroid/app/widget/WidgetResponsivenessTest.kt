package com.raindroid.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetResponsivenessTest {

    @Test
    fun selectMediaRefreshTargetIds_refreshesAllPlacedWidgetsWhenCanonicalDashboardHasMedia() {
        val placed = listOf(14, 42)
        val mediaConfigs = setOf(WidgetConfigRepository.DASHBOARD_WIDGET_ID)

        val selected = WidgetSyncCoordinator.selectMediaRefreshTargetIds(
            placedWidgetIds = placed,
            mediaConfigWidgetIds = mediaConfigs,
        )

        assertEquals(setOf(14, 42), selected)
    }

    @Test
    fun selectMediaRefreshTargetIds_respectsLegacyPerIdFilteringWhenCanonicalIdAbsent() {
        val placed = listOf(14, 42, 99)
        val mediaConfigs = setOf(42)

        val selected = WidgetSyncCoordinator.selectMediaRefreshTargetIds(
            placedWidgetIds = placed,
            mediaConfigWidgetIds = mediaConfigs,
        )

        assertEquals(setOf(42), selected)
    }

    @Test
    fun resolveEffectiveWidgetSize_expandsInPortraitAndUsesLandscapeBoundsInLandscape() {
        val (portraitW, portraitH) = resolveEffectiveWidgetSize(
            localWidthDp = 310f,
            localHeightDp = 280f,
            minWidthOptionDp = 340,
            maxWidthOptionDp = 480,
            minHeightOptionDp = 220,
            maxHeightOptionDp = 440,
            isLandscape = false,
        )
        assertEquals(340f, portraitW, 0.01f)
        assertEquals(440f, portraitH, 0.01f)

        val (landscapeW, landscapeH) = resolveEffectiveWidgetSize(
            localWidthDp = 380f,
            localHeightDp = 200f,
            minWidthOptionDp = 340,
            maxWidthOptionDp = 520,
            minHeightOptionDp = 240,
            maxHeightOptionDp = 440,
            isLandscape = true,
        )
        assertEquals(520f, landscapeW, 0.01f)
        assertEquals(240f, landscapeH, 0.01f)
    }

    @Test
    fun tileMetrics_continuousScalingIsMonotonicWithValidBounds() {
        val compact = TileSizeClass.fromDimensions(140f, 64f).metrics()
        val standard = TileSizeClass.fromDimensions(220f, 110f).metrics()
        val large = TileSizeClass.fromDimensions(360f, 180f).metrics()

        assertTrue(compact.scaleFactor <= standard.scaleFactor)
        assertTrue(standard.scaleFactor <= large.scaleFactor)

        val spCompact = compact.scaledSp(14f, 11f, 20f)
        val spStandard = standard.scaledSp(14f, 11f, 20f)
        val spLarge = large.scaledSp(14f, 11f, 20f)
        assertTrue(spCompact in 11f..20f)
        assertTrue(spCompact <= spStandard && spStandard <= spLarge)

        val dpCompact = compact.scaledDp(40f, 28f, 64f)
        val dpStandard = standard.scaledDp(40f, 28f, 64f)
        val dpLarge = large.scaledDp(40f, 28f, 64f)
        assertTrue(dpCompact in 28f..64f)
        assertTrue(dpCompact <= dpStandard && dpStandard <= dpLarge)

        val dockCompact = compact.fitDockTileSizeDp(slotCount = 3, showLabels = false)
        val dockStandard = standard.fitDockTileSizeDp(slotCount = 3, showLabels = false)
        val dockLarge = large.fitDockTileSizeDp(slotCount = 3, showLabels = false)
        assertTrue(dockCompact in 40f..68f)
        assertTrue(dockCompact <= dockStandard && dockStandard <= dockLarge)

        val daysCompact = compact.fitForecastDays(maxAvailable = 7)
        val daysStandard = standard.fitForecastDays(maxAvailable = 7)
        val daysLarge = large.fitForecastDays(maxAvailable = 7)
        assertTrue(daysCompact in 3..5)
        assertTrue(daysCompact <= daysStandard && daysStandard <= daysLarge)
        assertEquals(0, large.fitForecastDays(maxAvailable = 0))
    }

    @Test
    fun computeAutoDockGridAdaptsColsAndRowsToCardSize() {
        val wide4x1 = TileSizeClass.fromDimensions(320f, 84f).metrics().computeAutoDockGrid(showLabels = false)
        assertEquals(1, wide4x1.rows)
        assertTrue(wide4x1.cols >= 3)

        val square2x2 = TileSizeClass.fromDimensions(180f, 160f).metrics().computeAutoDockGrid(showLabels = false)
        assertTrue(square2x2.cols >= 2)
        assertTrue(square2x2.rows >= 2)

        val tall3x3 = TileSizeClass.fromDimensions(260f, 240f).metrics().computeAutoDockGrid(showLabels = true)
        assertTrue(tall3x3.rows >= 2)
        assertEquals(tall3x3.cols * tall3x3.rows, tall3x3.capacity)
    }

    @Test
    fun dockAndNotificationGridsHonorColumnsOverrideAndMatchTileSize() {
        val metrics = TileSizeClass.fromDimensions(240f, 180f).metrics()
        val dockGrid = metrics.computeAutoDockGrid(showLabels = false, columnsOverride = 3)
        val notifGrid = metrics.computeAutoNotificationGrid(columnsOverride = 3)

        assertEquals(3, dockGrid.cols)
        assertEquals(3, notifGrid.cols)
        assertEquals(2, metrics.computeAutoDockGrid(showLabels = false, columnsOverride = 1).cols)
        assertEquals(6, metrics.computeAutoNotificationGrid(columnsOverride = 9).cols)

        val sameAvailNotif = TileMetrics(
            slotWidthDp = metrics.slotWidthDp,
            slotHeightDp = metrics.slotHeightDp,
            innerWidthDp = metrics.innerWidthDp - dockGrid.pillWidthDp - 6f - 14f,
            innerHeightDp = metrics.innerHeightDp - 14f,
            scaleFactor = metrics.scaleFactor,
        ).computeAutoNotificationGrid(columnsOverride = 3)
        assertEquals(dockGrid.tileSizeDp, sameAvailNotif.slotSizeDp, 0.01f)
    }
}
