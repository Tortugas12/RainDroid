package com.raindroid.app.ui.popup

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Manages RainDroid's dedicated AppWidgetHost (HOST_ID = 0x5241494E) for embedding live
 * 3rd-party Android widgets inside Smart Folder popup decks (Phase 3.3).
 */
class ThirdPartyWidgetHostManager(
    context: Context,
) {
    private val appCtx = context.applicationContext
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appCtx)
    private val appWidgetHost: AppWidgetHost = AppWidgetHost(appCtx, RAINDROID_APPWIDGET_HOST_ID)

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun allocateAppWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteAppWidgetId(appWidgetId: Int) {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId >= 0) {
            runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
        }
    }

    fun getAppWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || appWidgetId < 0) return null
        return runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    fun createHostView(
        hostContext: Context,
        appWidgetId: Int,
        info: AppWidgetProviderInfo,
    ): AppWidgetHostView? {
        return runCatching {
            appWidgetHost.createView(hostContext, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        }.getOrNull()
    }

    fun createPickIntent(appWidgetId: Int): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
    }

    fun bindIfAllowedOrCreateIntent(
        appWidgetId: Int,
        provider: ComponentName,
    ): Intent? {
        val allowed = runCatching { appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider) }
            .getOrDefault(false)
        if (allowed) return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        }
    }

    fun createConfigureIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent? {
        val configureComponent = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configureComponent
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
    }

    fun loadProviderLabel(info: AppWidgetProviderInfo): String {
        return runCatching { info.loadLabel(appCtx.packageManager) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: info.provider.shortClassName.substringAfterLast('.')
    }

    companion object {
        const val RAINDROID_APPWIDGET_HOST_ID: Int = 0x5241494E // "RAIN"
    }
}
