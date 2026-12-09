package com.raindroid.app.ui.command

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.assistant.CommandPaletteEngine
import com.raindroid.app.assistant.CommandResultItem
import com.raindroid.app.assistant.PaletteIndexData
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.RainDroidTheme
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.data.db.ChecklistItem
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.MainActivity
import com.raindroid.app.ui.popup.DeckPopupActivity
import com.raindroid.app.ui.popup.RainPopupTokens
import com.raindroid.app.ui.popup.disableOsPopupTransition
import com.raindroid.app.ui.popup.resolvePopupCardTheme
import kotlinx.coroutines.launch

class CommandPaletteActivity : ComponentActivity() {

    override fun finish() {
        super.finish()
        disableOsPopupTransition(isClose = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableOsPopupTransition()
        val tileId = intent.getStringExtra(EXTRA_TILE_ID).orEmpty()
        val container = (application as RainDroidApplication).container
        val isSystemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        setContent {
            var resolvedTheme by remember(tileId, isSystemDark) {
                mutableStateOf(resolvePopupCardTheme(container, tileId, isSystemDark))
            }
            LaunchedEffect(tileId, isSystemDark) {
                if (container.widgetConfigRepository.getCachedDashboardConfig() == null) {
                    container.widgetConfigRepository.getOrCreateDashboardConfig()
                    resolvedTheme = resolvePopupCardTheme(container, tileId, isSystemDark)
                }
            }

            val (tokens, cardAppearance) = resolvedTheme
            val themedTokens = cardAppearance?.let { tokens.copy(fontFamily = it.fontFamily) } ?: tokens

            RainDroidTheme(tokens = themedTokens) {
                CommandPaletteScreen(
                    container = container,
                    cardAppearance = cardAppearance,
                    onDismiss = { finish() },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"
        private const val EXTRA_TILE_ID = "extra_tile_id"

        fun createIntent(
            context: Context,
            appWidgetId: Int = 0,
            tileId: String = "",
        ): Intent = Intent(context, CommandPaletteActivity::class.java).apply {
            putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
            putExtra(EXTRA_TILE_ID, tileId)
        }
    }
}

@Composable
private fun CommandPaletteScreen(
    container: AppContainer,
    cardAppearance: ResolvedCardAppearance?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var indexData by remember { mutableStateOf(PaletteIndexData()) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        val apps = container.appLauncherRepository.loadInstalledApps()
        val folders = container.appLauncherRepository.getFolders()
        val allItems = container.appLauncherRepository.getAllItems()
        val notes = container.notesRepository.getAll()
        val deckProfiles = container.smartDeckEngine.getAllProfiles()
        val shortcuts = allItems
            .filter { it.itemType == DeckItemType.SHORTCUT.name }
            .mapNotNull { item ->
                val payload = container.appLauncherRepository.decodeShortcutPayload(item.payloadJson) ?: return@mapNotNull null
                Triple(item.itemId, item.label, payload.uriOrIntent)
            }
        indexData = PaletteIndexData(
            apps = apps.map { it.packageName to it.label },
            folders = folders.map { it.folderId to it.name },
            notes = notes.map { Triple(it.id, it.title, it.body) },
            shortcuts = shortcuts,
            deckProfiles = deckProfiles.map { Triple(it.profileId, it.name, it.description) },
        )
    }

    val results = remember(query, indexData) {
        CommandPaletteEngine.query(query, indexData)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(query, results.size) {
        selectedIdx = 0
        if (results.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    fun executeItem(item: CommandResultItem) {
        when (item) {
            is CommandResultItem.MathResult -> {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("RainDroid Result", item.formattedAnswer))
                Toast.makeText(context, "Copied ${item.formattedAnswer}", Toast.LENGTH_SHORT).show()
                onDismiss()
            }
            is CommandResultItem.QuickCaptureNote -> {
                scope.launch {
                    val checklist = item.checklistItems.mapIndexed { idx, txt ->
                        ChecklistItem("q_$idx", txt, false)
                    }
                    container.notesRepository.upsertNote(
                        title = item.noteTitle,
                        checklist = checklist,
                        isPinned = true,
                    )
                    container.widgetSyncCoordinator.requestRefresh("command_palette_note")
                    Toast.makeText(context, "Pinned: ${item.noteTitle}", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }
            is CommandResultItem.LaunchApp -> {
                container.appLauncherRepository.launchApp(item.packageName)
                onDismiss()
            }
            is CommandResultItem.OpenFolder -> {
                context.startActivity(DeckPopupActivity.createIntent(context, item.folderId, -1))
                onDismiss()
            }
            is CommandResultItem.OpenNote -> {
                context.startActivity(MainActivity.createOpenVaultNotesIntent(context))
                onDismiss()
            }
            is CommandResultItem.OpenShortcut -> {
                container.appLauncherRepository.launchShortcut(item.uriOrIntent)
                onDismiss()
            }
            is CommandResultItem.SwitchDeckProfile -> {
                scope.launch {
                    container.smartDeckEngine.activateProfile(item.profileId, reason = "command_palette")
                    Toast.makeText(context, "Switched to ${item.title.removePrefix("Switch Deck: ")}", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RainPopupTokens.ScrimColor)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            )
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Escape -> {
                        onDismiss()
                        true
                    }
                    Key.DirectionDown -> {
                        if (results.isNotEmpty()) selectedIdx = (selectedIdx + 1) % results.size
                        true
                    }
                    Key.DirectionUp -> {
                        if (results.isNotEmpty()) selectedIdx = (selectedIdx - 1 + results.size) % results.size
                        true
                    }
                    Key.Enter -> {
                        results.getOrNull(selectedIdx)?.let { executeItem(it) }
                        true
                    }
                    else -> false
                }
            }
            .padding(top = 64.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val popScale by animateFloatAsState(
            targetValue = if (entered) 1f else 0.95f,
            animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
            label = "commandPaletteScale",
        )
        val popAlpha by animateFloatAsState(
            targetValue = if (entered) 1f else 0f,
            animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
            label = "commandPaletteAlpha",
        )
        val surfaceColor = if (cardAppearance != null) {
            if (cardAppearance.surfaceStyle == SurfaceStyle.FRAMELESS) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
            } else {
                val rawAlpha = ((cardAppearance.backgroundArgb ushr 24) and 0xFF) / 255f
                Color(ColorMath.withAlpha(cardAppearance.backgroundArgb, maxOf(rawAlpha, 0.90f)))
            }
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = RainPopupTokens.SurfaceAlpha)
        }
        val surfaceContentColor = if (cardAppearance != null && cardAppearance.surfaceStyle != SurfaceStyle.FRAMELESS) {
            Color(cardAppearance.onSurfaceArgb)
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        val cornerRadius = cardAppearance?.cornerRadiusDp?.coerceIn(8, 28)?.dp ?: RainPopupTokens.CornerRadius
        val borderStroke = if (cardAppearance != null) {
            if (cardAppearance.borderWidthDp > 0f && cardAppearance.borderArgb != 0) {
                val rimArgb = ColorMath.blendArgb(cardAppearance.borderArgb, 0xFFFFFFFF.toInt(), 0.24f)
                BorderStroke(1.dp, Color(ColorMath.withAlpha(rimArgb, 0.48f)))
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            }
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = RainPopupTokens.BorderAlpha))
        }

        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = popScale
                    scaleY = popScale
                    alpha = popAlpha
                }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(cornerRadius),
            color = surfaceColor,
            contentColor = surfaceContentColor,
            border = borderStroke,
            shadowElevation = RainPopupTokens.ShadowElevation,
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    placeholder = { Text(text = "Search apps, folders, decks, notes, or calculate…") },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(RainDroidIcons.Command),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = { results.getOrNull(selectedIdx)?.let { executeItem(it) } },
                    ),
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (results.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Try instant commands:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "=24*7 or 72f to c · note: buy milk · todo: eggs, coffee · deck work",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        itemsIndexed(results, key = { _, item -> item.id }) { idx, item ->
                            val isSelected = idx == selectedIdx
                            val iconRes = when (item) {
                                is CommandResultItem.MathResult -> RainDroidIcons.Command
                                is CommandResultItem.QuickCaptureNote -> RainDroidIcons.Note
                                is CommandResultItem.LaunchApp -> RainDroidIcons.Widgets
                                is CommandResultItem.OpenFolder -> RainDroidIcons.Folder
                                is CommandResultItem.OpenNote -> RainDroidIcons.Note
                                is CommandResultItem.OpenShortcut -> RainDroidIcons.Shortcut
                                is CommandResultItem.SwitchDeckProfile -> RainDroidIcons.SkinPack
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable { executeItem(item) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
