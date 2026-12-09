package com.raindroid.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.raindroid.app.RainDroidApplication
import kotlinx.coroutines.CoroutineScope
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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val app = context.applicationContext as? RainDroidApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.container.widgetSyncCoordinator.refreshWidgetNow(appWidgetId, "widget_resized")
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val app = context.applicationContext as? RainDroidApplication ?: return
        CoroutineScope(Dispatchers.IO).launch {
            appWidgetIds.forEach { id ->
                if (id != WidgetConfigRepository.DASHBOARD_WIDGET_ID) {
                    app.container.widgetConfigRepository.deleteConfig(id)
                }
            }
        }
    }
}

class FullDeckReceiver : BaseRainDroidWidgetReceiver(WidgetArchetype.FULL_DECK)
