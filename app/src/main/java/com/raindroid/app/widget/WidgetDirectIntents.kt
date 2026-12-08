package com.raindroid.app.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import com.raindroid.app.ui.canvas.WidgetCanvasActivity
import com.raindroid.app.ui.command.CommandPaletteActivity
import com.raindroid.app.ui.popup.CardDetailPopupActivity
import com.raindroid.app.ui.popup.DeckPopupActivity
import com.raindroid.app.ui.popup.MediaHubPopupActivity

/**
 * Direct PendingIntent.getActivity builders for Glance tiles.
 * Eliminates Broadcast -> Coroutine -> startActivity latency on One UI / Android 17
 * while falling back to ActionCallback when appContext is null (pure JVM unit tests).
 */
object WidgetDirectIntents {

    fun openCardDetail(
        appContext: Context?,
        moduleType: WidgetModuleType,
        appWidgetId: Int,
        tileId: String,
    ): Action {
        if (appContext != null) {
            val intent = CardDetailPopupActivity.createIntent(
                context = appContext,
                moduleTypeName = moduleType.name,
                appWidgetId = appWidgetId,
                tileId = tileId,
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return actionStartActivity(intent)
        }
        return actionRunCallback<OpenCardDetailPopupActionCallback>(
            actionParametersOf(
                WidgetActionKeys.MODULE_TYPE to moduleType.name,
                WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                WidgetActionKeys.TILE_ID to tileId,
            ),
        )
    }

    fun openMediaHub(appContext: Context?, appWidgetId: Int, tileId: String = ""): Action {
        if (appContext != null) {
            val intent = MediaHubPopupActivity.createIntent(appContext, appWidgetId, tileId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return actionStartActivity(intent)
        }
        return actionRunCallback<OpenMediaHubActionCallback>(
            actionParametersOf(
                WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                WidgetActionKeys.TILE_ID to tileId,
            ),
        )
    }

    fun openCommandPalette(appContext: Context?, appWidgetId: Int = 0, tileId: String = ""): Action {
        if (appContext != null) {
            val intent = CommandPaletteActivity.createIntent(appContext, appWidgetId, tileId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return actionStartActivity(intent)
        }
        return actionRunCallback<OpenCommandPaletteActionCallback>(
            actionParametersOf(
                WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                WidgetActionKeys.TILE_ID to tileId,
            ),
        )
    }

    fun openSmartFolder(
        appContext: Context?,
        folderId: String,
        appWidgetId: Int,
        tileId: String = "",
    ): Action {
        if (appContext != null) {
            val intent = DeckPopupActivity.createIntent(
                context = appContext,
                folderId = folderId,
                appWidgetId = appWidgetId,
                tileId = tileId,
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return actionStartActivity(intent)
        }
        return actionRunCallback<OpenSmartFolderPopupActionCallback>(
            actionParametersOf(
                WidgetActionKeys.FOLDER_ID to folderId,
                WidgetActionKeys.APP_WIDGET_ID to appWidgetId,
                WidgetActionKeys.TILE_ID to tileId,
            ),
        )
    }

    fun openWidgetCanvas(appContext: Context?, appWidgetId: Int): Action {
        if (appContext != null) {
            val intent = WidgetCanvasActivity.createIntent(appContext, appWidgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return actionStartActivity(intent)
        }
        return actionRunCallback<OpenWidgetCanvasActionCallback>(
            actionParametersOf(WidgetActionKeys.APP_WIDGET_ID to appWidgetId),
        )
    }

    fun launchApp(appContext: Context?, packageName: String, activityName: String = ""): Action {
        if (appContext != null && packageName.isNotBlank()) {
            val direct = if (activityName.isNotBlank()) {
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = ComponentName(packageName, activityName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                appContext.packageManager.getLaunchIntentForPackage(packageName)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (direct != null) return actionStartActivity(direct)
        }
        return actionRunCallback<LaunchAppActionCallback>(
            actionParametersOf(
                WidgetActionKeys.PACKAGE_NAME to packageName,
                WidgetActionKeys.ACTIVITY_NAME to activityName,
            ),
        )
    }
}
