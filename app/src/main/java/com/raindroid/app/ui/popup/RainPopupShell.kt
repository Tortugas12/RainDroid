package com.raindroid.app.ui.popup

import android.app.Activity
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.di.AppContainer

object RainPopupTokens {
    val ScrimColor: Color = Color.Black.copy(alpha = 0.36f)
    val CornerRadius: Dp = 24.dp
    val ShadowElevation: Dp = 20.dp
    const val SurfaceAlpha: Float = 0.95f
    const val BorderAlpha: Float = 0.55f
}

fun ComponentActivity.disableOsPopupTransition(isClose: Boolean = false) {
    if (Build.VERSION.SDK_INT >= 34) {
        val type = if (isClose) Activity.OVERRIDE_TRANSITION_CLOSE else Activity.OVERRIDE_TRANSITION_OPEN
        overrideActivityTransition(type, 0, 0)
    } else {
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}

fun resolvePopupCardTheme(
    container: AppContainer,
    tileId: String,
    isSystemDark: Boolean,
): Pair<ThemeTokens, ResolvedCardAppearance?> {
    val cfg = container.widgetConfigRepository.getCachedDashboardConfig()
        ?: return BuiltInSkinPacks.resolveTokens(ThemePresetId.FOLLOW_SYSTEM, isSystemDark) to null
    val artColors = container.liveMediaArtworkCache.currentColors()
    val effectiveTokens = when (cfg.themeTokens.presetId) {
        ThemePresetId.FOLLOW_SYSTEM,
        ThemePresetId.ALBUM_ADAPTIVE,
        -> BuiltInSkinPacks.resolveTokens(
            presetId = cfg.themeTokens.presetId,
            isSystemDark = isSystemDark,
            customTokens = cfg.themeTokens,
            albumAccentHex = artColors?.accentHex,
            albumSurfaceHex = artColors?.dominantHex,
        )
        else -> cfg.themeTokens
    }
    val tile = if (tileId.isNotBlank()) cfg.canvasSpec.tiles.firstOrNull { it.id == tileId } else null
    val appearance = ColorMath.resolveCardAppearance(
        tokens = effectiveTokens,
        containerStyle = cfg.containerSurfaceStyle,
        override = tile?.styleOverride,
    )
    return effectiveTokens to appearance
}

@Composable
fun RainPopupShell(
    title: String,
    @DrawableRes iconRes: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    anchorX: Int? = null,
    anchorY: Int? = null,
    maxPopupWidth: Dp = 440.dp,
    cardAppearance: ResolvedCardAppearance? = null,
    headerActions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val popScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.95f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "popupScale",
    )
    val popAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "popupAlpha",
    )

    val surfaceColor = if (cardAppearance != null) {
        if (cardAppearance.surfaceStyle == SurfaceStyle.FRAMELESS) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
        } else {
            val rawAlpha = ((cardAppearance.backgroundArgb ushr 24) and 0xFF) / 255f
            Color(ColorMath.withAlpha(cardAppearance.backgroundArgb, maxOf(rawAlpha, 0.90f)))
        }
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = RainPopupTokens.SurfaceAlpha)
    }
    val surfaceContentColor = if (cardAppearance != null && cardAppearance.surfaceStyle != SurfaceStyle.FRAMELESS) {
        Color(cardAppearance.onSurfaceArgb)
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val cornerRadius = cardAppearance?.cornerRadiusDp?.coerceIn(8, 28)?.dp ?: RainPopupTokens.CornerRadius
    val borderStroke = if (cardAppearance != null) {
        if (cardAppearance.borderWidthDp > 0f && cardAppearance.borderArgb != 0) {
            val rimArgb = ColorMath.blendArgb(cardAppearance.borderArgb, 0xFFFFFFFF.toInt(), 0.24f)
            BorderStroke(1.dp, Color(ColorMath.withAlpha(rimArgb, 0.48f)))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        }
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = RainPopupTokens.BorderAlpha))
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
            .background(RainPopupTokens.ScrimColor)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.roundToPx() }
        val containerH = with(density) { maxHeight.roundToPx() }
        val popupWidthPx = with(density) { (maxWidth.coerceAtMost(maxPopupWidth) - 24.dp).coerceAtLeast(260.dp).roundToPx() }
        val estHeightPx = (containerH * 0.70f).toInt()
        val marginPx = with(density) { 16.dp.roundToPx() }

        val placement = AnchorPositionMath.calculateAnchoredPopupOffset(
            containerWidthPx = containerW,
            containerHeightPx = containerH,
            popupWidthPx = popupWidthPx,
            popupHeightPx = estHeightPx,
            anchorCenterXPx = anchorX,
            anchorCenterYPx = anchorY,
            marginPx = marginPx,
        )

        Surface(
            modifier = Modifier
                .offset { IntOffset(placement.offsetX, placement.offsetY) }
                .width(with(density) { popupWidthPx.toDp() })
                .heightIn(max = with(density) { placement.maxHeightPx.toDp() })
                .graphicsLayer {
                    scaleX = popScale
                    scaleY = popScale
                    alpha = popAlpha
                }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(cornerRadius),
            color = surfaceColor,
            contentColor = surfaceContentColor,
            border = borderStroke,
            shadowElevation = RainPopupTokens.ShadowElevation,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = iconTint.copy(alpha = 0.16f),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    headerActions()
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable(onClick = onDismiss),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(RainDroidIcons.Close),
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                content()
            }
        }
    }
}
