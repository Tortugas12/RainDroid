package com.raindroid.app.widget.modules

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.data.db.ChecklistItem
import com.raindroid.app.widget.TileSizeClass
import com.raindroid.app.widget.ToggleChecklistItemActionCallback
import com.raindroid.app.widget.WidgetActionKeys
import com.raindroid.app.widget.WidgetDirectIntents
import com.raindroid.app.widget.WidgetModuleType

data class GlanceNoteDisplay(
    val id: String,
    val title: String,
    val body: String,
    val checklist: List<ChecklistItem>,
)

@Composable
fun NotesGlanceTile(
    appearance: ResolvedCardAppearance,
    notes: List<GlanceNoteDisplay>,
    appWidgetId: Int,
    tileId: String,
    sizeClass: TileSizeClass = TileSizeClass.DEFAULT,
    appContext: Context? = null,
    modifier: GlanceModifier = GlanceModifier,
) {
    val activeNote = notes.firstOrNull()
    val metrics = sizeClass.metrics(appearance.density.paddingDp.toFloat(), appearance.borderWidthDp > 0f)
    val rowH = metrics.scaledDp(24f, 19f, 30f)
    val maxItems = metrics.maxListRows(
        rowHeightDp = rowH,
        headerReserveDp = if (appearance.showHeader) 22f else 0f,
        maxCap = 8,
    )
    val itemFontSp = metrics.scaledSp(12f, 10.5f, 15f, appearance.textScale.multiplier)
    val checkboxDp = metrics.scaledDp(15f, 13f, 20f).dp
    val bodyMaxLines = (metrics.innerHeightDp / 18f).toInt().coerceIn(2, 8)

    RainGlanceTileContainer(
        appearance = appearance,
        defaultTitle = activeNote?.title ?: "Pinned Notes",
        iconRes = RainDroidIcons.Note,
        verticalAlignment = Alignment.Top,
        modifier = modifier,
        onClick = WidgetDirectIntents.openCardDetail(
            appContext = appContext,
            moduleType = WidgetModuleType.NOTES,
            appWidgetId = appWidgetId,
            tileId = tileId,
        ),
    ) {
        if (activeNote == null) {
            Text(
                text = "Pin a note or checklist in Vault",
                maxLines = 2,
                style = TextStyle(
                    color = appearance.mutedTextArgb.toGlanceColorProvider(),
                    fontSize = metrics.scaledSp(11f, 9.5f, 14f, appearance.textScale.multiplier).sp,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
            return@RainGlanceTileContainer
        }

        if (activeNote.checklist.isNotEmpty()) {
            activeNote.checklist.take(maxItems).forEachIndexed { idx, item ->
                if (idx > 0) Spacer(modifier = GlanceModifier.height(4.dp))
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(
                            actionRunCallback<ToggleChecklistItemActionCallback>(
                                actionParametersOf(
                                    WidgetActionKeys.NOTE_ID to activeNote.id,
                                    WidgetActionKeys.CHECKLIST_ITEM_ID to item.id,
                                ),
                            ),
                        )
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(
                            if (item.checked) RainDroidIcons.CheckboxOn else RainDroidIcons.CheckboxOff,
                        ),
                        contentDescription = if (item.checked) "Checked" else "Unchecked",
                        colorFilter = ColorFilter.tint(
                            (if (item.checked) appearance.accentArgb else appearance.mutedTextArgb).toGlanceColorProvider(),
                        ),
                        modifier = GlanceModifier.size(checkboxDp),
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = item.text,
                        maxLines = 1,
                        style = TextStyle(
                            color = (if (item.checked) appearance.mutedTextArgb else appearance.onSurfaceArgb).toGlanceColorProvider(),
                            fontSize = itemFontSp.sp,
                            textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                            fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                        ),
                    )
                }
            }
        } else {
            Text(
                text = activeNote.body.ifBlank { activeNote.title },
                maxLines = bodyMaxLines,
                style = TextStyle(
                    color = appearance.onSurfaceArgb.toGlanceColorProvider(),
                    fontSize = itemFontSp.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = appearance.fontFamily.toGlanceFontFamily(),
                ),
            )
        }
    }
}
