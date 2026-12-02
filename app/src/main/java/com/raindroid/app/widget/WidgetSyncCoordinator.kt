package com.raindroid.app.widget

import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
 * - Debounces non-urgent bursts via [requestRefresh].
 * - Provides un-debounced targeted media refresh via [requestImmediateMediaRefresh] for every
 *   placed widget whose GridCanvasSpec contains a MEDIA tile (or stacked MEDIA module).
 * - ALWAYS follows updateAppWidgetState with explicit RainDroidGlanceWidget().update(context, glanceId).
 */
class WidgetSyncCoordinator(
    private val context: Context,
    private val widgetConfigRepository: WidgetConfigRepository? = null,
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

    /**
     * Bypasses debounce and immediately updates every placed Glance widget that contains a
     * WidgetModuleType.MEDIA tile (including stacked slots) so track/play-pause changes feel instant.
     */
    fun requestImmediateMediaRefresh(reason: String) {
        appScope.launch {
            refreshMediaWidgetsNow(reason)
        }
    }

    suspend fun refreshMediaWidgetsNow(reason: String) {
        val manager = GlanceAppWidgetManager(context)
        val glanceIds = runCatching { manager.getGlanceIds(RainDroidGlanceWidget::class.java) }
            .getOrDefault(emptyList())
        if (glanceIds.isEmpty()) return

        val repo = widgetConfigRepository
        if (repo == null) {
            glanceIds.forEach { bumpAndRedraw(it, reason) }
            return
        }

        val mediaWidgetIds = runCatching {
            repo.getAllRaw()
                .map { repo.decode(it) }
                .filter { decoded ->
                    decoded.canvasSpec.tiles.any { tile ->
                        tile.moduleType == WidgetModuleType.MEDIA ||
                            WidgetModuleType.MEDIA in tile.stackedModules
                    }
                }
                .map { it.appWidgetId }
                .toSet()
        }.getOrDefault(emptySet())

        if (mediaWidgetIds.isEmpty()) {
            glanceIds.forEach { bumpAndRedraw(it, reason) }
            return
        }

        glanceIds.forEach { glanceId ->
            val appWidgetId = runCatching { manager.getAppWidgetId(glanceId) }.getOrNull()
            if (appWidgetId == null || appWidgetId in mediaWidgetIds) {
                bumpAndRedraw(glanceId, reason)
            }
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
        val KEY_EXPANDED_FOLDER_ID = stringPreferencesKey("expanded_folder_id")
    }
}
