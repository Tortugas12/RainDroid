package com.raindroid.app.widget

import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Application-scoped Glance redraw coordinator.
 * Debounces bursts of updates, bumps a revision nonce in PreferencesGlanceStateDefinition,
 * and ALWAYS follows updateAppWidgetState with explicit RainDroidGlanceWidget().update(context, glanceId).
 */
class WidgetSyncCoordinator(
    private val context: Context,
) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val revisionCounter = AtomicLong(1L)
    private var pendingJob: Job? = null

    fun requestRefresh(reason: String, debounceMs: Long = 160L) {
        pendingJob?.cancel()
        pendingJob = appScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            refreshAllWidgetsNow(reason)
        }
    }

    fun requestImmediateWidgetRefresh(appWidgetId: Int, reason: String) {
        appScope.launch {
            val manager = GlanceAppWidgetManager(context)
            val glanceId = runCatching { manager.getGlanceIdBy(appWidgetId) }.getOrNull()
            if (glanceId != null) {
                bumpAndRedraw(glanceId, reason)
            } else {
                refreshAllWidgetsNow(reason)
            }
        }
    }

    suspend fun refreshAllWidgetsNow(@Suppress("UNUSED_PARAMETER") reason: String) {
        val manager = GlanceAppWidgetManager(context)
        val glanceIds = runCatching { manager.getGlanceIds(RainDroidGlanceWidget::class.java) }
            .getOrDefault(emptyList())
        glanceIds.forEach { glanceId ->
            bumpAndRedraw(glanceId, reason)
        }
    }

    private suspend fun bumpAndRedraw(glanceId: GlanceId, @Suppress("UNUSED_PARAMETER") reason: String) {
        val nextRevision = revisionCounter.incrementAndGet()
        runCatching {
            updateAppWidgetState(
                context = context,
                definition = PreferencesGlanceStateDefinition,
                glanceId = glanceId,
            ) { prefs ->
                prefs.toMutablePreferences().apply {
                    this[KEY_SYNC_REVISION] = nextRevision
                }
            }
            RainDroidGlanceWidget().update(context, glanceId)
        }
    }

    companion object {
        val KEY_SYNC_REVISION = longPreferencesKey("raindroid_sync_revision")
        val KEY_EXPANDED_FOLDER_ID = androidx.datastore.preferences.core.stringPreferencesKey("expanded_folder_id")
    }
}
