package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class WidgetSyncCoordinator(
    private val context: Context,
    private val widgetConfigRepository: WidgetConfigRepository? = null,
) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val revisionCounter = AtomicLong(1L)
    private val widgetMutexes = ConcurrentHashMap<Int, Mutex>()
    private val refreshRunning = AtomicBoolean(false)
    private val refreshDirty = AtomicBoolean(false)

    private data class ResolvedWidgetTarget(
        val appWidgetId: Int,
        val glanceId: GlanceId,
        val widget: RainDroidGlanceWidget,
    )

    fun requestRefresh(reason: String, debounceMs: Long = 120L) {
        refreshDirty.set(true)
        if (!refreshRunning.compareAndSet(false, true)) return
        appScope.launch {
            try {
                while (refreshDirty.getAndSet(false)) {
                    if (debounceMs > 0L) delay(debounceMs)
                    refreshAllWidgetsNow(reason)
                }
            } finally {
                refreshRunning.set(false)
                if (refreshDirty.get()) {
                    requestRefresh(reason, debounceMs = 0L)
                }
            }
        }
    }

    suspend fun refreshGlanceWidgetNow(glanceId: GlanceId, reason: String) {
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            refreshWidgetNow(appWidgetId, reason)
        } else {
            refreshAllWidgetsNow(reason)
        }
    }

    fun requestImmediateMediaRefresh(reason: String) {
        appScope.launch {
            refreshMediaWidgetsNow(reason)
        }
    }

    suspend fun refreshMediaWidgetsNow(reason: String) {
        val targets = resolveAllPlacedTargets()
        if (targets.isEmpty()) return

        val repo = widgetConfigRepository
        if (repo == null) {
            targets.forEach { bumpAndRedraw(it, reason) }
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

        val selectedIds = selectMediaRefreshTargetIds(
            placedWidgetIds = targets.map { it.appWidgetId },
            mediaConfigWidgetIds = mediaWidgetIds,
        )
        targets.filter { it.appWidgetId in selectedIds }.forEach { bumpAndRedraw(it, reason) }
    }

    fun requestImmediateWidgetRefresh(appWidgetId: Int, reason: String) {
        appScope.launch {
            refreshWidgetNow(appWidgetId, reason)
        }
    }

    suspend fun refreshWidgetNow(appWidgetId: Int, reason: String) {
        val target = resolveTargetByAppWidgetId(appWidgetId)
        if (target != null) {
            bumpAndRedraw(target, reason)
        } else {
            refreshAllWidgetsNow(reason)
        }
    }

    suspend fun refreshAllWidgetsNow(@Suppress("UNUSED_PARAMETER") reason: String) {
        resolveAllPlacedTargets().forEach { target ->
            bumpAndRedraw(target, reason)
        }
    }

    private fun resolveAllPlacedTargets(): List<ResolvedWidgetTarget> {
        val awm = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return emptyList()
        val glanceManager = GlanceAppWidgetManager(context)
        val results = ArrayList<ResolvedWidgetTarget>()
        for (binding in RainDroidWidgetRegistry.allBindings) {
            val ids = runCatching {
                awm.getAppWidgetIds(ComponentName(context, binding.receiverClass))
            }.getOrDefault(IntArray(0))
            for (appWidgetId in ids) {
                val glanceId = runCatching { glanceManager.getGlanceIdBy(appWidgetId) }.getOrNull() ?: continue
                results += ResolvedWidgetTarget(
                    appWidgetId = appWidgetId,
                    glanceId = glanceId,
                    widget = binding.widgetFactory(),
                )
            }
        }
        return results
    }

    private fun resolveTargetByAppWidgetId(appWidgetId: Int): ResolvedWidgetTarget? {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
        val awm = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return null
        val glanceManager = GlanceAppWidgetManager(context)
        val glanceId = runCatching { glanceManager.getGlanceIdBy(appWidgetId) }.getOrNull() ?: return null
        val providerClassName = runCatching { awm.getAppWidgetInfo(appWidgetId)?.provider?.className }.getOrNull()
        val binding = RainDroidWidgetRegistry.allBindings.firstOrNull { it.receiverClass.name == providerClassName }
            ?: RainDroidWidgetRegistry.allBindings.first()
        return ResolvedWidgetTarget(
            appWidgetId = appWidgetId,
            glanceId = glanceId,
            widget = binding.widgetFactory(),
        )
    }

    private suspend fun bumpAndRedraw(target: ResolvedWidgetTarget, @Suppress("UNUSED_PARAMETER") reason: String) {
        val mutex = widgetMutexes.computeIfAbsent(target.appWidgetId) { Mutex() }
        mutex.withLock {
            val nextRevision = revisionCounter.incrementAndGet()
            runCatching {
                updateAppWidgetState(
                    context = context,
                    definition = PreferencesGlanceStateDefinition,
                    glanceId = target.glanceId,
                ) { prefs ->
                    prefs.toMutablePreferences().apply {
                        this[KEY_SYNC_REVISION] = nextRevision
                    }
                }
                target.widget.update(context, target.glanceId)
            }
        }
    }

    companion object {
        val KEY_SYNC_REVISION = longPreferencesKey("raindroid_sync_revision")
        val KEY_EXPANDED_FOLDER_ID = stringPreferencesKey("expanded_folder_id")

        /**
         * Resolves which placed OS widget IDs should redraw on a media event.
         * Because RainDroid stores its single canonical dashboard under DASHBOARD_WIDGET_ID (0),
         * if widget ID 0 contains a MEDIA tile, ALL placed widget instances must redraw.
         */
        fun selectMediaRefreshTargetIds(
            placedWidgetIds: List<Int>,
            mediaConfigWidgetIds: Set<Int>,
        ): Set<Int> {
            if (placedWidgetIds.isEmpty()) return emptySet()
            if (mediaConfigWidgetIds.isEmpty()) return placedWidgetIds.toSet()
            if (WidgetConfigRepository.DASHBOARD_WIDGET_ID in mediaConfigWidgetIds) {
                return placedWidgetIds.toSet()
            }
            return placedWidgetIds.filter { it in mediaConfigWidgetIds }.toSet()
        }
    }
}
