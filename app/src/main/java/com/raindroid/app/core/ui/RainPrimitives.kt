package com.raindroid.app.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.LocalRainThemeTokens
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle

enum class StatusSeverity {
    INFO,
    WARNING,
    ERROR,
}

/**
 * Shared desktop/tablet pointer modifier supporting subtle hover highlighting and right-click context actions.
 */
fun Modifier.desktopInteractive(
    onSecondaryClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
): Modifier {
    var mod: Modifier = this
    if (onSecondaryClick != null) {
        mod = mod.pointerInput(onSecondaryClick) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                        onSecondaryClick()
                    }
                }
            }
        }
    }
    if (onClick != null) {
        mod = mod.clickable(onClick = onClick)
    }
    return mod
}

@Composable
fun RainCard(
    modifier: Modifier = Modifier,
    surfaceStyle: SurfaceStyle = SurfaceStyle.SOLID_CARD,
    cornerRadius: Dp = 18.dp,
    accentGlow: Boolean = false,
    onClick: (() -> Unit)? = null,
    onSecondaryClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalRainThemeTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val shape = RoundedCornerShape(cornerRadius)

    val containerColor = when (surfaceStyle) {
        SurfaceStyle.FRAMELESS -> Color.Transparent
        SurfaceStyle.FROSTED_GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = tokens.surfaceAlpha.coerceIn(0.42f, 0.84f))
        SurfaceStyle.SOLID_CARD, SurfaceStyle.IMAGE_BACKDROP -> MaterialTheme.colorScheme.surface
        SurfaceStyle.GRADIENT -> Color.Transparent
    }

    val borderColor = when {
        surfaceStyle == SurfaceStyle.FRAMELESS && !isHovered -> Color.Transparent
        accentGlow || isHovered -> MaterialTheme.colorScheme.primary.copy(alpha = if (isHovered) 0.85f else 0.65f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }

    val borderWidth = if (surfaceStyle == SurfaceStyle.FRAMELESS && !isHovered) 0.dp else 1.dp

    val baseMod = modifier
        .clip(shape)
        .hoverable(interactionSource)
        .let { m ->
            if (surfaceStyle == SurfaceStyle.GRADIENT) {
                m.background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ),
                )
            } else {
                m.background(containerColor)
            }
        }
        .let { m ->
            if (borderWidth > 0.dp) m.border(BorderStroke(borderWidth, borderColor), shape) else m
        }
        .desktopInteractive(onSecondaryClick = onSecondaryClick, onClick = onClick)

    Box(modifier = baseMod) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun RainSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onAction) {
                Text(text = actionLabel)
            }
        }
    }
}

@Composable
fun RainEmptyState(
    @DrawableRes iconRes: Int,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
) {
    RainCard(
        modifier = modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
        contentPadding = 24.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(12.dp)
                        .size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onPrimaryAction) {
                    Text(text = primaryActionLabel)
                }
            }
        }
    }
}

@Composable
fun RainStatusBanner(
    severity: StatusSeverity,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val accent = when (severity) {
        StatusSeverity.INFO -> MaterialTheme.colorScheme.primary
        StatusSeverity.WARNING -> Color(0xFFF59E0B)
        StatusSeverity.ERROR -> Color(0xFFEF4444)
    }
    val iconRes = when (severity) {
        StatusSeverity.INFO -> RainDroidIcons.Info
        StatusSeverity.WARNING, StatusSeverity.ERROR -> RainDroidIcons.Warning
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = onAction) {
                    Text(text = actionLabel, color = accent)
                }
            }
        }
    }
}
