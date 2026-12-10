package com.raindroid.app.ui.popup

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raindroid.app.core.design.RainDroidIcons
import com.raindroid.app.core.design.SurfaceStyle
import com.raindroid.app.core.ui.RainCard
import com.raindroid.app.core.ui.RainEmptyState
import com.raindroid.app.data.repo.CalendarDateMapper
import com.raindroid.app.di.AppContainer
import com.raindroid.app.media.AudioSource
import com.raindroid.app.media.MediaTransportCommand
import com.raindroid.app.widget.WidgetModuleType
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HiddenWidgetHostPanel(
    moduleType: WidgetModuleType,
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    when (moduleType) {
        WidgetModuleType.MEDIA -> HiddenMediaPlayerPanel(container = container, modifier = modifier)
        WidgetModuleType.CALENDAR -> HiddenMonthCalendarPanel(container = container, modifier = modifier)
        WidgetModuleType.NOTES -> HiddenNotesPanel(container = container, modifier = modifier)
        WidgetModuleType.TELEMETRY -> HiddenTelemetryPanel(container = container, modifier = modifier)
        else -> HiddenTelemetryPanel(container = container, modifier = modifier)
    }
}

/**
 * Renders a live 3rd-party Android AppWidgetHostView inside a Smart Folder deck popup via AndroidView
 * with proper updateAppWidgetSize bounds and a clean Remove / Rebind fallback if the provider app
 * was uninstalled.
 */
