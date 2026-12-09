package com.raindroid.app.widget.modules

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.TriggerWebhookActionCallback
import com.raindroid.app.widget.WebhookTileConfig
import com.raindroid.app.widget.WidgetActionKeys

@Composable
fun WebhookGlanceTile(
    appearance: ResolvedCardAppearance,
    tileId: String,
    appWidgetId: Int,
    config: WebhookTileConfig,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val badgeDp = metrics.scaledDp(30f, 24f, 42f)
    val badgeIconDp = (badgeDp * 0.56f).dp
    val titleSp = metrics.scaledSp(13.5f, 11f, 17f, appearance.textScale.multiplier)
    val statusSp = metrics.scaledSp(10.5f, 9f, 13f, appearance.textScale.multiplier)
    val methodSp = metrics.scaledSp(9.5f, 8.5f, 11.5f)
    val isHealthy = config.lastStatusCode in 200..299
    val isError = config.lastCheckedEpochMs > 0L && !isHealthy
    val statusColorArgb = when {
        isHealthy -> 0xFF10B981.toInt()
        isError -> 0xFFEF4444.toInt()
        else -> appearance.accentArgb
    }
    val ageLabel = formatWebhookAge(config.lastCheckedEpochMs)
    val statusText = when {
        config.url.isBlank() -> "Tap Edit to set URL"
        config.lastCheckedEpochMs > 0L -> "${config.lastStatusLabel} · $ageLabel"
        else -> "${config.httpMethod} · Tap to run"
    }
    val hostPreview = if (metrics.isTallHeight && config.url.isNotBlank()) {
        runCatching { java.net.URI(config.url).host }.getOrNull().orEmpty()
    } else {
        ""
    }

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = config.label.ifBlank { "Webhook" },
        iconRes = RainDroidIcons.Webhook,
        modifier = modifier,
        onClick = actionRunCallback<TriggerWebhookActionCallback>(
            actionParametersOf(
                WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                WidgetActionKeys.TILE_ID to tileId,
            ),
        ),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (appearance.showIcons) {
                Box(
                    modifier = GlanceModifier
                        .size(badgeDp.dp)
                        .cornerRadius(8.dp)
                        .background(Color(ColorMath.withAlpha(statusColorArgb, 0.20f))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Webhook),
                        contentDescription = config.label,
                        colorFilter = ColorFilter.tint(statusColorArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(badgeIconDp),
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = config.label.ifBlank { "Server Action" },
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                        fontSize = titleSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = GlanceModifier
                            .size(6.dp)
                            .cornerRadius(3.dp)
                            .background(Color(statusColorArgb)),
                    ) {}
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    Text(
                        text = statusText,
                        maxLines = 1,
                        style = TextStyle(
                            color = appearance.mutedTextArgb.toGlanceColorProvider(),
                            fontSize = statusSp.sp,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
            Text(
                text = config.httpMethod.uppercase().take(4),
                maxLines = 1,
                modifier = GlanceModifier
                    .cornerRadius(6.dp)
                    .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.18f)))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                style = TextStyle(
                    color = appearance.accentArgb.toGlanceColorProvider(),
                    fontSize = methodSp.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        if (hostPreview.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = hostPreview,
                maxLines = 1,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = metrics.scaledSp(10f, 8.5f, 12f).sp,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
        }
    }
}

private fun formatWebhookAge(epochMs: Long): String {
    if (epochMs <= 0L) return "Ready"
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        else -> "${diffSec / 3600L}h ago"
    }
}
