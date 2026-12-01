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
 * WorkManager periodic background sync for weather, calendar, and widget freshness.
 * Keeps all periodic work out of broadcast receivers via WorkManager scheduling.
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
