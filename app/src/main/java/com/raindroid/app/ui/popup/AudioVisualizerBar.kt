package com.raindroid.app.ui.popup

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Smooth 60 fps Compose Canvas 16-bar harmonic audio spectrum visualizer.
 * Animates with overlapping harmonic wave phases while [isPlaying] is true and smoothly
 * collapses down to a calm flat rest line (3.dp height) when paused.
 */
@Composable
fun AudioVisualizerBar(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    barCount: Int = 16,
) {
    val activeEnvelope by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "visualizer_envelope",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "visualizer_phase")
    val phaseA by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phaseA",
    )
    val phaseB by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 830, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phaseB",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp),
    ) {
        val count = barCount.coerceAtLeast(4)
        val gapPx = 4.dp.toPx()
        val totalGaps = gapPx * (count - 1)
        val barWidth = ((size.width - totalGaps) / count).coerceAtLeast(2.dp.toPx())
        val restHeightPx = 3.dp.toPx()
        val maxHeightPx = size.height
        val cornerPx = (barWidth / 2f).coerceAtMost(3.dp.toPx())

        val brush = Brush.horizontalGradient(
            colors = listOf(primaryColor, secondaryColor),
        )

        for (i in 0 until count) {
            val normX = i.toFloat() / (count - 1).coerceAtLeast(1)
            // Center-weighted bell curve with multi-harmonic wave modulation
            val bell = 0.45f + 0.55f * sin(normX * PI).toFloat()
            val wave1 = abs(sin(phaseA + i * 0.58f))
            val wave2 = abs(sin(phaseB - i * 0.92f))
            val harmonic = ((wave1 * 0.62f + wave2 * 0.38f) * bell).coerceIn(0.12f, 1f)

            val targetBarHeight = restHeightPx + (maxHeightPx - restHeightPx) * harmonic * activeEnvelope
            val left = i * (barWidth + gapPx)
            val top = (size.height - targetBarHeight) / 2f

            drawRoundRect(
                brush = brush,
                topLeft = Offset(left, top),
                size = Size(barWidth, targetBarHeight),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                alpha = 0.45f + 0.55f * activeEnvelope,
            )
        }
    }
}
