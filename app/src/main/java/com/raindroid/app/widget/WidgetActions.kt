package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast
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
import com.raindroid.app.ui.popup.CardDetailPopupActivity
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
    val TILE_ID = ActionParameters.Key<String>("tile_id")
    val MODULE_TYPE = ActionParameters.Key<String>("module_type")
    val STACK_DELTA = ActionParameters.Key<Int>("stack_delta")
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
        app.container.widgetSyncCoordinator.refreshGlanceWidgetNow(glanceId, "checklist_toggled")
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
        val app = context.applicationContext as? RainDroidApplication
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (app != null && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            app.container.widgetSyncCoordinator.refreshWidgetNow(appWidgetId, "inline_folder_toggled")
        } else {
            RainDroidGlanceWidget().update(context, glanceId)
        }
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
        app.container.widgetSyncCoordinator.refreshMediaWidgetsNow("media_transport_tap")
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
        app.container.widgetSyncCoordinator.refreshMediaWidgetsNow("volume_step")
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
        app.container.widgetSyncCoordinator.refreshGlanceWidgetNow(glanceId, "focus_timer_$action")
    }
}

class CycleSleepTimerActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as? RainDroidApplication ?: return
        val next = app.container.sleepTimerManager.cyclePreset()
        app.container.preferencesRepository.update { it.copy(sleepTimerEndEpochMs = next.endEpochMs) }
        app.container.widgetSyncCoordinator.refreshMediaWidgetsNow("sleep_timer_cycled")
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
        app.container.widgetSyncCoordinator.refreshMediaWidgetsNow("media_source_switched")
    }
}

/**
 * Executes a configured Server / Smart-Home Webhook tile on Dispatchers.IO (6s timeout),
 * persists the resulting HTTP status badge, shows subtle Toast feedback, and redraws the widget.
 */
class TriggerWebhookActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val tileId = parameters[WidgetActionKeys.TILE_ID] ?: return
        val appWidgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
                .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val app = context.applicationContext as? RainDroidApplication ?: return
        val config = app.container.widgetConfigRepository.getExistingConfig(WidgetConfigRepository.DASHBOARD_WIDGET_ID)
            ?: app.container.widgetConfigRepository.getExistingConfig(appWidgetId)
            ?: return
        val tile = config.canvasSpec.tiles.firstOrNull { it.id == tileId } ?: return
        val webhookCfg = TileConfigCodec.decodeWebhook(tile.customConfigJson)

        val result = WebhookHttpExecutor.execute(
            urlString = webhookCfg.url,
            method = webhookCfg.httpMethod,
            authHeaderName = webhookCfg.authHeaderName,
            authHeaderValue = webhookCfg.authHeaderValue,
        )
        val updatedCfg = webhookCfg.copy(
            lastStatusCode = result.statusCode,
            lastStatusLabel = result.statusLabel,
            lastCheckedEpochMs = result.checkedEpochMs,
        )
        val updatedSpec = GridLayoutReducer.updateTileCustomConfig(
            spec = config.canvasSpec,
            tileId = tileId,
            customConfigJson = TileConfigCodec.encodeWebhook(updatedCfg),
        )
        app.container.widgetConfigRepository.saveConfig(config.copy(canvasSpec = updatedSpec))
        app.container.widgetSyncCoordinator.refreshWidgetNow(appWidgetId, "webhook_triggered")

        Handler(Looper.getMainLooper()).post {
            Toast.makeText(
                context.applicationContext,
                "${webhookCfg.label.ifBlank { "Webhook" }}: ${result.statusLabel}",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}

/**
 * Flips a Stacked Multi-Page Widget Slot to its next module in [GridTileSpec.stackedModules]
 * without taking extra home-screen space.
 */
class CycleStackedTileActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val tileId = parameters[WidgetActionKeys.TILE_ID] ?: return
        val appWidgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
                .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val app = context.applicationContext as? RainDroidApplication ?: return
        val config = app.container.widgetConfigRepository.getExistingConfig(WidgetConfigRepository.DASHBOARD_WIDGET_ID)
            ?: app.container.widgetConfigRepository.getExistingConfig(appWidgetId)
            ?: return
        val delta = parameters[WidgetActionKeys.STACK_DELTA] ?: 1
        val updatedSpec = GridLayoutReducer.cycleStackedTile(config.canvasSpec, tileId, delta)
        app.container.widgetConfigRepository.saveConfig(config.copy(canvasSpec = updatedSpec))
        app.container.widgetSyncCoordinator.refreshWidgetNow(appWidgetId, "stacked_tile_cycled")
    }
}

class CycleWidgetPageActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val appWidgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
                .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val app = context.applicationContext as? RainDroidApplication ?: return
        val config = app.container.widgetConfigRepository.getExistingConfig(WidgetConfigRepository.DASHBOARD_WIDGET_ID)
            ?: app.container.widgetConfigRepository.getExistingConfig(appWidgetId)
            ?: return
        val delta = parameters[WidgetActionKeys.STACK_DELTA] ?: 1
        val updatedSpec = GridLayoutReducer.cycleWidgetPage(config.canvasSpec, delta)
        app.container.widgetConfigRepository.saveConfig(config.copy(canvasSpec = updatedSpec))
        app.container.widgetSyncCoordinator.refreshWidgetNow(appWidgetId, "widget_page_cycled")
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

class OpenCardDetailPopupActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val moduleName = parameters[WidgetActionKeys.MODULE_TYPE] ?: return
        val tileId = parameters[WidgetActionKeys.TILE_ID].orEmpty()
        val widgetId = parameters[WidgetActionKeys.APP_WIDGET_ID]
            ?: runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
                .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        context.startActivity(
            CardDetailPopupActivity.createIntent(
                context = context,
                moduleTypeName = moduleName,
                appWidgetId = widgetId,
                tileId = tileId,
            ),
        )
    }
}

class OpenClockAppActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(alarmIntent); true }.getOrDefault(false)
        if (!launched) {
            val candidates = listOf(
                "com.google.android.deskclock",
                "com.android.deskclock",
                "com.sec.android.app.clockpackage",
            )
            for (pkg in candidates) {
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (launch != null && runCatching { context.startActivity(launch); true }.getOrDefault(false)) {
                    break
                }
            }
        }
    }
}

class OpenCalendarAppActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        ContentUris.appendId(builder, System.currentTimeMillis())
        val intent = Intent(Intent.ACTION_VIEW, builder.build()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (!launched) {
            (context.applicationContext as? RainDroidApplication)
                ?.container?.appLauncherRepository?.launchApp("com.google.android.calendar")
        }
    }
}
