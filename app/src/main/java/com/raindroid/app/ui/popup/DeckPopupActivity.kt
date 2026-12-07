package com.raindroid.app.ui.popup

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.RainDroidTheme
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.design.ThemeTokens
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.repo.FolderGridLayoutReducer
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.MainActivity
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.coroutines.launch

class DeckPopupActivity : ComponentActivity() {

    override fun onStart() {
        super.onStart()
        (application as? RainDroidApplication)?.container?.thirdPartyWidgetHostManager?.startListening()
    }

    override fun onStop() {
        (application as? RainDroidApplication)?.container?.thirdPartyWidgetHostManager?.stopListening()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val folderId = intent.getStringExtra(EXTRA_FOLDER_ID).orEmpty()
        val appWidgetId = intent.getIntExtra(EXTRA_APP_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val anchorX = intent.sourceBounds?.centerX()
        val anchorY = intent.sourceBounds?.centerY()
        val container = (application as RainDroidApplication).container

        setContent {
            var themeTokens by remember { mutableStateOf<ThemeTokens?>(null) }
            LaunchedEffect(appWidgetId) {
                themeTokens = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    container.widgetConfigRepository.getOrCreateConfig(appWidgetId).themeTokens
                } else {
                    val prefs = container.preferencesRepository.snapshot()
                    BuiltInSkinPacks.resolveTokens(prefs.themePresetId, isSystemDark = true, customTokens = prefs.customThemeTokens)
                }
            }

            RainDroidTheme(tokens = themeTokens) {
                DeckPopupOverlay(
                    folderId = folderId,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    container = container,
                    onEditFolder = { id ->
                        startActivity(MainActivity.createOpenFolderIntent(this, id))
                        finish()
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_FOLDER_ID = "extra_folder_id"
        private const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"

        fun createIntent(context: Context, folderId: String, appWidgetId: Int): Intent {
            return Intent(context, DeckPopupActivity::class.java).apply {
                putExtra(EXTRA_FOLDER_ID, folderId)
                putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
            }
        }
    }
}

@Composable
private fun DeckPopupOverlay(
    folderId: String,
    anchorX: Int?,
    anchorY: Int?,
    container: AppContainer,
    onEditFolder: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var folder by remember { mutableStateOf<SmartFolderEntity?>(null) }
    val items by container.appLauncherRepository.observeItems(folderId).collectAsState(initial = emptyList())

    LaunchedEffect(folderId) {
        folder = container.appLauncherRepository.getFolderById(folderId)
            ?: container.appLauncherRepository.getFolders().firstOrNull()
    }

    val effectiveFolderId = folder?.folderId ?: folderId
    val appItems = items.filter { it.itemType == DeckItemType.APP.name || it.itemType == DeckItemType.SHORTCUT.name }
    val widgetItems = items.filter { it.itemType == DeckItemType.INTERNAL_WIDGET.name }
    val externalHookItems = items.filter { it.itemType == DeckItemType.EXTERNAL_APPWIDGET_HOOK.name }
    var selectedWidgetId by remember(widgetItems) { mutableStateOf(widgetItems.firstOrNull()?.itemId) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.roundToPx() }
        val containerH = with(density) { maxHeight.roundToPx() }
        val targetPopupWidthDp = maxWidth.coerceAtMost(460.dp) - 24.dp
        val popupWidthPx = with(density) { targetPopupWidthDp.coerceAtLeast(260.dp).roundToPx() }
        val estHeightPx = (containerH * 0.62f).toInt()
        val marginPx = with(density) { 16.dp.roundToPx() }

        val placement = AnchorPositionMath.calculateAnchoredPopupOffset(
            containerWidthPx = containerW,
            containerHeightPx = containerH,
            popupWidthPx = popupWidthPx,
            popupHeightPx = estHeightPx,
            anchorCenterXPx = anchorX,
            anchorCenterYPx = anchorY,
            marginPx = marginPx,
        )
        val maxHeightDp = with(density) { placement.maxHeightPx.toDp() }
        val popupWidthDp = with(density) { popupWidthPx.toDp() }
        val folderTint = Color(ColorMath.parseHex(folder?.tintHex ?: "#38BDF8"))

        val scope = androidx.compose.runtime.rememberCoroutineScope()
        Surface(
            modifier = Modifier
                .offset { IntOffset(placement.offsetX, placement.offsetY) }
                .width(popupWidthDp)
                .heightIn(max = maxHeightDp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(RainDroidIcons.byKey(folder?.iconName)),
                        contentDescription = null,
                        tint = folderTint,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = folder?.name ?: "Smart Folder",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = { onEditFolder(effectiveFolderId) }) {
                        Text(text = "Edit Folder")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Close),
                            contentDescription = "Close",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (items.isEmpty()) {
                    RainEmptyState(
                        iconRes = RainDroidIcons.Folder,
                        title = "Folder is empty",
                        message = "Add apps, web shortcuts, 3rd-party Android widgets, or hidden RainDroid widgets.",
                        primaryActionLabel = "Add Items",
                        onPrimaryAction = { onEditFolder(effectiveFolderId) },
                    )
                } else {
                    if (appItems.isNotEmpty()) {
                        val cols = (folder?.popupMaxColumns ?: 4).coerceIn(2, 5)
                        val rows = FolderGridLayoutReducer.buildGrid(appItems, cols).chunked(cols)
                        rows.forEachIndexed { idx, row ->
                            if (idx > 0) Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                row.forEach { entry ->
                                    if (entry == null) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        PopupLaunchTile(
                                            entry = entry,
                                            tint = folderTint,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                when (entry.itemType) {
                                                    DeckItemType.APP.name -> {
                                                        container.appLauncherRepository.decodeAppPayload(entry.payloadJson)?.let {
                                                            container.appLauncherRepository.launchApp(it.packageName, it.activityName)
                                                        }
                                                    }
                                                    DeckItemType.SHORTCUT.name -> {
                                                        container.appLauncherRepository.decodeShortcutPayload(entry.payloadJson)?.let {
                                                            container.appLauncherRepository.launchShortcut(it.uriOrIntent)
                                                        }
                                                    }
                                                }
                                                onDismiss()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    if (widgetItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            widgetItems.forEach { wItem ->
                                FilterChip(
                                    selected = selectedWidgetId == wItem.itemId,
                                    onClick = { selectedWidgetId = wItem.itemId },
                                    label = {
                                        Text(
                                            text = wItem.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val activeWidget = widgetItems.firstOrNull { it.itemId == selectedWidgetId } ?: widgetItems.first()
                        val payload = container.appLauncherRepository.decodeInternalWidgetPayload(activeWidget.payloadJson)
                        HiddenWidgetHostPanel(
                            moduleType = payload?.moduleType ?: WidgetModuleType.MEDIA,
                            container = container,
                        )
                    }

                    if (externalHookItems.isNotEmpty()) {
                        externalHookItems.forEach { extItem ->
                            val extPayload = container.appLauncherRepository.decodeExternalWidgetPayload(extItem.payloadJson)
                            val hostWidgetId = extPayload?.hostWidgetId ?: -1
                            Spacer(modifier = Modifier.height(10.dp))
                            ExternalAppWidgetHostPanel(
                                itemId = extItem.itemId,
                                label = extItem.label,
                                hostWidgetId = hostWidgetId,
                                container = container,
                                onRebind = { onEditFolder(effectiveFolderId) },
                                onRemove = {
                                    scope.launch {
                                        container.thirdPartyWidgetHostManager.deleteAppWidgetId(hostWidgetId)
                                        container.appLauncherRepository.deleteItem(extItem.itemId)
                                        container.widgetSyncCoordinator.requestRefresh("external_widget_removed")
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopupLaunchTile(
    entry: DeckFolderItemEntity,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    RainCard(
        modifier = modifier,
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        cornerRadius = 14.dp,
        contentPadding = 10.dp,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(
                    if (entry.itemType == DeckItemType.SHORTCUT.name) RainDroidIcons.Shortcut else RainDroidIcons.Widgets,
                ),
                contentDescription = entry.label,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
