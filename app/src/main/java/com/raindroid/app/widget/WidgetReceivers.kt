package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.raindroid.app.RainDroidApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FullDeckGlanceWidget : RainDroidGlanceWidget(WidgetArchetype.FULL_DECK)

object RainDroidWidgetRegistry {
    data class ReceiverBinding(
        val archetype: WidgetArchetype,
        val receiverClass: Class<out BaseRainDroidWidgetReceiver>,
        val widgetFactory: () -> RainDroidGlanceWidget,
    )

    val allBindings: List<ReceiverBinding> = listOf(
        ReceiverBinding(WidgetArchetype.FULL_DECK, FullDeckReceiver::class.java) { FullDeckGlanceWidget() },
    )

    fun widgetForArchetype(archetype: WidgetArchetype): RainDroidGlanceWidget = when (archetype) {
        WidgetArchetype.FULL_DECK,
        WidgetArchetype.MODULAR_GRID,
        WidgetArchetype.SMART_FOLDER_TILE,
        WidgetArchetype.COMMAND_PILL,
        -> FullDeckGlanceWidget()
    }
}

abstract class BaseRainDroidWidgetReceiver(
    archetype: WidgetArchetype,
) : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RainDroidWidgetRegistry.widgetForArchetype(archetype)

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        // Let GlanceAppWidgetReceiver exclusively own BroadcastReceiver.goAsync()
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val app = context.applicationContext as? RainDroidApplication
        if (app != null && appWidgetIds.isNotEmpty()) {
            app.appScope.launch(Dispatchers.IO) {
                appWidgetIds.forEach { id ->
                    val applied = PinWidgetConfirmedReceiver.tryApplyPendingPinDesign(app, id)
                    if (applied != null) {
                        app.container.widgetSyncCoordinator.requestImmediateWidgetRefresh(id, "pin_fallback_on_update")
                    }
                }
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        // Let GlanceAppWidgetReceiver exclusively own BroadcastReceiver.goAsync()
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val app = context.applicationContext as? RainDroidApplication ?: return
        app.appScope.launch(Dispatchers.Default) {
            app.container.widgetSyncCoordinator.refreshWidgetNow(appWidgetId, "widget_resized")
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val app = context.applicationContext as? RainDroidApplication ?: return
        app.appScope.launch(Dispatchers.IO) {
            appWidgetIds.forEach { id ->
                if (id != WidgetConfigRepository.DASHBOARD_WIDGET_ID) {
                    app.container.widgetConfigRepository.deleteConfig(id)
                }
            }
        }
    }
}

class FullDeckReceiver : BaseRainDroidWidgetReceiver(WidgetArchetype.FULL_DECK)
