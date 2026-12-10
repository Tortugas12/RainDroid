package com.raindroid.app.widget.modules

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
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
import com.raindroid.app.data.repo.NotificationAppGroup
import com.raindroid.app.data.repo.NotificationFilterEngine
import com.raindroid.app.data.repo.NotificationSummaryItem
import com.raindroid.app.widget.NotificationsTileConfig
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType

@Composable
fun NotificationsGlanceTile(
    appearance: ResolvedCardAppearance,
    notifications: List<NotificationSummaryItem>,
    listenerConnected: Boolean,
    appWidgetId: Int,
    tileId: String,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    notificationsConfig: NotificationsTileConfig = NotificationsTileConfig(),
    appIcons: Map<String, Bitmap> = emptyMap(),
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val groups = NotificationFilterEngine.groupByApp(notifications)
    val grid = metrics.computeAutoNotificationGrid(notificationsConfig.columnsOverride)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = "Notifications",
        iconRes = RainDroidIcons.Notifications,
        verticalAlignment = Alignment.Top,
        modifier = modifier.clickable(
            WidgetDirectIntents.openCardDetail(
                appContext = appContext,
                moduleType = WidgetModuleType.NOTIFICATIONS,
                appWidgetId = appWidgetId,
                tileId = tileId,
            ),
        ),
    ) {
        if (!listenerConnected) {
            NotificationStatusRow(
                appearance = appearance,
                title = "Enable Notification Access",
                hint = if (sizeClass.isCompactHeight) null else "Tap to enable",
            )
            return@RainGlanceTileContainer
        }

        if (groups.isEmpty()) {
            NotificationStatusRow(
                appearance = appearance,
                title = "All caught up",
                hint = null,
            )
            return@RainGlanceTileContainer
        }

        val capacity = grid.capacity.coerceAtLeast(1)
        val hasOverflow = groups.size > capacity
        val visibleGroups = if (hasOverflow) {
            groups.take((capacity - 1).coerceAtLeast(1))
        } else {
            groups
        }
        val overflowCount = (groups.size - visibleGroups.size).coerceAtLeast(0)
        val badgeTextArgb = ColorMath.ensureReadableText(0xFFFFFFFF.toInt(), appearance.accentArgb, minContrast = 4.5)

        val slots: List<NotificationBadgeSlot> = buildList {
            visibleGroups.forEach { add(NotificationBadgeSlot.AppGroup(it)) }
            if (overflowCount > 0) add(NotificationBadgeSlot.Overflow(overflowCount))
        }

        Column(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start,
        ) {
            slots.chunked(grid.cols).forEachIndexed { rowIdx, rowSlots ->
                if (rowIdx > 0) Spacer(modifier = GlanceModifier.height(6.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    rowSlots.forEach { slot ->
                        Box(
                            modifier = GlanceModifier.defaultWeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (slot) {
                                is NotificationBadgeSlot.AppGroup -> NotificationAppBadgeCell(
                                    group = slot.group,
                                    iconBitmap = appIcons[slot.group.packageName],
                                    appearance = appearance,
                                    slotSizeDp = grid.slotSizeDp,
                                    iconSizeDp = grid.iconSizeDp,
                                    badgeTextSp = grid.badgeTextSp,
                                    badgeTextArgb = badgeTextArgb,
                                )
                                is NotificationBadgeSlot.Overflow -> NotificationOverflowCell(
                                    overflowCount = slot.hiddenAppsCount,
                                    appearance = appearance,
                                    slotSizeDp = grid.slotSizeDp,
                                    badgeTextSp = grid.badgeTextSp,
                                )
                            }
                        }
                    }
                    repeat((grid.cols - rowSlots.size).coerceAtLeast(0)) {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

private sealed interface NotificationBadgeSlot {
    data class AppGroup(val group: NotificationAppGroup) : NotificationBadgeSlot
    data class Overflow(val hiddenAppsCount: Int) : NotificationBadgeSlot
}

@Composable
private fun NotificationAppBadgeCell(
    group: NotificationAppGroup,
    iconBitmap: Bitmap?,
    appearance: ResolvedCardAppearance,
    slotSizeDp: Float,
    iconSizeDp: Float,
    badgeTextSp: Float,
    badgeTextArgb: Int,
) {
    val chipBg = Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.10f))
    val cornerDp = (slotSizeDp * 0.30f).coerceIn(10f, 18f).dp
    val badgeLabel = NotificationFilterEngine.formatBadgeCount(group.count)

    Box(
        modifier = GlanceModifier.size(slotSizeDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = GlanceModifier
                .size(slotSizeDp.dp)
                .cornerRadius(cornerDp)
                .background(chipBg),
            contentAlignment = Alignment.Center,
        ) {
            if (iconBitmap != null && !iconBitmap.isRecycled) {
                Image(
                    provider = ImageProvider(iconBitmap),
                    contentDescription = "${group.appLabel} (${group.count})",
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier
                        .size(iconSizeDp.dp)
                        .cornerRadius((slotSizeDp * 0.20f).coerceIn(6f, 12f).dp),
                )
            } else {
                Image(
                    provider = ImageProvider(RainDroidIcons.Notifications),
                    contentDescription = "${group.appLabel} (${group.count})",
                    colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                    modifier = GlanceModifier.size((iconSizeDp * 0.65f).dp),
                )
            }
        }
        Box(
            modifier = GlanceModifier.size(slotSizeDp.dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(
                modifier = GlanceModifier
                    .cornerRadius(9.dp)
                    .background(Color(appearance.accentArgb))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = badgeTextArgb.toGlanceColorProvider(),
                        fontSize = badgeTextSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}

@Composable
private fun NotificationOverflowCell(
    overflowCount: Int,
    appearance: ResolvedCardAppearance,
    slotSizeDp: Float,
    badgeTextSp: Float,
) {
    val cornerDp = (slotSizeDp * 0.30f).coerceIn(10f, 18f).dp
    Box(
        modifier = GlanceModifier
            .size(slotSizeDp.dp)
            .cornerRadius(cornerDp)
            .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.22f))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "+$overflowCount",
            maxLines = 1,
            style = TextStyle(
                color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                fontSize = (badgeTextSp + 1f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
            ),
        )
    }
}

@Composable
private fun NotificationStatusRow(
    appearance: ResolvedCardAppearance,
    title: String,
    hint: String?,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .size(26.dp)
                .cornerRadius(8.dp)
                .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.18f))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(RainDroidIcons.Notifications),
                contentDescription = null,
                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                modifier = GlanceModifier.size(15.dp),
            )
        }
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title,
                maxLines = 1,
                style = TextStyle(
                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                    fontSize = (12f * appearance.textScale.multiplier).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            if (hint != null) {
                Text(
                    text = hint,
                    maxLines = 1,
                    style = TextStyle(
                        color = appearance.mutedTextArgb.toGlanceColorProvider(),
                        fontSize = (10f * appearance.textScale.multiplier).sp,
                        fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                    ),
                )
            }
        }
    }
}
