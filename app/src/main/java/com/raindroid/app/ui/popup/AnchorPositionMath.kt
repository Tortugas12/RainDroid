package com.raindroid.app.ui.popup

data class AnchoredPopupPlacement(
    val offsetX: Int,
    val offsetY: Int,
    val maxHeightPx: Int,
)

/**
 * Pure anchor-clamping geometry for DeckPopupActivity.
 * Ensures the floating Smart Folder overlay opens near the tapped home-screen widget bounds,
 * respects safe viewport margins, caps height at 72% of container height, and never clips off-screen.
 */
object AnchorPositionMath {
    const val MAX_HEIGHT_RATIO = 0.72f

    fun calculateAnchoredPopupOffset(
        containerWidthPx: Int,
        containerHeightPx: Int,
        popupWidthPx: Int,
        popupHeightPx: Int,
        anchorCenterXPx: Int?,
        anchorCenterYPx: Int?,
        marginPx: Int,
    ): AnchoredPopupPlacement {
        val safeW = containerWidthPx.coerceAtLeast(1)
        val safeH = containerHeightPx.coerceAtLeast(1)
        val safeMargin = marginPx.coerceIn(0, minOf(safeW, safeH) / 4)
        val maxHeightPx = ((safeH * MAX_HEIGHT_RATIO).toInt()).coerceAtLeast(1)
        val clampedPopupHeight = popupHeightPx.coerceIn(1, maxHeightPx)
        val clampedPopupWidth = popupWidthPx.coerceIn(1, (safeW - safeMargin * 2).coerceAtLeast(1))

        val desiredX = if (anchorCenterXPx != null) {
            anchorCenterXPx - clampedPopupWidth / 2
        } else {
            (safeW - clampedPopupWidth) / 2
        }

        val desiredY = if (anchorCenterYPx != null) {
            anchorCenterYPx - clampedPopupHeight / 2
        } else {
            (safeH - clampedPopupHeight) / 2
        }

        val maxX = (safeW - clampedPopupWidth - safeMargin).coerceAtLeast(safeMargin)
        val maxY = (safeH - clampedPopupHeight - safeMargin).coerceAtLeast(safeMargin)

        return AnchoredPopupPlacement(
            offsetX = desiredX.coerceIn(safeMargin, maxX),
            offsetY = desiredY.coerceIn(safeMargin, maxY),
            maxHeightPx = maxHeightPx,
        )
    }
}
