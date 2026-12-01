package com.raindroid.app.widget.modules

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.widget.OpenCommandPaletteActionCallback

@Composable
fun CommandPillTile(
    appearance: ResolvedCardAppearance,
    modifier: GlanceModifier = GlanceModifier,
) {
    val noHeaderAppearance = appearance.copy(showHeader = false)
    RainGlanceTileContainer(
        appearance = noHeaderAppearance,
        defaultTitle = "Command",
        iconRes = RainDroidIcons.Command,
        modifier = modifier
            .fillMaxWidth()
            .clickable(actionRunCallback<OpenCommandPaletteActionCallback>()),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(RainDroidIcons.Command),
                contentDescription = "Open Command Palette",
                colorFilter = ColorFilter.tint(appearance.accentArgb.toGlanceColorProvider()),
                modifier = GlanceModifier.size(18.dp),
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = appearance.customTitle?.takeIf { it.isNotBlank() } ?: "Search apps, folders, math…",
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
