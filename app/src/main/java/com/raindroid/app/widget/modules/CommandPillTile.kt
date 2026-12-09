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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.CommandDockTileConfig
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.WidgetDirectIntents

@Composable
fun CommandPillTile(
    appearance: ResolvedCardAppearance,
    dockConfig: CommandDockTileConfig = CommandDockTileConfig(),
    appIcons: Map<String, Bitmap> = emptyMap(),
    appWidgetId: Int = 0,
    tileId: String = "",
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val noHeaderAppearance = appearance.copy(showHeader = false)
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val showSearch = dockConfig.showSearchPill || dockConfig.dockApps.isEmpty()
    val pillVertPad = metrics.scaledDp(11f, 7f, 18f).dp
    val pillHorizPad = metrics.scaledDp(14f, 10f, 18f).dp
    val iconDp = metrics.scaledDp(18f, 15f, 24f).dp
    val labelSp = metrics.scaledSp(13.5f, 11.5f, 16.5f, appearance.textScale.multiplier)
    val dockTileDp = metrics.scaledDp(42f, 36f, 54f).dp
    val dockIconDp = (dockTileDp.value * 0.72f).dp
    val fallbackDockIconDp = (dockTileDp.value * 0.52f).dp

    RainGlanceTileContainer(
        appearance = noHeaderAppearance,
        defaultTitle = "Command",
        iconRes = RainDroidIcons.Command,
        modifier = modifier,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showSearch) {
                val showSearchText = dockConfig.dockApps.isEmpty() || metrics.innerWidthDp >= 200f
                val searchLabel = appearance.customTitle?.takeIf { it.isNotBlank() }
                    ?: if (dockConfig.dockApps.isEmpty()) "Search apps, folders, math…" else "Search"
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(16.dp)
                        .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.10f)))
                        .clickable(WidgetDirectIntents.openCommandPalette(appContext, appWidgetId, tileId))
                        .padding(horizontal = pillHorizPad, vertical = pillVertPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Search),
                        contentDescription = "Open Command Palette",
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(iconDp),
                    )
                    if (showSearchText) {
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Text(
                            text = searchLabel,
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(
                                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                fontSize = labelSp.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                    }
                    if (dockConfig.dockApps.isEmpty() && metrics.innerWidthDp >= 220f) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(8.dp)
                                .background(Color(ColorMath.withAlpha(appearance.accentArgb, 0.18f)))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "⌘",
                                maxLines = 1,
                                style = TextStyle(
                                    color = appearance.accentArgb.toGlanceColorProvider(),
                                    fontSize = metrics.scaledSp(11f, 10f, 13f).sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                                ),
                            )
                        }
                    }
                }
            }

            if (dockConfig.dockApps.isNotEmpty()) {
                if (showSearch) {
                    Spacer(modifier = GlanceModifier.width(8.dp))
                } else {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                }
                val maxIcons = metrics.fitDockIconCount(
                    searchPillWidthDp = if (showSearch) 112f else 0f,
                    iconSlotDp = dockTileDp.value + 6f,
                    maxSlots = 4,
                )
                dockConfig.dockApps.take(maxIcons).forEachIndexed { idx, app ->
                    if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                    val bmp = appIcons[app.packageName]
                    Box(
                        modifier = GlanceModifier
                            .size(dockTileDp)
                            .cornerRadius(12.dp)
                            .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.08f)))
                            .clickable(WidgetDirectIntents.launchApp(appContext, app.packageName, app.activityName)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null && !bmp.isRecycled) {
                            Image(
                                provider = ImageProvider(bmp),
                                contentDescription = app.label,
                                modifier = GlanceModifier.size(dockIconDp),
                            )
                        } else {
                            Image(
                                provider = ImageProvider(RainDroidIcons.Shortcut),
                                contentDescription = app.label,
                                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                                modifier = GlanceModifier.size(fallbackDockIconDp),
                            )
                        }
                    }
                }
                if (!showSearch) {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                }
            }
        }
    }
}
