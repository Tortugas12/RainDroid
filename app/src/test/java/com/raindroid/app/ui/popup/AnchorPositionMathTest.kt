package com.raindroid.app.ui.popup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnchorPositionMathTest {

    @Test
    fun clampsTopLeftAnchorInsideMargins() {
        val placement = AnchorPositionMath.calculateAnchoredPopupOffset(
            containerWidthPx = 1080,
            containerHeightPx = 2400,
            popupWidthPx = 600,
            popupHeightPx = 900,
            anchorCenterXPx = 50,
            anchorCenterYPx = 40,
            marginPx = 32,
        )
        assertEquals(32, placement.offsetX)
        assertEquals(32, placement.offsetY)
        assertEquals((2400 * 0.72f).toInt(), placement.maxHeightPx)
    }

    @Test
    fun clampsBottomRightAnchorInsideContainer() {
        val placement = AnchorPositionMath.calculateAnchoredPopupOffset(
            containerWidthPx = 1080,
            containerHeightPx = 2000,
            popupWidthPx = 500,
            popupHeightPx = 800,
            anchorCenterXPx = 1060,
            anchorCenterYPx = 1980,
            marginPx = 24,
        )
        assertEquals(1080 - 500 - 24, placement.offsetX)
        assertEquals(2000 - 800 - 24, placement.offsetY)
    }

    @Test
    fun centersPopupWhenAnchorIsNullAndCapsHeightAt72Percent() {
        val placement = AnchorPositionMath.calculateAnchoredPopupOffset(
            containerWidthPx = 1200,
            containerHeightPx = 1000,
            popupWidthPx = 400,
            popupHeightPx = 950,
            anchorCenterXPx = null,
            anchorCenterYPx = null,
            marginPx = 20,
        )
        assertEquals(720, placement.maxHeightPx)
        assertEquals(400, placement.offsetX)
        assertTrue(placement.offsetY >= 20)
        assertTrue(placement.offsetY + 720 <= 1000 - 20)
    }
}
