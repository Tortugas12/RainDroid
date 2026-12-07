package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.raindroid.app.RainDroidApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

abstract class BaseRainDroidWidgetReceiver(
    private val archetype: WidgetArchetype,
) : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RainDroidGlanceWidget(archetype)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val app = context.applicationContext as? RainDroidApplication
        if (app != null && appWidgetIds.isNotEmpty()) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    appWidgetIds.forEach { id ->
                        val applied = PinWidgetConfirmedReceiver.tryApplyPendingPinDesign(app, id)
                        if (applied != null) {
                            app.container.widgetSyncCoordinator.requestImmediateWidgetRefresh(id, "pin_fallback_on_update")
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val app = context.applicationContext as? RainDroidApplication ?: return
        CoroutineScope(Dispatchers.IO).launch {
            appWidgetIds.forEach { id ->
                app.container.widgetConfigRepository.deleteConfig(id)
            }
        }
    }
}

class FullDeckReceiver : BaseRainDroidWidgetReceiver(WidgetArchetype.FULL_DECK)

class ModularGridReceiver : BaseRainDroidWidgetReceiver(WidgetArchetype.MODULAR_GRID)

class SmartFolderTileReceiver : BaseRainDroidWidgetReceiver(WidgetArchetype.SMART_FOLDER_TILE)

class CommandPillReceiver : BaseRainDroidWidgetReceiver(WidgetArchetype.COMMAND_PILL)
