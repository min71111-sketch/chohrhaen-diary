package com.chohrhaen.diary.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.chohrhaen.diary.MainActivity
import com.chohrhaen.diary.R
import com.chohrhaen.diary.data.ColorPalette
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.SettingsStore
import java.time.LocalDate
import java.time.YearMonth

/**
 * Classic AppWidgetProvider + RemoteViews monthly calendar widget (4x3+, resizable).
 * Uses 42 static cells (cell_0..cell_41 + cell_N_event) so no RemoteViewsService is needed.
 * Tapping the widget opens the app on the Calendar tab; ‹ › change month; title resets to this month.
 */
class CalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            try {
                updateWidget(context, appWidgetManager, widgetId)
            } catch (_: Exception) {
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        try {
            updateWidget(context, appWidgetManager, appWidgetId)
        } catch (_: Exception) {
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV_MONTH -> {
                val store = SettingsStore(context)
                store.setWidgetMonthOffset(store.widgetMonthOffset() - 1)
                WidgetUpdater.updateAll(context)
            }
            ACTION_NEXT_MONTH -> {
                val store = SettingsStore(context)
                store.setWidgetMonthOffset(store.widgetMonthOffset() + 1)
                WidgetUpdater.updateAll(context)
            }
            ACTION_RESET_MONTH -> {
                SettingsStore(context).setWidgetMonthOffset(0)
                WidgetUpdater.updateAll(context)
            }
        }
    }

    companion object {
        const val ACTION_PREV_MONTH = "com.chohrhaen.diary.widget.ACTION_PREV_MONTH"
        const val ACTION_NEXT_MONTH = "com.chohrhaen.diary.widget.ACTION_NEXT_MONTH"
        const val ACTION_RESET_MONTH = "com.chohrhaen.diary.widget.ACTION_RESET_MONTH"
        private const val CELL_COUNT = 42

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_calendar)
            val today = LocalDate.now()
            val offset = SettingsStore(context).widgetMonthOffset()
            val displayedMonth = YearMonth.from(today).plusMonths(offset.toLong())
            val data = DiaryRepository.readSnapshot(context)
            val events = data.events.filter { !it.deleted }
            val eventsByDate = events.groupBy { it.date }

            val options = manager.getAppWidgetOptions(widgetId)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
            val showFooter = minHeightDp >= 220
            views.setViewVisibility(R.id.widget_footer, if (showFooter) View.VISIBLE else View.GONE)

            views.setTextViewText(R.id.widget_month_title, "♡ ${displayedMonth.year}년 ${displayedMonth.monthValue}월")
            views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
            views.setOnClickPendingIntent(R.id.widget_month_title, broadcastPendingIntent(context, ACTION_RESET_MONTH, 101))
            views.setOnClickPendingIntent(R.id.widget_prev, broadcastPendingIntent(context, ACTION_PREV_MONTH, 102))
            views.setOnClickPendingIntent(R.id.widget_next, broadcastPendingIntent(context, ACTION_NEXT_MONTH, 103))

            val firstOfMonth = displayedMonth.atDay(1)
            val startOffset = firstOfMonth.dayOfWeek.value % 7
            val daysInMonth = displayedMonth.lengthOfMonth()
            val prevMonth = displayedMonth.minusMonths(1)
            val nextMonth = displayedMonth.plusMonths(1)
            val todayStr = today.toString()
            val rose = Color.parseColor("#F06292")
            val weekendBlue = Color.parseColor("#7E9BD6")
            val textDark = Color.parseColor("#4A3B42")
            val res = context.resources
            val pkg = context.packageName

            for (cellIndex in 0 until CELL_COUNT) {
                val dayId = res.getIdentifier("cell_$cellIndex", "id", pkg)
                val eventId = res.getIdentifier("cell_${cellIndex}_event", "id", pkg)
                if (dayId == 0 || eventId == 0) continue

                val dayNum = cellIndex - startOffset + 1
                val date: LocalDate? = when {
                    dayNum in 1..daysInMonth -> displayedMonth.atDay(dayNum)
                    dayNum < 1 -> {
                        val d = prevMonth.lengthOfMonth() + dayNum
                        if (d >= 1) prevMonth.atDay(d) else null
                    }
                    else -> {
                        val d = dayNum - daysInMonth
                        if (d <= nextMonth.lengthOfMonth()) nextMonth.atDay(d) else null
                    }
                }
                if (date == null) {
                    views.setTextViewText(dayId, "")
                    views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_normal)
                    views.setTextViewText(eventId, "")
                    views.setViewVisibility(eventId, View.INVISIBLE)
                    continue
                }

                val dateStr = date.toString()
                val inDisplayedMonth = date.monthValue == displayedMonth.monthValue && date.year == displayedMonth.year
                val dow = date.dayOfWeek.value % 7
                val isToday = dateStr == todayStr

                views.setTextViewText(dayId, date.dayOfMonth.toString())
                views.setTextViewTextSize(dayId, TypedValue.COMPLEX_UNIT_DIP, 10f)
                if (isToday) {
                    views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_today)
                    views.setTextColor(dayId, Color.WHITE)
                } else {
                    views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_normal)
                    val baseColor = when (dow) {
                        0 -> rose
                        6 -> weekendBlue
                        else -> textDark
                    }
                    val color = if (inDisplayedMonth) baseColor else blendWithWhite(baseColor, 0.45f)
                    views.setTextColor(dayId, color)
                }

                val dayEvents = if (inDisplayedMonth) {
                    eventsByDate[dateStr].orEmpty().sortedBy { it.time }
                } else {
                    emptyList()
                }

                if (dayEvents.isNotEmpty()) {
                    val first = dayEvents.first()
                    val label = if (dayEvents.size > 1) {
                        "${first.title.take(3)} +${dayEvents.size - 1}"
                    } else {
                        first.title.take(4)
                    }
                    views.setTextViewText(eventId, label)
                    views.setTextViewTextSize(eventId, TypedValue.COMPLEX_UNIT_DIP, 7f)
                    views.setTextColor(eventId, Color.parseColor(ColorPalette.tagColorHex(first.colorTag)))
                    views.setViewVisibility(eventId, View.VISIBLE)
                } else {
                    views.setTextViewText(eventId, "")
                    views.setViewVisibility(eventId, View.INVISIBLE)
                }
            }

            if (showFooter) {
                val upcoming = events
                    .filter { it.date >= todayStr }
                    .sortedWith(compareBy({ it.date }, { it.time }))
                    .take(2)
                val footerText = if (upcoming.isEmpty()) {
                    "다가오는 일정이 없어요 ♥"
                } else {
                    upcoming.joinToString("\n") { event ->
                        val date = parseDate(event.date)
                        val label = when {
                            date == null -> event.date
                            date == today -> "오늘"
                            date == today.plusDays(1) -> "내일"
                            else -> "${date.monthValue}/${date.dayOfMonth}"
                        }
                        "$label ♥ ${event.title.take(14)}"
                    }
                }
                views.setTextViewText(R.id.widget_events_list, footerText)
            }

            manager.updateAppWidget(widgetId, views)
        }

        private fun parseDate(value: String): LocalDate? {
            return try {
                LocalDate.parse(value)
            } catch (_: Exception) {
                null
            }
        }

        private fun blendWithWhite(color: Int, whiteRatio: Float): Int {
            val ratio = whiteRatio.coerceIn(0f, 1f)
            val r = (Color.red(color) * (1f - ratio) + 255f * ratio).toInt().coerceIn(0, 255)
            val g = (Color.green(color) * (1f - ratio) + 255f * ratio).toInt().coerceIn(0, 255)
            val b = (Color.blue(color) * (1f - ratio) + 255f * ratio).toInt().coerceIn(0, 255)
            return Color.rgb(r, g, b)
        }

        private fun openAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_CALENDAR)
            }
            return PendingIntent.getActivity(
                context,
                100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun broadcastPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, CalendarWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
