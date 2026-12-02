package com.raindroid.app.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.raindroid.app.RainDroidApplication
import java.util.concurrent.TimeUnit

/**
 * WorkManager periodic background sync for weather, Smart Deck time windows, Webhook health pings,
 * and widget freshness.
 */
class WidgetPeriodicSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RainDroidApplication ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.snapshot()

        if (prefs.weatherEnabled) {
            container.weatherRepository.getWeather(
                locationLabel = prefs.weatherLocationLabel,
                latitude = prefs.weatherLatitude,
                longitude = prefs.weatherLongitude,
                forceRefresh = false,
            )
        }

        // Evaluate Smart Deck time-window & context triggers
        container.smartDeckEngine.evaluateAndApplyIfEnabled("periodic_work")

        // Periodic health ping for configured WEBHOOK tiles
        val placedConfigs = container.widgetConfigRepository.getAllRaw()
            .map { container.widgetConfigRepository.decode(it) }
        placedConfigs.forEach { decoded ->
            var updatedSpec = decoded.canvasSpec
            var changed = false
            decoded.canvasSpec.tiles.forEach { tile ->
                val isWebhook = tile.moduleType == WidgetModuleType.WEBHOOK ||
                    WidgetModuleType.WEBHOOK in tile.stackedModules
                if (!isWebhook) return@forEach
                val cfg = TileConfigCodec.decodeWebhook(tile.customConfigJson)
                val pingTarget = cfg.pingUrl.trim()
                if (pingTarget.isNotBlank()) {
                    val res = WebhookHttpExecutor.execute(
                        urlString = pingTarget,
                        method = "GET",
                        authHeaderName = cfg.authHeaderName,
                        authHeaderValue = cfg.authHeaderValue,
                    )
                    val nextCfg = cfg.copy(
                        lastStatusCode = res.statusCode,
                        lastStatusLabel = res.statusLabel,
                        lastCheckedEpochMs = res.checkedEpochMs,
                    )
                    updatedSpec = GridLayoutReducer.updateTileCustomConfig(
                        spec = updatedSpec,
                        tileId = tile.id,
                        customConfigJson = TileConfigCodec.encodeWebhook(nextCfg),
                    )
                    changed = true
                }
            }
            if (changed) {
                container.widgetConfigRepository.saveConfig(decoded.copy(canvasSpec = updatedSpec))
            }
        }

        container.preferencesRepository.update { current ->
            current.copy(lastPeriodicSyncEpochMs = System.currentTimeMillis())
        }
        container.widgetSyncCoordinator.refreshAllWidgetsNow("periodic_work_sync")
        return Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "raindroid_periodic_widget_sync"

        fun schedule(context: Context, intervalMinutes: Int = 30) {
            val safeInterval = intervalMinutes.coerceIn(15, 120).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<WidgetPeriodicSyncWorker>(
                safeInterval,
                TimeUnit.MINUTES,
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
