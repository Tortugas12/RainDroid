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
                        .cornerRadius(16.dp)
                        .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.10f)))
                        .clickable(WidgetDirectIntents.openCommandPalette(appContext, appWidgetId, tileId))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(RainDroidIcons.Search),
                        contentDescription = "Open Command Palette",
                        colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                        modifier = GlanceModifier.size(16.dp),
                    )
                    if (showSearchText) {
                        Spacer(modifier = GlanceModifier.width(7.dp))
                        Text(
                            text = searchLabel,
                            maxLines = 1,
                            style = TextStyle(
                                color = appearance.mutedTextArgb.toGlanceColorProvider(),
                                fontSize = (12f * appearance.textScale.multiplier).sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                            ),
                        )
                    }
                }
            }

            if (dockConfig.dockApps.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                val maxIcons = metrics.fitDockIconCount(
                    searchPillWidthDp = if (showSearch) 104f else 0f,
                    iconSlotDp = 42f,
                    maxSlots = 4,
                )
                dockConfig.dockApps.take(maxIcons).forEachIndexed { idx, app ->
                    if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                    val bmp = appIcons[app.packageName]
                    Box(
                        modifier = GlanceModifier
                            .size(38.dp)
                            .cornerRadius(11.dp)
                            .background(Color(ColorMath.withAlpha(appearance.onSurfaceArgb, 0.08f)))
                            .clickable(WidgetDirectIntents.launchApp(appContext, app.packageName, app.activityName)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null && !bmp.isRecycled) {
                            Image(
                                provider = ImageProvider(bmp),
                                contentDescription = app.label,
                                modifier = GlanceModifier.size(30.dp),
                            )
                        } else {
                            Image(
                                provider = ImageProvider(RainDroidIcons.Shortcut),
                                contentDescription = app.label,
                                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                                modifier = GlanceModifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
