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
import androidx.glance.action.clickable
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
import com.raindroid.app.widget.TriggerWebhookActionCallback
import com.raindroid.app.widget.WebhookTileConfig
import com.raindroid.app.widget.WidgetActionKeys

@Composable
fun WebhookGlanceTile(
    appearance: ResolvedCardAppearance,
    tileId: String,
    appWidgetId: Int,
    config: WebhookTileConfig,
    modifier: GlanceModifier = GlanceModifier,
) {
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

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = config.label.ifBlank { "Webhook" },
        iconRes = RainDroidIcons.Webhook,
        modifier = modifier.clickable(
            actionRunCallback<TriggerWebhookActionCallback>(
                actionParametersOf(
                    WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                    WidgetActionKeys.TILE_ID to tileId,
                ),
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
                        .size(28.dp)
                        .cornerRadius(8.dp)
                        .background(Color(ColorMath.withAlpha(statusColorArgb, 0.20f))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Webhook),
                        contentDescription = config.label,
                        colorFilter = ColorFilter.tint(statusColorArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(16.dp),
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
                        fontSize = (13f * appearance.textScale.multiplier).sp,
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
                            fontSize = (10f * appearance.textScale.multiplier).sp,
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
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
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
