package com.raindroid.app.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.raindroid.app.widget.GridTileSpec

private const val MAX_TILE_ROW_SPAN = 4

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioCardResizeControls(
    tile: GridTileSpec,
    maxColumns: Int,
    onResize: (newColSpan: Int, newRowSpan: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeMaxCols = maxColumns.coerceAtLeast(1)
    val presets = buildList {
        add(1 to 1)
        if (safeMaxCols >= 2) {
            add(2 to 1)
            add(2 to 2)
        }
        if (safeMaxCols >= 4) {
            add(4 to 1)
            add(4 to 2)
            add(4 to 3)
        }
        if (safeMaxCols > 4) {
            add(safeMaxCols to 1)
            add(safeMaxCols to 2)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = "Card Size", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            presets.forEach { (cols, rows) ->
                FilterChip(
                    selected = tile.colSpan == cols && tile.rowSpan == rows,
                    onClick = { onResize(cols, rows) },
                    label = { Text(text = "${cols}×${rows}") },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DimensionStepper(
                label = "Width",
                value = tile.colSpan,
                minValue = 1,
                maxValue = safeMaxCols,
                unitSuffix = "col",
                onValueChange = { nextCols -> onResize(nextCols, tile.rowSpan) },
                modifier = Modifier.weight(1f),
            )
            DimensionStepper(
                label = "Height",
                value = tile.rowSpan,
                minValue = 1,
                maxValue = MAX_TILE_ROW_SPAN,
                unitSuffix = "row",
                onValueChange = { nextRows -> onResize(tile.colSpan, nextRows) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DimensionStepper(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    unitSuffix: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FilledTonalIconButton(
                onClick = { onValueChange((value - 1).coerceAtLeast(minValue)) },
                enabled = value > minValue,
                modifier = Modifier
                    .size(34.dp)
                    .semantics { contentDescription = "Decrease $label" },
            ) {
                Text(text = "\u2212", fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "$value $unitSuffix",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            FilledTonalIconButton(
                onClick = { onValueChange((value + 1).coerceAtMost(maxValue)) },
                enabled = value < maxValue,
                modifier = Modifier
                    .size(34.dp)
                    .semantics { contentDescription = "Increase $label" },
            ) {
                Text(text = "+", fontWeight = FontWeight.Bold)
            }
        }
    }
}
