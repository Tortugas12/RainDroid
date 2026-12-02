package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInWidgetTemplates
import com.raindroid.app.core.design.WidgetDesignTemplate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives Android's AppWidgetManager.requestPinAppWidget success callback carrying the exact
 * [AppWidgetManager.EXTRA_APPWIDGET_ID] and RainDroid's [EXTRA_DESIGN_ID], instantiating the
 * exact user-saved or built-in widget template in Room before refreshing the newly pinned widget.
 */
class PinWidgetConfirmedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val app = context.applicationContext as? RainDroidApplication ?: return
        val container = app.container
        val explicitDesignId = intent.getStringExtra(EXTRA_DESIGN_ID).orEmpty()
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = container.preferencesRepository.snapshot()
                val designId = explicitDesignId.ifBlank { prefs.pendingPinDesignId }
                if (designId.isNotBlank()) {
                    val template = resolveTemplateByDesignId(container.widgetConfigRepository, designId)
                    if (template != null) {
                        val defaultFolder = container.appLauncherRepository.getFolders().firstOrNull()?.folderId
                        val instantiated = container.widgetConfigRepository.instantiateFromTemplate(
                            appWidgetId = appWidgetId,
                            template = template,
                            defaultFolderId = defaultFolder,
                        )
                        container.widgetConfigRepository.saveConfig(instantiated)
                    }
                    container.preferencesRepository.clearPendingPinDesign()
                }
                container.widgetSyncCoordinator.requestImmediateWidgetRefresh(appWidgetId, "pin_confirmed")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_DESIGN_ID = "extra_design_id"
        const val EXTRA_ARCHETYPE = "extra_archetype"
        const val PENDING_PIN_WINDOW_MS = 30_000L

        suspend fun resolveTemplateByDesignId(
            repo: WidgetConfigRepository,
            designId: String,
        ): WidgetDesignTemplate? {
            if (designId.isBlank()) return null
            val saved = repo.getAllSavedDesignsRaw().firstOrNull { it.designId == designId }
            if (saved != null) {
                return repo.decodeSavedDesign(saved)
            }
            return BuiltInWidgetTemplates.byId(designId)
        }

        /**
         * Fallback consumed by BaseRainDroidWidgetReceiver.onUpdate and RainDroidGlanceWidget.provideGlance
         * when a launcher skips the requestPinAppWidget successCallback PendingIntent.
         */
        suspend fun tryApplyPendingPinDesign(
            app: RainDroidApplication,
            appWidgetId: Int,
            nowMs: Long = System.currentTimeMillis(),
        ): DecodedWidgetConfig? {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
            val container = app.container
            if (container.widgetConfigRepository.getExistingConfig(appWidgetId) != null) return null

            val prefs = container.preferencesRepository.snapshot()
            val pendingId = prefs.pendingPinDesignId
            val ageMs = nowMs - prefs.pendingPinTimestampMs
            if (pendingId.isBlank() || ageMs !in 0L..PENDING_PIN_WINDOW_MS) {
                return null
            }

            val template = resolveTemplateByDesignId(container.widgetConfigRepository, pendingId) ?: return null
            val defaultFolder = container.appLauncherRepository.getFolders().firstOrNull()?.folderId
            val instantiated = container.widgetConfigRepository.instantiateFromTemplate(
                appWidgetId = appWidgetId,
                template = template,
                defaultFolderId = defaultFolder,
            )
            container.widgetConfigRepository.saveConfig(instantiated)
            container.preferencesRepository.clearPendingPinDesign()
            return instantiated
        }
    }
}
