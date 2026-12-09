package com.raindroid.app.ui.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.DensityChoice
import com.raindroid.app.core.design.FontFamilyChoice
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.TextScaleChoice
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridLayoutReducer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioThemeTab(
    config: DecodedWidgetConfig,
    onUpdateConfig: (DecodedWidgetConfig) -> Unit,
    onOpenCustomColors: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = config.themeTokens
    val isModified = BuiltInSkinPacks.isModifiedFromDefault(tokens, config.containerSurfaceStyle)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Pre-Made Themes", style = MaterialTheme.typography.labelLarge)
                if (isModified) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ) {
                        Text(
                            text = "Modified",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (isModified) {
                TextButton(
                    onClick = {
                        val pack = BuiltInSkinPacks.byId(tokens.baseSkinPackId.orEmpty())
                            ?: BuiltInSkinPacks.frostedGlassDeck
                        onUpdateConfig(
                            config.copy(
                                themeTokens = pack.themeTokens.copy(baseSkinPackId = pack.id),
                                containerSurfaceStyle = pack.containerSurfaceStyle,
                            ),
                        )
                    },
                ) {
                    Text(text = "Reset to Default")
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BuiltInSkinPacks.all.forEach { pack ->
                val selected = tokens.baseSkinPackId == pack.id ||
                    (tokens.baseSkinPackId == null && tokens.presetId == pack.themePresetId)
                FilterChip(
                    selected = selected,
                    onClick = {
                        onUpdateConfig(
                            config.copy(
                                themeTokens = pack.themeTokens.copy(baseSkinPackId = pack.id),
                                containerSurfaceStyle = pack.containerSurfaceStyle,
                                canvasSpec = GridLayoutReducer.clearAllCardVisualOverrides(config.canvasSpec),
                            ),
                        )
                    },
                    label = { Text(text = pack.name) },
                )
            }
        }

        OutlinedButton(onClick = onOpenCustomColors, modifier = Modifier.fillMaxWidth()) {
            Text(text = "Edit Colors")
        }

        Text(text = "Card Surface", style = MaterialTheme.typography.labelLarge)
        val activeCardSurface = (tokens.defaultCardSurfaceStyle ?: config.containerSurfaceStyle).normalizedForGlance()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SurfaceStyle.glanceSupported.forEach { surface ->
                FilterChip(
                    selected = activeCardSurface == surface,
                    onClick = {
                        val restoredAlpha = when (surface) {
                            SurfaceStyle.SOLID_CARD -> tokens.surfaceAlpha.coerceAtLeast(0.92f)
                            SurfaceStyle.FROSTED_GLASS -> tokens.surfaceAlpha.coerceAtLeast(0.68f)
                            else -> tokens.surfaceAlpha
                        }
                        onUpdateConfig(
                            config.copy(
                                themeTokens = tokens.copy(
                                    defaultCardSurfaceStyle = surface,
                                    surfaceAlpha = restoredAlpha,
                                ),
                            ),
                        )
                    },
                    label = { Text(text = surface.displayName) },
                )
            }
        }

        Text(text = "Outer Frame", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SurfaceStyle.glanceSupported.forEach { surface ->
                FilterChip(
                    selected = config.containerSurfaceStyle.normalizedForGlance() == surface,
                    onClick = {
                        val restoredAlpha = when (surface) {
                            SurfaceStyle.SOLID_CARD -> tokens.surfaceAlpha.coerceAtLeast(0.92f)
                            SurfaceStyle.FROSTED_GLASS -> tokens.surfaceAlpha.coerceAtLeast(0.68f)
                            else -> tokens.surfaceAlpha
                        }
                        onUpdateConfig(
                            config.copy(
                                containerSurfaceStyle = surface,
                                themeTokens = tokens.copy(surfaceAlpha = restoredAlpha),
                            ),
                        )
                    },
                    label = { Text(text = surface.displayName) },
                )
            }
        }

        Text(text = "Opacity (${(tokens.surfaceAlpha * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
        @Suppress("DEPRECATION")
        Slider(
            value = tokens.surfaceAlpha,
            onValueChange = { onUpdateConfig(config.copy(themeTokens = tokens.copy(surfaceAlpha = it))) },
            valueRange = 0f..1f,
        )

        Text(text = "Corner Radius (${tokens.cornerRadiusDp}dp)", style = MaterialTheme.typography.bodySmall)
        @Suppress("DEPRECATION")
        Slider(
            value = tokens.cornerRadiusDp.toFloat(),
            onValueChange = { onUpdateConfig(config.copy(themeTokens = tokens.copy(cornerRadiusDp = it.toInt()))) },
            valueRange = 0f..32f,
        )

        ThemeSwitchRow(
            label = "Card Outlines (1dp Border)",
            checked = tokens.borderWidthDp > 0f,
            onCheckedChange = { on ->
                onUpdateConfig(
                    config.copy(
                        themeTokens = tokens.copy(borderWidthDp = if (on) 1f else 0f),
                        canvasSpec = config.canvasSpec.copy(
                            tiles = config.canvasSpec.tiles.map { t ->
                                t.copy(styleOverride = t.styleOverride?.copy(borderWidthDp = null))
                            },
                        ),
                    ),
                )
            },
        )
        if (activeCardSurface == SurfaceStyle.FRAMELESS) {
            Text(
                text = "Switch Card Surface to Frosted Glass or Solid Card to show outlines.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(text = "Font", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FontFamilyChoice.glanceSupported.forEach { family ->
                FilterChip(
                    selected = tokens.fontFamily.normalizedForGlance() == family,
                    onClick = { onUpdateConfig(config.copy(themeTokens = tokens.copy(fontFamily = family))) },
                    label = { Text(text = family.displayName) },
                )
            }
        }

        Text(text = "Text Scale & Meter Style", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TextScaleChoice.entries.forEach { scale ->
                FilterChip(
                    selected = tokens.textScale == scale,
                    onClick = { onUpdateConfig(config.copy(themeTokens = tokens.copy(textScale = scale))) },
                    label = { Text(text = scale.displayName) },
                )
            }
            MeterStyle.entries.forEach { meter ->
                FilterChip(
                    selected = tokens.meterStyle == meter,
                    onClick = { onUpdateConfig(config.copy(themeTokens = tokens.copy(meterStyle = meter))) },
                    label = { Text(text = meter.displayName) },
                )
            }
        }

        Text(text = "Density", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DensityChoice.entries.forEach { density ->
                FilterChip(
                    selected = tokens.defaultDensity == density,
                    onClick = { onUpdateConfig(config.copy(themeTokens = tokens.copy(defaultDensity = density))) },
                    label = { Text(text = density.displayName) },
                )
            }
        }

        ThemeSwitchRow(
            label = "Card Headers",
            checked = tokens.defaultShowHeader,
            onCheckedChange = { on ->
                onUpdateConfig(config.copy(themeTokens = tokens.copy(defaultShowHeader = on)))
            },
        )
        ThemeSwitchRow(
            label = "Vector Icons",
            checked = tokens.defaultShowIcons,
            onCheckedChange = { on ->
                onUpdateConfig(config.copy(themeTokens = tokens.copy(defaultShowIcons = on)))
            },
        )
        ThemeSwitchRow(
            label = "Corner Gear",
            checked = config.showSettingsGear,
            onCheckedChange = { on -> onUpdateConfig(config.copy(showSettingsGear = on)) },
        )
    }
}

@Composable
private fun ThemeSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
