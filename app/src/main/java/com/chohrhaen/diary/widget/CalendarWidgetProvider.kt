package com.chohrhaen.diary.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.chohrhaen.diary.MainActivity
import com.chohrhaen.diary.R
import com.chohrhaen.diary.data.AppSettings
import com.chohrhaen.diary.data.ColorPalette
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.SettingsStore
import java.time.LocalDate
import java.time.YearMonth

/**
 * Classic AppWidgetProvider + RemoteViews monthly calendar widget (4x3+, resizable).
 * Uses 42 static cells (cell_0..cell_41 + cell_N_event) so no RemoteViewsService is needed.
 * Tapping the widget opens the app on the Calendar tab; ‹ › change month; title resets to this month.
 *
 * Settings tab → "위젯 꾸미기": 글자 크기(widgetFontScale), 테마(widgetTheme: light/dark/system),
 * 배경 투명도(widgetBgAlpha: 100/85/70) 를 SharedPreferences 에서 읽어 위젯에 반영한다.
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

        // 다크(차콜) 팔레트 — 파스텔 핑크 아이덴티티 유지, 눈이 편안한 톤
        private const val DARK_BG_HEX = "#1F1B22"
        private const val DARK_PRIMARY_TEXT_HEX = "#F6EDF2"
        private const val DARK_SECONDARY_TEXT_HEX = "#B7A7B2"
        private const val DARK_ACCENT_ROSE_HEX = "#FF8FB1"
        private const val DARK_SATURDAY_HEX = "#8FB2F0"

        // 라이트(크림) 팔레트 — 기존 색 그대로
        private const val LIGHT_ACCENT_ROSE_HEX = "#F06292"
        private const val LIGHT_PRIMARY_TEXT_HEX = "#4A3B42"
        private const val LIGHT_SECONDARY_TEXT_HEX = "#9A8A92"
        private const val LIGHT_SATURDAY_HEX = "#7E9BD6"
        private const val LIGHT_FOOTER_TITLE_HEX = "#FF9EB5"

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_calendar)
            val today = LocalDate.now()
            val store = SettingsStore(context)
            val settings = store.load()
            val offset = store.widgetMonthOffset()
            val displayedMonth = YearMonth.from(today).plusMonths(offset.toLong())
            val data = DiaryRepository.readSnapshot(context)
            val events = data.events.filter { !it.deleted }
            val eventsByDate = events.groupBy { it.date }

            val options = manager.getAppWidgetOptions(widgetId)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
            val showFooter = minHeightDp >= 220
            views.setViewVisibility(R.id.widget_footer, if (showFooter) View.VISIBLE else View.GONE)

            // ---- 위젯 꾸미기 설정: 글자 크기 · 테마 · 배경 투명도 ----
            val fontScale = AppSettings.normalizeFontScale(settings.widgetFontScale)
            val isDark = when (AppSettings.normalizeTheme(settings.widgetTheme)) {
                AppSettings.WIDGET_THEME_DARK -> true
                AppSettings.WIDGET_THEME_LIGHT -> false
                else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
            val bgAlpha = AppSettings.normalizeAlpha(settings.widgetBgAlpha)
            val bgRes = widgetBackgroundRes(isDark, bgAlpha)
            val navBtnRes = if (isDark) R.drawable.widget_nav_btn_dark else R.drawable.widget_nav_btn

            val accentRose = Color.parseColor(if (isDark) DARK_ACCENT_ROSE_HEX else LIGHT_ACCENT_ROSE_HEX)
            val saturdayColor = Color.parseColor(if (isDark) DARK_SATURDAY_HEX else LIGHT_SATURDAY_HEX)
            val primaryText = Color.parseColor(if (isDark) DARK_PRIMARY_TEXT_HEX else LIGHT_PRIMARY_TEXT_HEX)
            val secondaryText = Color.parseColor(if (isDark) DARK_SECONDARY_TEXT_HEX else LIGHT_SECONDARY_TEXT_HEX)
            val dimTarget = Color.parseColor(if (isDark) DARK_BG_HEX else "#FFFFFF")
            val footerTitleColor = if (isDark) accentRose else Color.parseColor(LIGHT_FOOTER_TITLE_HEX)

            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            views.setTextViewText(R.id.widget_month_title, "♡ ${displayedMonth.year}년 ${displayedMonth.monthValue}월")
            views.setTextViewTextSize(R.id.widget_month_title, TypedValue.COMPLEX_UNIT_SP, 13f * fontScale)
            views.setTextColor(R.id.widget_month_title, accentRose)
            views.setOnClickPendingIntent(R.id.widget_month_title, broadcastPendingIntent(context, ACTION_RESET_MONTH, 101))

            views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
            views.setInt(R.id.widget_prev, "setBackgroundResource", navBtnRes)
            views.setTextViewTextSize(R.id.widget_prev, TypedValue.COMPLEX_UNIT_SP, 14f * fontScale)
            views.setTextColor(R.id.widget_prev, accentRose)
            views.setOnClickPendingIntent(R.id.widget_prev, broadcastPendingIntent(context, ACTION_PREV_MONTH, 102))
            views.setInt(R.id.widget_next, "setBackgroundResource", navBtnRes)
            views.setTextViewTextSize(R.id.widget_next, TypedValue.COMPLEX_UNIT_SP, 14f * fontScale)
            views.setTextColor(R.id.widget_next, accentRose)
            views.setOnClickPendingIntent(R.id.widget_next, broadcastPendingIntent(context, ACTION_NEXT_MONTH, 103))

            val res = context.resources
            val pkg = context.packageName

            // 요일 헤더 (일~토) 색·크기
            for (dow in 0 until 7) {
                val weekdayId = res.getIdentifier("widget_weekday_$dow", "id", pkg)
                if (weekdayId == 0) continue
                views.setTextViewTextSize(weekdayId, TypedValue.COMPLEX_UNIT_SP, 9f * fontScale)
                views.setTextColor(
                    weekdayId,
                    when (dow) {
                        0 -> accentRose
                        6 -> saturdayColor
                        else -> secondaryText
                    }
                )
            }

            val firstOfMonth = displayedMonth.atDay(1)
            val startOffset = firstOfMonth.dayOfWeek.value % 7
            val daysInMonth = displayedMonth.lengthOfMonth()
            val prevMonth = displayedMonth.minusMonths(1)
            val nextMonth = displayedMonth.plusMonths(1)
            val todayStr = today.toString()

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
                views.setTextViewTextSize(dayId, TypedValue.COMPLEX_UNIT_SP, 10f * fontScale)
                if (isToday) {
                    views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_today)
                    views.setTextColor(dayId, Color.WHITE)
                } else {
                    views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_normal)
                    val baseColor = when (dow) {
                        0 -> accentRose
                        6 -> saturdayColor
                        else -> primaryText
                    }
                    val color = if (inDisplayedMonth) baseColor else blendWith(baseColor, dimTarget, 0.45f)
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
                    views.setTextViewTextSize(eventId, TypedValue.COMPLEX_UNIT_SP, 7f * fontScale)
                    views.setTextColor(eventId, Color.parseColor(ColorPalette.tagColorHex(first.colorTag)))
                    views.setViewVisibility(eventId, View.VISIBLE)
                } else {
                    views.setTextViewText(eventId, "")
                    views.setViewVisibility(eventId, View.INVISIBLE)
                }
            }

            // 하단 "다가오는 일정" 영역 글자 크기·색
            views.setTextViewTextSize(R.id.widget_footer_title, TypedValue.COMPLEX_UNIT_SP, 8f * fontScale)
            views.setTextColor(R.id.widget_footer_title, footerTitleColor)
            views.setTextViewTextSize(R.id.widget_events_list, TypedValue.COMPLEX_UNIT_SP, 8f * fontScale)
            views.setTextColor(R.id.widget_events_list, primaryText)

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

        private fun widgetBackgroundRes(isDark: Boolean, alpha: Int): Int {
            return if (isDark) {
                when {
                    alpha <= AppSettings.WIDGET_ALPHA_CLEAR -> R.drawable.widget_bg_dark_70
                    alpha <= AppSettings.WIDGET_ALPHA_SOFT -> R.drawable.widget_bg_dark_85
                    else -> R.drawable.widget_bg_dark_100
                }
            } else {
                when {
                    alpha <= AppSettings.WIDGET_ALPHA_CLEAR -> R.drawable.widget_bg_light_70
                    alpha <= AppSettings.WIDGET_ALPHA_SOFT -> R.drawable.widget_bg_light_85
                    else -> R.drawable.widget_bg_light_100
                }
            }
        }

        private fun parseDate(value: String): LocalDate? {
            return try {
                LocalDate.parse(value)
            } catch (_: Exception) {
                null
            }
        }

        private fun blendWith(color: Int, target: Int, ratio: Float): Int {
            val r = ratio.coerceIn(0f, 1f)
            val red = (Color.red(color) * (1f - r) + Color.red(target) * r).toInt().coerceIn(0, 255)
            val green = (Color.green(color) * (1f - r) + Color.green(target) * r).toInt().coerceIn(0, 255)
            val blue = (Color.blue(color) * (1f - r) + Color.blue(target) * r).toInt().coerceIn(0, 255)
            return Color.rgb(red, green, blue)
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
