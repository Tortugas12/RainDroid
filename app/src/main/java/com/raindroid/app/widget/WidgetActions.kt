package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.media.AudioSource
import com.raindroid.app.media.MediaTransportCommand
import com.raindroid.app.media.RainNotificationListenerService
import com.raindroid.app.ui.canvas.WidgetCanvasActivity
import com.raindroid.app.ui.command.CommandPaletteActivity
import com.raindroid.app.ui.popup.DeckPopupActivity

/**
 * Shared ActionParameters keys for all zero-argument Glance ActionCallback classes.
 */
object WidgetActionKeys {
    val PACKAGE_NAME = ActionParameters.Key<String>("package_name")
    val ACTIVITY_NAME = ActionParameters.Key<String>("activity_name")
    val SHORTCUT_URI = ActionParameters.Key<String>("shortcut_uri")
    val NOTE_ID = ActionParameters.Key<String>("note_id")
    val CHECKLIST_ITEM_ID = ActionParameters.Key<String>("checklist_item_id")
    val FOLDER_ID = ActionParameters.Key<String>("folder_id")
    val MEDIA_COMMAND = ActionParameters.Key<String>("media_command")
    val AUDIO_SOURCE = ActionParameters.Key<String>("audio_source")
    val VOLUME_DIRECTION = ActionParameters.Key<Int>("volume_direction")
    val FOCUS_ACTION = ActionParameters.Key<String>("focus_action")
    val APP_WIDGET_ID = ActionParameters.Key<Int>("app_widget_id")
}

class LaunchAppActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val pkg = parameters[WidgetActionKeys.PACKAGE_NAME] ?: return
        val act = parameters[WidgetActionKeys.ACTIVITY_NAME].orEmpty()
        val app = context.applicationContext as? RainDroidApplication ?: return
        app.container.appLauncherRepository.launchApp(pkg, act)
    }
}

class OpenShortcutActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val uri = parameters[WidgetActionKeys.SHORTCUT_URI] ?: return
        val app = context.applicationContext as? RainDroidApplication ?: return
        app.container.appLauncherRepository.launchShortcut(uri)
    }
}

class ToggleChecklistItemActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val noteId = parameters[WidgetActionKeys.NOTE_ID] ?: return
        val itemId = parameters[WidgetActionKeys.CHECKLIST_ITEM_ID] ?: return
        val app = context.applicationContext as? RainDroidApplication ?: return
        app.container.notesRepository.toggleChecklistItem(noteId, itemId)
        app.container.widgetSyncCoordinator.requestRefresh("checklist_toggled", debounceMs = 0L)
    }
}

class ToggleInlineFolderActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val folderId = parameters[WidgetActionKeys.FOLDER_ID] ?: return
        updateAppWidgetState(
            context = context,
            definition = PreferencesGlanceStateDefinition,
            glanceId = glanceId,
        ) { prefs ->
            prefs.toMutablePreferences().apply {
                val current = this[WidgetSyncCoordinator.KEY_EXPANDED_FOLDER_ID]
                if (current == folderId) {
                    remove(WidgetSyncCoordinator.KEY_EXPANDED_FOLDER_ID)
                } else {
                    this[WidgetSyncCoordinator.KEY_EXPANDED_FOLDER_ID] = folderId
                }
            }
        }
        RainDroidGlanceWidget().update(context, glanceId)
    }
}

class OpenSmartFolderPopupActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val folderId = parameters[WidgetActionKeys.FOLDER_ID] ?: return
        val widgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val intent = DeckPopupActivity.createIntent(
            context = context,
            folderId = folderId,
            appWidgetId = widgetId,
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

class MediaTransportActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val cmdName = parameters[WidgetActionKeys.MEDIA_COMMAND] ?: return
        val cmd = runCatching { MediaTransportCommand.valueOf(cmdName) }.getOrNull() ?: return
        val app = context.applicationContext as? RainDroidApplication ?: return
        val skipOverride = app.container.preferencesRepository.snapshot().mediaSkipIntervalSeconds
        app.container.mediaPlaybackController.sendCommand(cmd, skipOverride)
        RainNotificationListenerService.schedulePostCommandSync(300L)
        app.container.widgetSyncCoordinator.requestRefresh("media_transport_tap", debounceMs = 0L)
    }
}

