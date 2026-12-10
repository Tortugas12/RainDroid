package com.raindroid.app.ui.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.CardStyleOverride
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.FontFamilyChoice
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.widget.DecodedWidgetConfig

private val SurfaceColorSwatches = listOf(
    "#0D1117", "#141A24", "#1F2937", "#0F172A", "#1E1B4B",
    "#18181B", "#262626", "#FFFFFF", "#F1F5F9", "#FEF3C7",
)

private val OutlineColorSwatches = listOf(
    "#38BDF8", "#60A5FA", "#818CF8", "#A78BFA", "#F472B6",
    "#34D399", "#FBBF24", "#FB7185", "#94A3B8", "#FFFFFF",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioCardCustomLookSection(
    tileId: String,
    config: DecodedWidgetConfig,
    override: CardStyleOverride,
    onUpdateOverride: (CardStyleOverride) -> Unit,
    onResetToTheme: () -> Unit,
    onApplyToAllCards: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(tileId) { mutableStateOf(override.hasVisualOverrides()) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Custom Look for This Card", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = expanded,
                onCheckedChange = { enabled ->
                    expanded = enabled
                    if (!enabled) {
                        onResetToTheme()
                    } else if (!override.hasVisualOverrides()) {
                        onUpdateOverride(
                            override.copy(
                                surfaceStyle = override.effectiveSurfaceStyle(
                                    config.themeTokens,
                                    config.containerSurfaceStyle,
                                ),
                            ),
                        )
                    }
                },
            )
        }

        if (expanded) {
            Text(text = "Surface", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SurfaceStyle.glanceSupported.forEach { style ->
                    FilterChip(
                        selected = override.effectiveSurfaceStyle(config.themeTokens, config.containerSurfaceStyle) == style,
                        onClick = { onUpdateOverride(override.copy(surfaceStyle = style)) },
                        label = { Text(style.displayName) },
                    )
                }
            }

            CardHexColorPicker(
                title = "Surface Color",
                selectedHex = override.backgroundHex,
                swatches = SurfaceColorSwatches,
                onSelectHex = { hex -> onUpdateOverride(override.copy(backgroundHex = hex)) },
            )

            CardHexColorPicker(
                title = "Outline Color",
                selectedHex = override.borderHex,
                swatches = OutlineColorSwatches,
                onSelectHex = { hex -> onUpdateOverride(override.copy(borderHex = hex)) },
            )

            val effAlpha = override.effectiveAlpha(config.themeTokens, config.containerSurfaceStyle)
            Text(text = "Opacity (${(effAlpha * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
            @Suppress("DEPRECATION")
            Slider(
                value = effAlpha,
                onValueChange = { onUpdateOverride(override.copy(backgroundAlpha = it)) },
                valueRange = 0f..1f,
            )

            val effRadius = override.effectiveCornerRadiusDp(config.themeTokens)
            Text(text = "Corner Radius (${effRadius}dp)", style = MaterialTheme.typography.bodySmall)
            @Suppress("DEPRECATION")
            Slider(
                value = effRadius.toFloat(),
                onValueChange = { onUpdateOverride(override.copy(cornerRadiusDp = it.toInt())) },
                valueRange = 0f..32f,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "1dp Rim", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = override.effectiveBorderWidthDp(config.themeTokens, config.containerSurfaceStyle) > 0f,
                    onCheckedChange = { on -> onUpdateOverride(override.copy(borderWidthDp = if (on) 1f else 0f)) },
                )
            }

            Text(text = "Font", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FontFamilyChoice.glanceSupported.forEach { font ->
                    FilterChip(
                        selected = override.effectiveFontFamily(config.themeTokens) == font,
                        onClick = { onUpdateOverride(override.copy(fontFamily = font)) },
                        label = { Text(font.displayName) },
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        expanded = false
                        onResetToTheme()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Reset to Widget Theme") }
                OutlinedButton(
                    onClick = onApplyToAllCards,
                    modifier = Modifier.weight(1f),
                ) { Text("Apply Look to All Cards") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardHexColorPicker(
    title: String,
    selectedHex: String?,
    swatches: List<String>,
    onSelectHex: (String?) -> Unit,
) {
    var customHexOpen by remember(title) { mutableStateOf(false) }
    var hexInput by remember(selectedHex) { mutableStateOf(selectedHex.orEmpty()) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = selectedHex == null,
                onClick = {
                    customHexOpen = false
                    onSelectHex(null)
                },
                label = { Text("Theme") },
            )
            swatches.forEach { hex ->
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(ColorMath.parseHex(hex)))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape,
                        )
                        .clickable { onSelectHex(hex) },
                )
            }
            FilterChip(
                selected = customHexOpen,
                onClick = { customHexOpen = !customHexOpen },
                label = { Text("Custom Hex") },
            )
        }
        if (customHexOpen) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    hexInput = raw
                    val normalized = raw.trim().let { if (it.startsWith("#")) it else "#$it" }
                    if (ColorMath.isValidHex(normalized)) onSelectHex(normalized.uppercase())
                },
                label = { Text("Hex (#RRGGBB)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
