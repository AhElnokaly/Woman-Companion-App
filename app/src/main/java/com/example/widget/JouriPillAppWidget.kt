package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.example.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Dedicated slim 4x1 capsule pill widget for quick status, water, and voice logging.
 */
class JouriPillAppWidget : AppWidgetProvider() {

    companion object {
        private const val TAG = "JouriPillWidget"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snapshot = WomanCompanionAppWidget.loadSnapshot(appContext)
                for (id in appWidgetIds) {
                    val views = WomanCompanionAppWidget.bindPillViews(
                        context = appContext,
                        appWidgetId = id,
                        snapshot = snapshot,
                        opacityPercent = 96
                    )
                    appWidgetManager.updateAppWidget(id, views)
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Error updating pill widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
