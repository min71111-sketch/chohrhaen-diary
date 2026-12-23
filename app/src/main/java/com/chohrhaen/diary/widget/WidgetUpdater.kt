package com.chohrhaen.diary.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

object WidgetUpdater {
    fun updateAll(context: Context) {
        try {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, CalendarWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (id in ids) {
                try {
                    CalendarWidgetProvider.updateWidget(appContext, manager, id)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }
}