@Composable
fun ExternalAppWidgetHostPanel(
    itemId: String,
    label: String,
    hostWidgetId: Int,
    container: AppContainer,
    onRebind: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val providerInfo = remember(hostWidgetId) {
        container.thirdPartyWidgetHostManager.getAppWidgetInfo(hostWidgetId)
    }

    RainCard(
        modifier = modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.SOLID_CARD,
        contentPadding = 10.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label.ifBlank { "3rd-Party Widget" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRemove) {
                Text(text = "Remove")
            }
        }

        if (providerInfo == null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "This 3rd-party widget is unavailable or its app was uninstalled.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRebind) {
                    Text(text = "Rebind in Folder")
                }
                TextButton(onClick = onRemove) {
                    Text(text = "Remove Slot")
                }
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetHeightDp = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && providerInfo.targetCellHeight > 0) {
                (providerInfo.targetCellHeight * 74).coerceIn(140, 320)
            } else {
                with(density) { providerInfo.minHeight.toDp().value.toInt() }.coerceIn(140, 320)
            }
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(targetHeightDp.dp),
                factory = { ctx ->
                    val hostView = container.thirdPartyWidgetHostManager.createHostView(
                        hostContext = ctx,
                        appWidgetId = hostWidgetId,
                        info = providerInfo,
                    )
                    if (hostView != null) {
                        hostView.layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        val widthDp = 320
                        val heightDp = targetHeightDp
                        @Suppress("DEPRECATION")
                        hostView.updateAppWidgetSize(
                            android.os.Bundle(),
                            widthDp,
                            heightDp,
                            widthDp,
                            heightDp,
                        )
                        hostView
                    } else {
                        android.widget.TextView(ctx).apply {
                            setText(com.raindroid.app.R.string.widget_host_render_error)
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HiddenMediaPlayerPanel(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val track by container.mediaPlaybackController.state.collectAsState()
    val volume by container.systemVolumeObserver.volumeState.collectAsState()
    val sleepTimer by container.sleepTimerManager.state.collectAsState()
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = null)
    val preferredSources = remember(prefs) {
        prefs?.preferredMediaSources
            ?.mapNotNull { runCatching { AudioSource.valueOf(it) }.getOrNull() }
            ?.ifEmpty { listOf(AudioSource.SPOTIFY, AudioSource.YOUTUBE_MUSIC, AudioSource.AUDIBLE, AudioSource.YOUTUBE) }
            ?: listOf(AudioSource.SPOTIFY, AudioSource.YOUTUBE_MUSIC, AudioSource.AUDIBLE, AudioSource.YOUTUBE)
    }

    RainCard(
        modifier = modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
        contentPadding = 14.dp,
    ) {
        Text(
            text = track.title.ifBlank { "No active track" },
            style = MaterialTheme.typography.titleMedium,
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

        if (track.durationMs > 0L) {
            Spacer(modifier = Modifier.height(6.dp))
            @Suppress("DEPRECATION")
            Slider(
                value = track.progressFraction,
                onValueChange = { fraction ->
                    val target = (track.durationMs * fraction).toLong()
                    scope.launch { container.mediaPlaybackController.seekTo(target) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (track.supportsShuffle && prefs?.enableMediaShuffle != false) {
                IconButton(onClick = { scope.launch { container.mediaPlaybackController.sendCommand(MediaTransportCommand.TOGGLE_SHUFFLE) } }) {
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
                    container.mediaPlaybackController.sendCommand(cmd, prefs?.mediaSkipIntervalSeconds ?: 0)
                }
            }) {
                Icon(
                    painter = painterResource(if (track.supportsSkipSeconds) RainDroidIcons.Replay15 else RainDroidIcons.SkipPrev),
                    contentDescription = "Previous",
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(44.dp)
                    .clickable {
                        scope.launch { container.mediaPlaybackController.sendCommand(MediaTransportCommand.PLAY_PAUSE) }
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(if (track.isPlaying) RainDroidIcons.Pause else RainDroidIcons.Play),
                        contentDescription = if (track.isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(onClick = {
                scope.launch {
                    val cmd = if (track.supportsSkipSeconds) MediaTransportCommand.SKIP_FORWARD else MediaTransportCommand.NEXT
                    container.mediaPlaybackController.sendCommand(cmd, prefs?.mediaSkipIntervalSeconds ?: 0)
                }
            }) {
                Icon(
                    painter = painterResource(if (track.supportsSkipSeconds) RainDroidIcons.Forward15 else RainDroidIcons.SkipNext),
                    contentDescription = "Next",
                )
            }
            if (track.supportsLike && prefs?.enableMediaLike != false) {
                IconButton(onClick = { scope.launch { container.mediaPlaybackController.sendCommand(MediaTransportCommand.TOGGLE_LIKE) } }) {
                    Icon(
                        painter = painterResource(if (track.isLiked) RainDroidIcons.HeartFilled else RainDroidIcons.HeartOutline),
                        contentDescription = "Like",
                        tint = if (track.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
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
                    contentDescription = "Toggle mute",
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
                    contentDescription = "Audio output",
                    modifier = Modifier.size(20.dp),
                )
            }
            TextButton(onClick = {
                val next = container.sleepTimerManager.cyclePreset()
                scope.launch {
                    container.preferencesRepository.update { it.copy(sleepTimerEndEpochMs = next.endEpochMs) }
                    container.widgetSyncCoordinator.requestRefresh("popup_sleep_timer")
                }
            }) {
                val rem = sleepTimer.remainingMinutes(System.currentTimeMillis())
                Icon(
                    painter = painterResource(RainDroidIcons.SleepTimer),
                    contentDescription = "Sleep Timer",
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = if (rem > 0) "${rem}m" else "Off")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            preferredSources.forEach { source ->
                FilterChip(
                    selected = track.source == source,
                    onClick = {
                        scope.launch {
                            container.mediaPlaybackController.switchSource(source)
                            container.widgetSyncCoordinator.requestRefresh("popup_source_switch")
                        }
                    },
                    label = { Text(text = source.displayName) },
                )
            }
        }
    }
}

@Composable
private fun HiddenMonthCalendarPanel(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = null)
    val hasPerm = remember { container.calendarRepository.hasCalendarPermission() }
    val events = remember(displayedMonth, prefs?.visibleCalendarIds, hasPerm) {
        if (hasPerm) {
            container.calendarRepository.queryMonth(displayedMonth, prefs?.visibleCalendarIds.orEmpty())
        } else {
            emptyList()
        }
    }
    val eventsByDay = remember(events, displayedMonth) {
        CalendarDateMapper.expandMonthDaysWithEvents(events, displayedMonth)
    }

    RainCard(
        modifier = modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
        contentPadding = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }) {
                Text(text = "Prev")
            }
            Text(
                text = displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)),
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = { displayedMonth = displayedMonth.plusMonths(1) }) {
                Text(text = "Next")
            }
        }

        val firstDayOfMonth = displayedMonth.atDay(1)
        val leadingEmpty = firstDayOfMonth.dayOfWeek.value % 7
        val totalDays = displayedMonth.lengthOfMonth()
        val cells = List(leadingEmpty) { null } + (1..totalDays).map { displayedMonth.atDay(it) }
        val weeks = cells.chunked(7)

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))

        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = week.getOrNull(i)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    date == selectedDate -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    date == LocalDate.now() -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                },
                            )
                            .clickable(enabled = date != null) { if (date != null) selectedDate = date }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (date != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (date == selectedDate) FontWeight.Bold else FontWeight.Normal,
                                )
                                if (!eventsByDay[date].isNullOrEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        val dayEvents = eventsByDay[selectedDate].orEmpty()
        if (!hasPerm) {
            Text(
                text = "Grant Calendar permission in Settings to view live events.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (dayEvents.isEmpty()) {
            Text(
                text = "No events on ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d", locale))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            dayEvents.forEach { ev ->
                Text(
                    text = "${if (ev.allDay) "All day" else "Event"} · ${ev.title}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun HiddenNotesPanel(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val notes by container.notesRepository.notesFlow.collectAsState(initial = emptyList())
    var quickCapture by remember { mutableStateOf("") }

    RainCard(
        modifier = modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
        contentPadding = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = quickCapture,
                onValueChange = { quickCapture = it },
                placeholder = { Text(text = "Quick note or checklist item…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            TextButton(
                onClick = {
                    val trimmed = quickCapture.trim()
                    if (trimmed.isNotEmpty()) {
                        scope.launch {
                            container.notesRepository.upsertNote(title = trimmed, isPinned = true)
                            container.widgetSyncCoordinator.requestRefresh("popup_quick_note")
                        }
                        quickCapture = ""
                    }
                },
            ) {
                Text(text = "Pin")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        if (notes.isEmpty()) {
            RainEmptyState(
                iconRes = RainDroidIcons.Note,
                title = "No pinned notes yet",
                message = "Capture a quick note above to pin it across your widgets.",
            )
        } else {
            notes.take(4).forEach { note ->
                val checklist = container.notesRepository.decodeChecklist(note.checklistJson)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                ) {
                    Text(text = note.title, style = MaterialTheme.typography.titleSmall)
                    if (note.body.isNotBlank()) {
                        Text(
                            text = note.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    checklist.take(5).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        container.notesRepository.toggleChecklistItem(note.id, item.id)
                                        container.widgetSyncCoordinator.requestRefresh("popup_checklist_toggle")
                                    }
                                }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (item.checked) RainDroidIcons.CheckboxOn else RainDroidIcons.CheckboxOff,
                                ),
                                contentDescription = null,
                                tint = if (item.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HiddenTelemetryPanel(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val snapshot = remember { container.deviceTelemetryRepository.readSnapshot() }
    RainCard(
        modifier = modifier.fillMaxWidth(),
        surfaceStyle = SurfaceStyle.FROSTED_GLASS,
        contentPadding = 14.dp,
    ) {
        Text(
            text = "Device Telemetry · ${snapshot.networkLabel}",
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(modifier = Modifier.height(10.dp))
        TelemetryMetricBar(
            label = if (snapshot.isCharging) "Battery (Charging)" else "Battery",
            detail = "${snapshot.batteryPercent}%",
            fraction = snapshot.batteryPercent / 100f,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TelemetryMetricBar(
            label = "Memory (RAM)",
            detail = String.format(Locale.US, "%.1f / %.1f GB (%d%%)", snapshot.ramUsedGb, snapshot.ramTotalGb, snapshot.ramUsedPercent),
            fraction = snapshot.ramUsedPercent / 100f,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TelemetryMetricBar(
            label = "Storage",
            detail = String.format(Locale.US, "%.1f GB free (%d%% used)", snapshot.storageFreeGb, snapshot.storageUsedPercent),
            fraction = snapshot.storageUsedPercent / 100f,
        )
    }
}

@Composable
private fun TelemetryMetricBar(
    label: String,
    detail: String,
    fraction: Float,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall)
            Text(
                text = detail,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}
