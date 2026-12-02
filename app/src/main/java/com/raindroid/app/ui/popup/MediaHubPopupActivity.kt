package com.raindroid.app.ui.popup

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.di.AppContainer
import com.raindroid.app.media.InstalledMediaApp
import com.raindroid.app.media.InstalledMediaAppScanner
import com.raindroid.app.media.MediaTransportCommand
import com.raindroid.app.media.RainNotificationListenerService
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Sleek translucent Floating Media Hub & Source Switcher Popup launched by tapping
 * the Source Pill on MediaGlanceTile.
 *
 * rev_02 fixes:
 * - Never calls systemVolumeObserver.stop() (preserves global process-lifetime observer)
 * - Explicit contentColor = MaterialTheme.colorScheme.onSurface on translucent Surface
 * - Live 60fps AudioVisualizerBar below track metadata
 * - Listener Health status chip + 1-tap Reconnect Listener
 * - Edit Sources button opening manual MediaSourceManagerDialog
 */
class MediaHubPopupActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(EXTRA_APP_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val anchorX = intent.sourceBounds?.centerX()
        val anchorY = intent.sourceBounds?.centerY()
        val container = (application as RainDroidApplication).container

        setContent {
            var tokens by remember { mutableStateOf<ThemeTokens?>(null) }
            LaunchedEffect(appWidgetId) {
                tokens = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    container.widgetConfigRepository.getExistingConfig(appWidgetId)?.themeTokens
                } else {
                    null
                } ?: run {
                    val prefs = container.preferencesRepository.snapshot()
                    BuiltInSkinPacks.resolveTokens(prefs.themePresetId, isSystemDark = true, customTokens = prefs.customThemeTokens)
                }
            }

            RainDroidTheme(tokens = tokens) {
                MediaHubPopupOverlay(
                    container = container,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    onDismiss = { finish() },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"

        fun createIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, MediaHubPopupActivity::class.java).apply {
                putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaHubPopupOverlay(
    container: AppContainer,
    anchorX: Int?,
    anchorY: Int?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val track by container.mediaPlaybackController.state.collectAsState()
    val diagnostic by container.activeMediaSessionRegistry.diagnosticState.collectAsState()
    val volume by container.systemVolumeObserver.volumeState.collectAsState()
    val sleepTimer by container.sleepTimerManager.state.collectAsState()
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
    var showManageSourcesDialog by remember { mutableStateOf(false) }

    // Refresh current volume on open without ever stopping the process-lifetime observer
    LaunchedEffect(Unit) {
        container.systemVolumeObserver.refreshVolume()
        RainNotificationListenerService.requestRebindIfPermitted(context)
    }

    val activeSessionStates = remember(track, diagnostic) {
        container.activeMediaSessionRegistry.getActiveSessionStates()
    }
    val installedSources: List<InstalledMediaApp> = remember(
        prefs.customMediaPackages,
        prefs.pinnedMediaPackages,
        prefs.hiddenMediaPackages,
        activeSessionStates,
    ) {
        InstalledMediaAppScanner.scanInstalled(
            context = context,
            customPackages = prefs.customMediaPackages,
            activePackages = activeSessionStates.keys,
            pinnedPackages = prefs.pinnedMediaPackages,
            hiddenPackages = prefs.hiddenMediaPackages,
        )
    }
    val artworkBitmap = remember(track.artworkKey, track.sourcePackage) {
        container.liveMediaArtworkCache.currentBitmap()
    }
    val artworkAccent = remember(track.artworkKey, track.sourcePackage) {
        container.liveMediaArtworkCache.currentColors()?.accentHex?.let { Color(ColorMath.parseHex(it)) }
    }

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
            .background(Color.Black.copy(alpha = 0.34f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.roundToPx() }
        val containerH = with(density) { maxHeight.roundToPx() }
        val popupWidthPx = with(density) { (maxWidth.coerceAtMost(440.dp) - 24.dp).coerceAtLeast(280.dp).roundToPx() }
        val estHeightPx = (containerH * 0.72f).toInt()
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

        Surface(
            modifier = Modifier
                .offset { IntOffset(placement.offsetX, placement.offsetY) }
                .width(with(density) { popupWidthPx.toDp() })
                .heightIn(max = with(density) { placement.maxHeightPx.toDp() })
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            shadowElevation = 20.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Play),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Media Hub",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(RainDroidIcons.Close),
                            contentDescription = "Close Media Hub",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // 1-Tap Listener Health & Rebind Status Chip
                ListenerHealthStatusRow(listenerConnected = diagnostic.listenerConnected)

                // Now Playing Card (tap art/title opens active app)
                RainCard(surfaceStyle = SurfaceStyle.FROSTED_GLASS, contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val pkg = track.sourcePackage.ifBlank { track.source.packageName }
                                if (pkg.isNotBlank()) {
                                    container.appLauncherRepository.launchApp(pkg)
                                    onDismiss()
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (artworkBitmap != null && !artworkBitmap.isRecycled) {
                            Image(
                                bitmap = artworkBitmap.asImageBitmap(),
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(RainDroidIcons.Play),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title.ifBlank { "Ready to Play" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist.ifBlank { track.source.displayName },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (track.album.isNotBlank()) {
                                Text(
                                    text = track.album,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Live 60fps 16-bar Animated Audio Spectrum Visualizer
                    Spacer(modifier = Modifier.height(10.dp))
                    AudioVisualizerBar(
                        isPlaying = track.isPlaying,
                        primaryColor = artworkAccent ?: MaterialTheme.colorScheme.primary,
                        secondaryColor = MaterialTheme.colorScheme.secondary,
                    )

                    if (track.durationMs > 0L) {
                        Spacer(modifier = Modifier.height(6.dp))
                        @Suppress("DEPRECATION")
                        Slider(
                            value = track.progressFraction,
                            onValueChange = { frac ->
                                val target = (track.durationMs * frac).toLong()
                                scope.launch { container.mediaPlaybackController.seekTo(target) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatMediaMs(track.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatMediaMs(track.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (prefs.enableMediaShuffle && track.supportsShuffle) {
                            IconButton(onClick = {
                                scope.launch {
                                    container.mediaPlaybackController.sendCommand(MediaTransportCommand.TOGGLE_SHUFFLE)
                                    container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_shuffle")
                                }
                            }) {
                                Icon(
                                    painter = painterResource(RainDroidIcons.Shuffle),
                                    contentDescription = "Shuffle",
                                    tint = if (track.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val cmd = if (track.supportsSkipSeconds) MediaTransportCommand.SKIP_BACKWARD else MediaTransportCommand.PREVIOUS
                                container.mediaPlaybackController.sendCommand(cmd, prefs.mediaSkipIntervalSeconds)
                                container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_prev")
                            }
                        }) {
                            Icon(
                                painter = painterResource(
                                    if (track.supportsSkipSeconds) {
                                        if (track.skipSeconds >= 30) RainDroidIcons.Replay30 else RainDroidIcons.Replay15
                                    } else {
                                        RainDroidIcons.SkipPrev
                                    },
                                ),
                                contentDescription = "Previous",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    scope.launch {
                                        container.mediaPlaybackController.sendCommand(MediaTransportCommand.PLAY_PAUSE)
                                        RainNotificationListenerService.schedulePostCommandSync(300L)
                                        container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_play_pause")
                                    }
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(if (track.isPlaying) RainDroidIcons.Pause else RainDroidIcons.Play),
                                    contentDescription = if (track.isPlaying) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val cmd = if (track.supportsSkipSeconds) MediaTransportCommand.SKIP_FORWARD else MediaTransportCommand.NEXT
                                container.mediaPlaybackController.sendCommand(cmd, prefs.mediaSkipIntervalSeconds)
                                container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_next")
                            }
                        }) {
                            Icon(
                                painter = painterResource(
                                    if (track.supportsSkipSeconds) {
                                        if (track.skipSeconds >= 30) RainDroidIcons.Forward30 else RainDroidIcons.Forward15
                                    } else {
                                        RainDroidIcons.SkipNext
                                    },
                                ),
                                contentDescription = "Next",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (prefs.enableMediaLike && track.supportsLike) {
                            IconButton(onClick = {
                                scope.launch {
                                    container.mediaPlaybackController.sendCommand(MediaTransportCommand.TOGGLE_LIKE)
                                    container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_like")
                                }
                            }) {
                                Icon(
                                    painter = painterResource(if (track.isLiked) RainDroidIcons.HeartFilled else RainDroidIcons.HeartOutline),
                                    contentDescription = "Like",
                                    tint = if (track.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Installed Media Sources Grid with Edit Sources button + live green/amber status dots
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Media Sources",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        TextButton(onClick = { showManageSourcesDialog = true }) {
                            Text(text = "Edit Sources")
                        }
                    }
                    if (installedSources.isEmpty()) {
                        Text(
                            text = "No supported media apps detected yet. Tap Edit Sources to pin any installed audio app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            installedSources.forEach { app ->
                                val isSelected = track.sourcePackage.equals(app.packageName, ignoreCase = true)
                                val sessionPlaying = activeSessionStates[app.packageName]
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        scope.launch {
                                            container.liveMediaArtworkCache.switchCachedArtworkForSource(app.packageName)
                                            container.mediaPlaybackController.switchToPackage(
                                                packageName = app.packageName,
                                                sourceHint = app.source,
                                                autoPlay = false,
                                            )
                                            container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_switch_source")
                                        }
                                    },
                                    leadingIcon = if (sessionPlaying != null) {
                                        {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (sessionPlaying) Color(0xFF10B981) else Color(0xFFF59E0B),
                                                    ),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    label = { Text(text = app.displayName) },
                                )
                            }
                        }
                    }
                }

                // Real-Time STREAM_MUSIC Volume Slider + Mute + Audio Output Switcher
                RainCard(surfaceStyle = SurfaceStyle.SOLID_CARD, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            container.mediaPlaybackController.toggleMute()
                            container.systemVolumeObserver.refreshVolume()
                        }) {
                            Icon(
                                painter = painterResource(
                                    when {
                                        volume.isMuted -> RainDroidIcons.VolumeMute
                                        volume.fraction < 0.5f -> RainDroidIcons.VolumeDown
                                        else -> RainDroidIcons.VolumeUp
                                    },
                                ),
                                contentDescription = "Toggle Mute",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        @Suppress("DEPRECATION")
                        Slider(
                            value = volume.current.toFloat(),
                            onValueChange = { level ->
                                container.mediaPlaybackController.setVolume(level.toInt())
                                container.systemVolumeObserver.refreshVolume()
                            },
                            valueRange = 0f..volume.max.toFloat(),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            scope.launch { container.mediaPlaybackController.sendCommand(MediaTransportCommand.OPEN_AUDIO_OUTPUT) }
                        }) {
                            Icon(
                                painter = painterResource(RainDroidIcons.AudioOutput),
                                contentDescription = "Audio Output Switcher",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Sleep Timer Chips & Skip Interval Chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val activeRem = sleepTimer.remainingMinutes(System.currentTimeMillis())
                    Text(
                        text = if (activeRem > 0) "Sleep Timer (${activeRem}m remaining)" else "Sleep Timer",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, label) ->
                            val selected = if (mins == 0) !sleepTimer.isActive else (sleepTimer.isActive && sleepTimer.durationMinutes == mins)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (mins == 0) container.sleepTimerManager.cancel() else container.sleepTimerManager.schedule(mins)
                                    scope.launch {
                                        container.preferencesRepository.update { it.copy(sleepTimerEndEpochMs = next.endEpochMs) }
                                        container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_sleep_timer")
                                    }
                                },
                                label = { Text(text = label) },
                            )
                        }
                    }

                    Text(
                        text = "Skip Interval",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Per-App", 10 to "10s", 15 to "15s", 30 to "30s", 60 to "60s").forEach { (sec, label) ->
                            FilterChip(
                                selected = prefs.mediaSkipIntervalSeconds == sec,
                                onClick = {
                                    scope.launch {
                                        container.preferencesRepository.update { it.copy(mediaSkipIntervalSeconds = sec) }
                                        container.activeMediaSessionRegistry.setUserSkipOverrideSeconds(sec)
                                        container.widgetSyncCoordinator.requestImmediateMediaRefresh("media_hub_skip_step")
                                    }
                                },
                                label = { Text(text = label) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManageSourcesDialog) {
        MediaSourceManagerDialog(
            container = container,
            prefs = prefs,
            currentSources = installedSources,
            onDismiss = { showManageSourcesDialog = false },
        )
    }
}

private fun formatMediaMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
