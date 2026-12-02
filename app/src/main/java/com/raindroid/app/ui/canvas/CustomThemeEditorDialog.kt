package com.raindroid.app.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.ThemePresetId
import com.raindroid.app.core.design.ThemeTokens
import java.util.Locale

private enum class EditableColorRole(val label: String) {
    BACKGROUND("Background"),
    SURFACE("Card Surface"),
    ACCENT("Primary Accent"),
    SECONDARY("Secondary Accent"),
    PRIMARY_TEXT("Primary Text"),
    MUTED_TEXT("Muted Text"),
    BORDER("Border"),
}

private val CuratedSwatches: List<String> = listOf(
    "#0D1117",
    "#161B22",
    "#0E131B",
    "#1E293B",
    "#F8FAFC",
    "#FFFFFF",
    "#38BDF8",
    "#6366F1",
    "#10B981",
    "#F59E0B",
    "#EC4899",
    "#EF4444",
)

/**
 * Full Manual Custom Theme Color Studio (Phase 2.3):
 * - 7 editable color roles (Background, Card Surface, Primary Accent, Secondary Accent,
 *   Primary Text, Muted Text, Border)
 * - Per-role Hue / Saturation / Lightness sliders + curated swatches + editable #RRGGBB hex field
 * - Real-time miniature widget + popup preview
 * - Live WCAG AA contrast ratio badge + 1-tap Auto-Fix Text Contrast button
 * - Save as Custom Theme (plus optional save as reusable StylePresetEntity)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomThemeEditorDialog(
    initialTokens: ThemeTokens,
    onDismiss: () -> Unit,
    onSave: (tokens: ThemeTokens, saveAsPresetName: String?) -> Unit,
) {
    var draft by remember {
        mutableStateOf(initialTokens.copy(presetId = ThemePresetId.CUSTOM).clamped())
    }
    var selectedRole by remember { mutableStateOf(EditableColorRole.ACCENT) }
    var alsoSavePreset by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("My Custom HUD") }

    fun getRoleHex(role: EditableColorRole): String = when (role) {
        EditableColorRole.BACKGROUND -> draft.backgroundHex
        EditableColorRole.SURFACE -> draft.surfaceHex
        EditableColorRole.ACCENT -> draft.accentHex
        EditableColorRole.SECONDARY -> draft.secondaryAccentHex
        EditableColorRole.PRIMARY_TEXT -> draft.onSurfaceHex
        EditableColorRole.MUTED_TEXT -> draft.mutedTextHex
        EditableColorRole.BORDER -> draft.borderHex
    }

    fun updateRoleHex(role: EditableColorRole, hex: String) {
        val cleaned = if (hex.startsWith("#")) hex.uppercase(Locale.US) else "#${hex.uppercase(Locale.US)}"
        draft = when (role) {
            EditableColorRole.BACKGROUND -> draft.copy(
                backgroundHex = cleaned,
                isDark = ColorMath.relativeLuminance(ColorMath.parseHex(cleaned)) < 0.35,
            )
            EditableColorRole.SURFACE -> draft.copy(
                surfaceHex = cleaned,
                isDark = ColorMath.relativeLuminance(ColorMath.parseHex(cleaned)) < 0.35,
            )
            EditableColorRole.ACCENT -> draft.copy(accentHex = cleaned)
            EditableColorRole.SECONDARY -> draft.copy(secondaryAccentHex = cleaned)
            EditableColorRole.PRIMARY_TEXT -> draft.copy(onSurfaceHex = cleaned)
            EditableColorRole.MUTED_TEXT -> draft.copy(mutedTextHex = cleaned)
            EditableColorRole.BORDER -> draft.copy(borderHex = cleaned)
        }
    }

    val currentHex = getRoleHex(selectedRole)
    var hexInput by remember(selectedRole, currentHex) { mutableStateOf(currentHex) }
    val currentArgb = ColorMath.parseHex(currentHex)
    val (hue, sat, light) = remember(currentArgb) { ColorMath.argbToHsl(currentArgb) }

    val surfaceArgb = ColorMath.parseHex(draft.surfaceHex)
    val primaryInkArgb = ColorMath.parseHex(draft.onSurfaceHex)
    val mutedInkArgb = ColorMath.parseHex(draft.mutedTextHex)
    val primaryContrast = ColorMath.contrastRatio(primaryInkArgb, surfaceArgb)
    val mutedContrast = ColorMath.contrastRatio(mutedInkArgb, surfaceArgb)
    val contrastPasses = primaryContrast >= 4.5 && mutedContrast >= 3.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Custom Theme Color Studio")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Live Miniature Widget + Popup Preview
                LiveThemePreviewCard(tokens = draft)

                // Live WCAG Contrast Indicator + 1-Tap Auto-Fix
                val statusColor = if (contrastPasses) Color(0xFF10B981) else Color(0xFFF59E0B)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (contrastPasses) "4.5:1+ Pass (WCAG AA)" else "Low Contrast",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Primary %.1f:1 · Muted %.1f:1",
                                    primaryContrast,
                                    mutedContrast,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                draft = ColorMath.autoFixTextContrast(draft)
                            },
                        ) {
                            Text(text = "Auto-Fix")
                        }
                    }
                }

                // 7 Editable Color Role Selector
                Text(text = "Color Role", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EditableColorRole.entries.forEach { role ->
                        val roleColor = Color(ColorMath.parseHex(getRoleHex(role)))
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(roleColor)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                )
                            },
                            label = { Text(text = role.label) },
                        )
                    }
                }

                // Curated Swatch Row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CuratedSwatches.forEach { swatchHex ->
                        val swatchColor = Color(ColorMath.parseHex(swatchHex))
                        val isPicked = currentHex.equals(swatchHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isPicked) 2.5.dp else 1.dp,
                                    color = if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    updateRoleHex(selectedRole, swatchHex)
                                },
                        )
                    }
                }

                // Hue / Saturation / Lightness Sliders
                Text(
                    text = "Hue (${hue.toInt()}°)",
                    style = MaterialTheme.typography.bodySmall,
                )
                @Suppress("DEPRECATION")
                Slider(
                    value = hue,
                    onValueChange = { nextHue ->
                        val nextArgb = ColorMath.hslToArgb(nextHue, sat, light)
                        updateRoleHex(selectedRole, ColorMath.toHexRgb(nextArgb))
                    },
                    valueRange = 0f..360f,
                )

                Text(
                    text = "Saturation (${(sat * 100).toInt()}%)",
                    style = MaterialTheme.typography.bodySmall,
                )
                @Suppress("DEPRECATION")
                Slider(
                    value = sat,
                    onValueChange = { nextSat ->
                        val nextArgb = ColorMath.hslToArgb(hue, nextSat, light)
                        updateRoleHex(selectedRole, ColorMath.toHexRgb(nextArgb))
                    },
                    valueRange = 0f..1f,
                )

                Text(
                    text = "Lightness (${(light * 100).toInt()}%)",
                    style = MaterialTheme.typography.bodySmall,
                )
                @Suppress("DEPRECATION")
                Slider(
                    value = light,
                    onValueChange = { nextLight ->
                        val nextArgb = ColorMath.hslToArgb(hue, sat, nextLight)
                        updateRoleHex(selectedRole, ColorMath.toHexRgb(nextArgb))
                    },
                    valueRange = 0.02f..0.98f,
                )

                // Editable #RRGGBB Hex Field
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { typed ->
                        hexInput = typed
                        if (ColorMath.isValidHex(typed)) {
                            updateRoleHex(selectedRole, typed)
                        }
                    },
                    label = { Text(text = "${selectedRole.label} Hex (#RRGGBB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Optional save as reusable StylePresetEntity
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = alsoSavePreset,
                        onCheckedChange = { alsoSavePreset = it },
                    )
                    Text(
                        text = "Also save as reusable Style Preset",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (alsoSavePreset) {
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        label = { Text(text = "Preset Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalTokens = draft.copy(presetId = ThemePresetId.CUSTOM).clamped()
                    onSave(finalTokens, if (alsoSavePreset) presetName.trim().ifBlank { "Custom Skin" } else null)
                },
            ) {
                Text(text = "Save as Custom Theme")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun LiveThemePreviewCard(tokens: ThemeTokens) {
    val bg = Color(ColorMath.parseHex(tokens.backgroundHex))
    val surf = Color(ColorMath.parseHex(tokens.surfaceHex))
    val accent = Color(ColorMath.parseHex(tokens.accentHex))
    val secondary = Color(ColorMath.parseHex(tokens.secondaryAccentHex))
    val onSurf = Color(ColorMath.parseHex(tokens.onSurfaceHex))
    val muted = Color(ColorMath.parseHex(tokens.mutedTextHex))
    val border = Color(ColorMath.parseHex(tokens.borderHex))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Miniature Widget Card Preview
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(surf)
                .border(1.dp, border, RoundedCornerShape(12.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = "WIDGET", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(text = "10:42 AM", color = onSurf, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(text = "Clear · 72°F", color = muted, fontSize = 10.sp)
        }

        // Miniature Popup Preview
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(surf.copy(alpha = 0.95f))
                .border(1.dp, border, RoundedCornerShape(12.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = "MEDIA POPUP", color = secondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(text = "Midnight Synth", color = onSurf, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Text(text = "Spotify · Playing", color = muted, fontSize = 10.sp)
        }
    }
}
