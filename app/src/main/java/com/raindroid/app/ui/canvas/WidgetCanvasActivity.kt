package com.raindroid.app.ui.canvas

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.ui.MainActivity
import kotlinx.coroutines.launch

/**
 * Trampoline Activity for Android's widget configure flow and widget gear/tap intents.
 * Ensures the canonical Dashboard config exists, refreshes placed widgets, sets RESULT_OK
 * when launched with a valid appWidgetId, opens MainActivity (Dashboard Studio), and finishes.
 */
class WidgetCanvasActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(
                Activity.RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
            )
        } else {
            setResult(Activity.RESULT_CANCELED)
        }

        val container = (application as RainDroidApplication).container
        lifecycleScope.launch {
            val defaultFolderId = container.appLauncherRepository.getFolders().firstOrNull()?.folderId
            container.widgetConfigRepository.getOrCreateDashboardConfig(defaultFolderId)
            container.widgetSyncCoordinator.refreshAllWidgetsNow("widget_configure_trampoline")
            startActivity(
                Intent(this@WidgetCanvasActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
            )
            finish()
        }
    }

    companion object {
        fun createIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetCanvasActivity::class.java).putExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                appWidgetId,
            )
    }
}
