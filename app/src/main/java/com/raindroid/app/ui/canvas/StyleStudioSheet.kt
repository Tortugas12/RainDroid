package com.raindroid.app.ui.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.DensityChoice
import com.raindroid.app.core.design.FontFamilyChoice
import com.raindroid.app.core.design.HorizontalAlignChoice
import com.raindroid.app.core.design.MeterStyle
import com.raindroid.app.core.design.SkinPack
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.TextScaleChoice
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridTileSpec

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyleStudioInspector(
    config: DecodedWidgetConfig,
    selectedTile: GridTileSpec?,
    onApplySkinPack: (SkinPack) -> Unit,
    onUpdateContainerSurface: (SurfaceStyle) -> Unit,
    onUpdateContainerAlpha: (Float) -> Unit,
    onUpdateContainerRadius: (Int) -> Unit,
    onUpdateTileOverride: (String, CardStyleOverride) -> Unit,
    onResizeTile: (String, Int, Int) -> Unit,
    onMoveTile: (String, Int, Int) -> Unit,
    onRemoveTile: (String) -> Unit,
    onSaveCustomPreset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Container-level Skin Packs & Surface Studio
        RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD) {
            Text(text = "Container Skin & Surface", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BuiltInSkinPacks.all.forEach { pack ->
                    FilterChip(
                        selected = config.themeTokens.presetId == pack.themePresetId &&
                            config.containerSurfaceStyle == pack.containerSurfaceStyle,
                        onClick = { onApplySkinPack(pack) },
                        label = { Text(text = pack.name) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "Container Surface Mode", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SurfaceStyle.entries.forEach { style ->
                    FilterChip(
                        selected = config.containerSurfaceStyle == style,
                        onClick = { onUpdateContainerSurface(style) },
                        label = { Text(text = style.name.replace("_", " ")) },
                    )
                }
            }
            if (config.containerSurfaceStyle != SurfaceStyle.FRAMELESS) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Container Opacity (${(config.themeTokens.surfaceAlpha * 100).toInt()}%)",
                    style = MaterialTheme.typography.bodySmall,
                )
                @Suppress("DEPRECATION")
                Slider(
                    value = config.themeTokens.surfaceAlpha,
                    onValueChange = onUpdateContainerAlpha,
                    valueRange = 0f..1f,
                )
                Text(
                    text = "Corner Radius (${config.themeTokens.cornerRadiusDp}dp)",
                    style = MaterialTheme.typography.bodySmall,
                )
                @Suppress("DEPRECATION")
                Slider(
                    value = config.themeTokens.cornerRadiusDp.toFloat(),
                    onValueChange = { onUpdateContainerRadius(it.toInt()) },
                    valueRange = 0f..32f,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = onSaveCustomPreset) {
                Text(text = "Save as Reusable Skin Preset")
            }
        }

        // Per-Tile Inspector (CardStyleOverride + Span/Position controls)
        if (selectedTile != null) {
            val ov = selectedTile.styleOverride ?: CardStyleOverride()
            RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, accentGlow = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tile Inspector: ${selectedTile.moduleType.label}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    TextButton(onClick = { onRemoveTile(selectedTile.id) }) {
                        Text(text = "Remove Tile")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Grid Span (${selectedTile.colSpan} col × ${selectedTile.rowSpan} row) · Position (${selectedTile.col}, ${selectedTile.row})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onResizeTile(selectedTile.id, (selectedTile.colSpan - 1).coerceAtLeast(1), selectedTile.rowSpan) }) {
                        Text(text = "Width -")
                    }
                    OutlinedButton(onClick = { onResizeTile(selectedTile.id, selectedTile.colSpan + 1, selectedTile.rowSpan) }) {
                        Text(text = "Width +")
                    }
                    OutlinedButton(onClick = { onResizeTile(selectedTile.id, selectedTile.colSpan, (selectedTile.rowSpan - 1).coerceAtLeast(1)) }) {
                        Text(text = "Height -")
                    }
                    OutlinedButton(onClick = { onResizeTile(selectedTile.id, selectedTile.colSpan, selectedTile.rowSpan + 1) }) {
                        Text(text = "Height +")
                    }
                    OutlinedButton(onClick = { onMoveTile(selectedTile.id, selectedTile.col, (selectedTile.row - 1).coerceAtLeast(0)) }) {
                        Text(text = "Row Up")
                    }
                    OutlinedButton(onClick = { onMoveTile(selectedTile.id, selectedTile.col, selectedTile.row + 1) }) {
                        Text(text = "Row Down")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = ov.customTitle.orEmpty(),
                    onValueChange = { txt ->
                        onUpdateTileOverride(selectedTile.id, ov.copy(customTitle = txt.ifBlank { null }))
                    },
                    label = { Text(text = "Custom Tile Header") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "Per-Card Surface Override", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SurfaceStyle.entries.forEach { surface ->
                        FilterChip(
                            selected = ov.effectiveSurfaceStyle(config.containerSurfaceStyle) == surface,
                            onClick = {
                                onUpdateTileOverride(selectedTile.id, ov.copy(surfaceStyle = surface))
                            },
                            label = { Text(text = surface.name.replace("_", " ")) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "Meter Style", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MeterStyle.entries.forEach { meter ->
                        FilterChip(
                            selected = ov.effectiveMeterStyle(config.themeTokens) == meter,
                            onClick = { onUpdateTileOverride(selectedTile.id, ov.copy(meterStyle = meter)) },
                            label = { Text(text = meter.name.replace("_", " ")) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "Typography & Scale", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontFamilyChoice.entries.forEach { family ->
                        FilterChip(
                            selected = ov.effectiveFontFamily(config.themeTokens) == family,
                            onClick = { onUpdateTileOverride(selectedTile.id, ov.copy(fontFamily = family)) },
                            label = { Text(text = family.name) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextScaleChoice.entries.forEach { scale ->
                        FilterChip(
                            selected = ov.effectiveTextScale(config.themeTokens) == scale,
                            onClick = { onUpdateTileOverride(selectedTile.id, ov.copy(textScale = scale)) },
                            label = { Text(text = scale.name) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "Alignment & Density", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalAlignChoice.entries.forEach { align ->
                        FilterChip(
                            selected = ov.horizontalAlignment == align,
                            onClick = { onUpdateTileOverride(selectedTile.id, ov.copy(horizontalAlignment = align)) },
                            label = { Text(text = align.name) },
                        )
                    }
                    DensityChoice.entries.forEach { density ->
                        FilterChip(
                            selected = ov.density == density,
                            onClick = { onUpdateTileOverride(selectedTile.id, ov.copy(density = density)) },
                            label = { Text(text = density.name) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "Show Tile Header", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = ov.showHeader,
                        onCheckedChange = { onUpdateTileOverride(selectedTile.id, ov.copy(showHeader = it)) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "Show Vector Icons", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = ov.showIcons,
                        onCheckedChange = { onUpdateTileOverride(selectedTile.id, ov.copy(showIcons = it)) },
                    )
                }
            }
        } else {
            RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS) {
                Text(
                    text = "Tap any tile on the canvas to customize its per-card SurfaceStyle, MeterStyle, typography, or drag it to reposition.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