/**
 * Launches the currently active or last-played media source app when the user taps
 * the album artwork or track title on MediaGlanceTile.
 */
class OpenActiveMediaAppActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? RainDroidApplication ?: return
        val track = app.container.mediaPlaybackController.state.value
        val targetPkg = track.sourcePackage.ifBlank { track.source.packageName }
        if (targetPkg.isNotBlank()) {
            app.container.appLauncherRepository.launchApp(targetPkg)
        }
    }
}

/**
 * Opens the translucent Floating Media Hub & Source Picker Popup when tapping the Source Pill
 * on MediaGlanceTile.
 */
class OpenMediaHubActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val widgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
                .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        context.startActivity(
            com.raindroid.app.ui.popup.MediaHubPopupActivity.createIntent(context, widgetId),
        )
    }
}

class VolumeStepActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val direction = parameters[WidgetActionKeys.VOLUME_DIRECTION] ?: 0
        val app = context.applicationContext as? RainDroidApplication ?: return
        app.container.mediaPlaybackController.adjustVolume(direction)
        app.container.systemVolumeObserver.refreshVolume()
        app.container.widgetSyncCoordinator.requestRefresh("volume_step", debounceMs = 80L)
    }
}

class FocusTimerActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val action = parameters[WidgetActionKeys.FOCUS_ACTION] ?: "TOGGLE"
        val app = context.applicationContext as? RainDroidApplication ?: return
        val now = System.currentTimeMillis()
        app.container.preferencesRepository.update { cur ->
            when (action) {
                "RESET" -> cur.copy(
                    focusTimerRunning = false,
                    focusTimerEndEpochMs = 0L,
                    focusTimerRemainingSeconds = cur.focusTimerDurationSeconds,
                )
                else -> {
                    if (cur.focusTimerRunning) {
                        val remSec = ((cur.focusTimerEndEpochMs - now) / 1000L).toInt().coerceAtLeast(0)
                        cur.copy(
                            focusTimerRunning = false,
                            focusTimerEndEpochMs = 0L,
                            focusTimerRemainingSeconds = if (remSec > 0) remSec else cur.focusTimerDurationSeconds,
                        )
                    } else {
                        val baseRem = if (cur.focusTimerRemainingSeconds > 0) cur.focusTimerRemainingSeconds else cur.focusTimerDurationSeconds
                        cur.copy(
                            focusTimerRunning = true,
                            focusTimerEndEpochMs = now + baseRem * 1000L,
                            focusTimerRemainingSeconds = baseRem,
                        )
                    }
                }
            }
        }
        app.container.widgetSyncCoordinator.requestRefresh("focus_timer_$action", debounceMs = 0L)
    }
}

class CycleSleepTimerActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? RainDroidApplication ?: return
        val next = app.container.sleepTimerManager.cyclePreset()
        app.container.preferencesRepository.update { it.copy(sleepTimerEndEpochMs = next.endEpochMs) }
        app.container.widgetSyncCoordinator.requestRefresh("sleep_timer_cycled", debounceMs = 0L)
    }
}

class SwitchMediaSourceActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? RainDroidApplication ?: return
        val explicit = parameters[WidgetActionKeys.AUDIO_SOURCE]
            ?.let { runCatching { AudioSource.valueOf(it) }.getOrNull() }
        val target = explicit ?: run {
            val prefs = app.container.preferencesRepository.snapshot()
            val preferred = prefs.preferredMediaSources
                .mapNotNull { runCatching { AudioSource.valueOf(it) }.getOrNull() }
                .ifEmpty { listOf(AudioSource.SPOTIFY, AudioSource.YOUTUBE_MUSIC, AudioSource.AUDIBLE, AudioSource.YOUTUBE) }
            val current = app.container.mediaPlaybackController.state.value.source
            val idx = preferred.indexOf(current)
            preferred[(idx + 1) % preferred.size]
        }
        app.container.mediaPlaybackController.switchSource(target)
        app.container.widgetSyncCoordinator.requestRefresh("media_source_switched", debounceMs = 0L)
    }
}

class OpenWidgetCanvasActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val widgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val intent = WidgetCanvasActivity.createIntent(context, widgetId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

class OpenCommandPaletteActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, CommandPaletteActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

class OpenClockAppActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

class OpenCalendarAppActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
