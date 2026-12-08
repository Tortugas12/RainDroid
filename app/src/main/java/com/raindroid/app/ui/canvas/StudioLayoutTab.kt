package com.raindroid.app.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.WidgetDesignTemplate
import com.raindroid.app.widget.DecodedWidgetConfig
import com.raindroid.app.widget.GridLayoutReducer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioLayoutTab(
    config: DecodedWidgetConfig,
    onUpdateConfig: (DecodedWidgetConfig) -> Unit,
    onOpenAddCard: () -> Unit,
    onApplyTemplate: (WidgetDesignTemplate) -> Unit,
    onResetToBentoDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Button(
            onClick = onOpenAddCard,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "+ Add Card")
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "Layout Presets", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(BuiltInWidgetTemplates.all, key = { it.designId }) { template ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .width(156.dp)
                            .clickable { onApplyTemplate(template) },
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${template.canvasSpec.tiles.size} cards · ${template.canvasSpec.columnsPhone} cols",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tap to apply",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Phone Columns", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (2..6).forEach { cols ->
                    FilterChip(
                        selected = config.canvasSpec.columnsPhone == cols,
                        onClick = {
                            val updated = config.canvasSpec.copy(columnsPhone = cols)
                            onUpdateConfig(
                                config.copy(
                                    canvasSpec = GridLayoutReducer.reflowToColumns(updated, cols),
                                ),
                            )
                        },
                        label = { Text(text = "${cols}c") },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Desktop / Tablet Columns", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(4, 5, 6, 8).forEach { cols ->
                    FilterChip(
                        selected = config.canvasSpec.columnsDesktop == cols,
                        onClick = {
                            onUpdateConfig(
                                config.copy(
                                    canvasSpec = config.canvasSpec.copy(columnsDesktop = cols),
                                ),
                            )
                        },
                        label = { Text(text = "${cols}c") },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    onUpdateConfig(
                        config.copy(canvasSpec = GridLayoutReducer.growRows(config.canvasSpec, 1)),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(text = "+ Add Row")
            }
            OutlinedButton(
                onClick = {
                    onUpdateConfig(
                        config.copy(canvasSpec = GridLayoutReducer.trimEmptyBottomRows(config.canvasSpec)),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(text = "Trim Row")
            }
        }

        OutlinedButton(
            onClick = onResetToBentoDefault,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "Reset to Bento Default")
        }
    }
}
