package com.raindroid.app.ui.popup

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.ColorMath
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.RainDroidTheme
import com.raindroid.app.core.design.ResolvedCardAppearance
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.data.db.DeckFolderItemEntity
import com.raindroid.app.data.db.DeckItemType
import com.raindroid.app.data.db.SmartFolderEntity
import com.raindroid.app.data.repo.FolderGridLayoutReducer
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.MainActivity
import com.raindroid.app.widget.WidgetBitmapMemory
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

    override fun finish() {
        super.finish()
        disableOsPopupTransition(isClose = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableOsPopupTransition()
        val folderId = intent.getStringExtra(EXTRA_FOLDER_ID).orEmpty()
        val tileId = intent.getStringExtra(EXTRA_TILE_ID).orEmpty()
        val anchorX = intent.sourceBounds?.centerX()
        val anchorY = intent.sourceBounds?.centerY()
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

            val (themeTokens, cardAppearance) = resolvedTheme
            val themedTokens = cardAppearance?.let { themeTokens.copy(fontFamily = it.fontFamily) } ?: themeTokens

            RainDroidTheme(tokens = themedTokens) {
                DeckPopupOverlay(
                    folderId = folderId,
                    cardAppearance = cardAppearance,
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
        private const val EXTRA_TILE_ID = "extra_tile_id"

        fun createIntent(context: Context, folderId: String, appWidgetId: Int, tileId: String = ""): Intent =
            Intent(context, DeckPopupActivity::class.java).apply {
                putExtra(EXTRA_FOLDER_ID, folderId)
                putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
                putExtra(EXTRA_TILE_ID, tileId)
            }
    }
}

@Composable
private fun DeckPopupOverlay(
    folderId: String,
    cardAppearance: ResolvedCardAppearance?,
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
    val sections = remember(items) { DeckPopupSectionReducer.buildOrderedSections(items) }
    val hasSingleAppGrid = remember(sections) { sections.count { it is DeckPopupSection.AppGrid } <= 1 }
    val folderTint = Color(ColorMath.parseHex(folder?.tintHex ?: "#38BDF8"))
    val scope = rememberCoroutineScope()

    RainPopupShell(
        title = folder?.name ?: "Quick Dock",
        iconRes = RainDroidIcons.byKey(folder?.iconName),
        iconTint = folderTint,
        anchorX = anchorX,
        anchorY = anchorY,
        maxPopupWidth = 460.dp,
        cardAppearance = cardAppearance,
        headerActions = {
            TextButton(onClick = { onEditFolder(effectiveFolderId) }) {
                Text(text = "Edit")
            }
        },
        onDismiss = onDismiss,
    ) {
        if (sections.isEmpty()) {
            RainEmptyState(
                iconRes = RainDroidIcons.Folder,
                title = "Folder is empty",
                message = "Add apps, web shortcuts, 3rd-party Android widgets, or hidden RainDroid widgets.",
                primaryActionLabel = "Add Items",
                onPrimaryAction = { onEditFolder(effectiveFolderId) },
            )
        } else {
            sections.forEachIndexed { sectionIdx, section ->
                if (sectionIdx > 0) Spacer(modifier = Modifier.height(12.dp))
                when (section) {
                    is DeckPopupSection.AppGrid -> {
                        val cols = (folder?.popupMaxColumns ?: 4).coerceIn(2, 5)
                        val gridItems = if (hasSingleAppGrid) {
                            section.items
                        } else {
                            section.items.map { it.copy(gridSlot = -1) }
                        }
                        val rows = FolderGridLayoutReducer.buildGrid(gridItems, cols).chunked(cols)
                        rows.forEachIndexed { idx, row ->
                            if (idx > 0) Spacer(modifier = Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { entry ->
                                    if (entry == null) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        val appPkg = if (entry.itemType == DeckItemType.APP.name) {
                                            container.appLauncherRepository.decodeAppPayload(entry.payloadJson)?.packageName.orEmpty()
                                        } else ""
                                        val shortcutPayload = if (entry.itemType == DeckItemType.SHORTCUT.name) {
                                            container.appLauncherRepository.decodeShortcutPayload(entry.payloadJson)
                                        } else null
                                        val shortcutTint = shortcutPayload?.tintHex?.let { Color(ColorMath.parseHex(it)) } ?: folderTint
                                        PopupLaunchTile(
                                            entry = entry,
                                            packageName = appPkg,
                                            tint = folderTint,
                                            shortcutIconKey = shortcutPayload?.iconName ?: "shortcut",
                                            shortcutCustomIconPath = shortcutPayload?.customIconPath,
                                            shortcutTint = shortcutTint,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                when (entry.itemType) {
                                                    DeckItemType.APP.name -> container.appLauncherRepository
                                                        .decodeAppPayload(entry.payloadJson)
                                                        ?.let { container.appLauncherRepository.launchApp(it.packageName, it.activityName) }
                                                    DeckItemType.SHORTCUT.name -> container.appLauncherRepository
                                                        .decodeShortcutPayload(entry.payloadJson)
                                                        ?.let { container.appLauncherRepository.launchShortcut(it.uriOrIntent) }
                                                }
                                                onDismiss()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is DeckPopupSection.InternalWidget -> {
                        val payload = container.appLauncherRepository.decodeInternalWidgetPayload(section.item.payloadJson)
                        val moduleType = payload?.moduleType ?: WidgetModuleType.MEDIA
                        Text(
                            text = section.item.label.ifBlank { moduleType.label },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        HiddenWidgetHostPanel(moduleType = moduleType, container = container)
                    }

                    is DeckPopupSection.ExternalWidget -> {
                        val extPayload = container.appLauncherRepository.decodeExternalWidgetPayload(section.item.payloadJson)
                        val hostWidgetId = extPayload?.hostWidgetId ?: -1
                        ExternalAppWidgetHostPanel(
                            itemId = section.item.itemId,
                            label = section.item.label,
                            hostWidgetId = hostWidgetId,
                            container = container,
                            onRebind = { onEditFolder(effectiveFolderId) },
                            onRemove = {
                                scope.launch {
                                    container.thirdPartyWidgetHostManager.deleteAppWidgetId(hostWidgetId)
                                    container.appLauncherRepository.deleteItem(section.item.itemId)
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

@Composable
private fun PopupLaunchTile(
    entry: DeckFolderItemEntity,
    packageName: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shortcutIconKey: String = "shortcut",
    shortcutCustomIconPath: String? = null,
    shortcutTint: Color = tint,
) {
    val context = LocalContext.current
    val appIconBitmap = remember(packageName) {
        if (packageName.isNotBlank()) WidgetBitmapMemory.renderAppIconBitmap(context, packageName, sizePx = 96) else null
    }
    val customShortcutBmp = remember(shortcutCustomIconPath) {
        WidgetBitmapMemory.loadShortcutIconBitmap(shortcutCustomIconPath, 96)
    }
    val displayBitmap = appIconBitmap ?: customShortcutBmp
    val isShortcut = entry.itemType == DeckItemType.SHORTCUT.name
    val effectiveTint = if (isShortcut) shortcutTint else tint
    RainCard(
        modifier = modifier,
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        cornerRadius = 14.dp,
        contentPadding = 10.dp,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (displayBitmap != null && !displayBitmap.isRecycled) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = entry.label,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(effectiveTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(
                            if (isShortcut) RainDroidIcons.byKey(shortcutIconKey) else RainDroidIcons.Widgets,
                        ),
                        contentDescription = entry.label,
                        tint = effectiveTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = entry.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
