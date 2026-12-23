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
import com.chohrhaen.diary.data.DayOccurrence
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.KoreanHolidays
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.data.SpanPosition
import com.chohrhaen.diary.data.expandEventsByDate
import java.time.LocalDate
import java.time.YearMonth

/**
 * Classic AppWidgetProvider + RemoteViews monthly calendar widget (v1.2.0 — Samsung Calendar style).
 *
 * 42 static cells (cell_0..cell_41) with two event pill slots each (cell_N_ev1 / cell_N_ev2):
 *   - Day number (adjacent month days dimmed)
 *   - Up to 2 rounded color pills showing the event title (white bold text, 1 line, ellipsis)
 *   - 3+ events → first title + "+N" pill
 *   - Floating "+" button (widget_add_btn) opens the app directly to the add-event dialog
 *
 * Settings tab → "위젯 꾸미기": 글자 크기(widgetFontScale), 테마(widgetTheme: light/dark/system),
 * 배경 투명도(widgetBgAlpha: 100/85/70) 를 SharedPreferences 에서 읽어 위젯에 반영한다.
 * Event pill color comes from `color_tag` ("태그|#RRGGBB" or legacy tag) — parsed by ColorPalette.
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

        // 다크(차콜) 팔레트 — 삼성 캘린더 스타일의 여백 있는 다크 그리드
        private const val DARK_BG_HEX = "#1F1B22"
        private const val DARK_TODAY_TEXT_HEX = "#1F1B22"
        private const val DARK_PRIMARY_TEXT_HEX = "#F6EDF2"
        private const val DARK_SECONDARY_TEXT_HEX = "#B7A7B2"
        private const val DARK_ACCENT_ROSE_HEX = "#FF8FB1"
        private const val DARK_SATURDAY_HEX = "#8FB2F0"

        // 라이트(크림) 팔레트
        private const val LIGHT_ACCENT_ROSE_HEX = "#F06292"
        private const val LIGHT_PRIMARY_TEXT_HEX = "#4A3B42"
        private const val LIGHT_SECONDARY_TEXT_HEX = "#9A8A92"
        private const val LIGHT_SATURDAY_HEX = "#7E9BD6"
        private const val LIGHT_BG_HEX = "#FFFDFB"

        // v1.3.0: 공휴일 날짜 색 (빨강/로즈)
        private const val DARK_HOLIDAY_HEX = "#FF8A9B"
        private const val LIGHT_HOLIDAY_HEX = "#D9405C"

        private const val CHROME_DP = 6 + 6 + 24 + 15 // root padding + header + weekday row

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_calendar)
            val today = LocalDate.now()
            val store = SettingsStore(context)
            val settings = store.load()
            val offset = store.widgetMonthOffset()
            val displayedMonth = YearMonth.from(today).plusMonths(offset.toLong())
            val data = DiaryRepository.readSnapshot(context)
            val events = data.events.filter { !it.deleted }
            // v1.5.0: multi-day events appear on every covered day so bars connect across cells
            val occurrencesByDate = expandEventsByDate(events)

            val options = manager.getAppWidgetOptions(widgetId)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)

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
            val dimTarget = Color.parseColor(if (isDark) DARK_BG_HEX else LIGHT_BG_HEX)
            val holidayColor = Color.parseColor(if (isDark) DARK_HOLIDAY_HEX else LIGHT_HOLIDAY_HEX)

            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context, openAddEvent = false))

            views.setTextViewText(R.id.widget_month_title, "${displayedMonth.year}년 ${displayedMonth.monthValue}월")
            views.setTextViewTextSize(R.id.widget_month_title, TypedValue.COMPLEX_UNIT_SP, 13f * fontScale)
            views.setTextColor(R.id.widget_month_title, primaryText)
            views.setOnClickPendingIntent(R.id.widget_month_title, broadcastPendingIntent(context, ACTION_RESET_MONTH, 101))

            views.setInt(R.id.widget_prev, "setBackgroundResource", navBtnRes)
            views.setTextViewTextSize(R.id.widget_prev, TypedValue.COMPLEX_UNIT_SP, 14f * fontScale)
            views.setTextColor(R.id.widget_prev, if (isDark) primaryText else accentRose)
            views.setOnClickPendingIntent(R.id.widget_prev, broadcastPendingIntent(context, ACTION_PREV_MONTH, 102))

            views.setInt(R.id.widget_next, "setBackgroundResource", navBtnRes)
            views.setTextViewTextSize(R.id.widget_next, TypedValue.COMPLEX_UNIT_SP, 14f * fontScale)
            views.setTextColor(R.id.widget_next, if (isDark) primaryText else accentRose)
            views.setOnClickPendingIntent(R.id.widget_next, broadcastPendingIntent(context, ACTION_NEXT_MONTH, 103))

            // 플로팅 + 버튼 → 앱 캘린더 탭 + 일정 추가 다이얼로그
            views.setInt(
                R.id.widget_add_btn,
                "setBackgroundResource",
                if (isDark) R.drawable.widget_add_btn_dark else R.drawable.widget_add_btn
            )
            views.setTextColor(R.id.widget_add_btn, if (isDark) accentRose else Color.WHITE)
            views.setTextViewTextSize(R.id.widget_add_btn, TypedValue.COMPLEX_UNIT_SP, (17f * fontScale).coerceAtMost(18f))
            views.setOnClickPendingIntent(R.id.widget_add_btn, openAppPendingIntent(context, openAddEvent = true))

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

            // 5주 안에 끝나는 달은 6번째 주를 숨겨서 삼성 캘린더처럼 시원한 여백 확보
            val weekRows = if (startOffset + daysInMonth <= 35) 5 else 6
            val sixthRowId = res.getIdentifier("widget_week_row_5", "id", pkg)
            if (sixthRowId != 0) {
                views.setViewVisibility(sixthRowId, if (weekRows == 5) View.GONE else View.VISIBLE)
            }

            val availableDp = (minHeightDp - CHROME_DP).coerceAtLeast(110)
            val rowHeightDp = availableDp / weekRows
            // 한 칸에 날짜(18dp) + 알약 2줄(약 11dp×2)이 들어갈 높이가 될 때만 2번째 알약 표시
            // v1.3.0: 공휴일 이름 라벨 — 칸 높이가 충분할 때만 표시(알약과 겹치지 않게)
            val showHolidayLabel = rowHeightDp >= 30
            val secondPillMinDp = (40f * fontScale).toInt().coerceAtLeast(32) + if (showHolidayLabel) 9 else 0
            val showSecondPill = rowHeightDp >= secondPillMinDp

            val dayTextSize = 10f * fontScale
            val pillTextSize = 7f * fontScale
            val holidayTextSize = 5.5f * fontScale

            for (cellIndex in 0 until CELL_COUNT) {
                val dayId = res.getIdentifier("cell_$cellIndex", "id", pkg)
                val ev1Id = res.getIdentifier("cell_${cellIndex}_ev1", "id", pkg)
                val ev2Id = res.getIdentifier("cell_${cellIndex}_ev2", "id", pkg)
                val holId = res.getIdentifier("cell_${cellIndex}_hol", "id", pkg)
                if (dayId == 0 || ev1Id == 0 || ev2Id == 0) continue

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
                    views.setViewVisibility(ev1Id, View.GONE)
                    views.setViewVisibility(ev2Id, View.GONE)
                    if (holId != 0) views.setViewVisibility(holId, View.GONE)
                    continue
                }

                val dateStr = date.toString()
                val inDisplayedMonth = date.monthValue == displayedMonth.monthValue && date.year == displayedMonth.year
                val dow = date.dayOfWeek.value % 7
                val isToday = dateStr == todayStr
                val holidayName = KoreanHolidays.nameFor(dateStr)

                views.setTextViewText(dayId, date.dayOfMonth.toString())
                views.setTextViewTextSize(dayId, TypedValue.COMPLEX_UNIT_SP, dayTextSize)
                if (isToday) {
                    if (isDark) {
                        views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_today_dark)
                        views.setTextColor(dayId, Color.parseColor(DARK_TODAY_TEXT_HEX))
                    } else {
                        views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_today)
                        views.setTextColor(dayId, Color.WHITE)
                    }
                } else {
                    views.setInt(dayId, "setBackgroundResource", R.drawable.widget_day_normal)
                    val baseColor = when {
                        holidayName != null -> holidayColor
                        dow == 0 -> accentRose
                        dow == 6 -> saturdayColor
                        else -> primaryText
                    }
                    val color = if (inDisplayedMonth) baseColor else blendWith(baseColor, dimTarget, 0.5f)
                    views.setTextColor(dayId, color)
                }

                // v1.3.0: 공휴일 짧은 이름 (예: 설날 · 어린이날 · 추석 · 대체공휴일 · 크리스마스)
                if (holId != 0) {
                    if (holidayName != null && showHolidayLabel) {
                        views.setTextViewText(holId, holidayName)
                        views.setTextViewTextSize(holId, TypedValue.COMPLEX_UNIT_SP, holidayTextSize)
                        views.setTextColor(
                            holId,
                            if (inDisplayedMonth) holidayColor else blendWith(holidayColor, dimTarget, 0.5f)
                        )
                        views.setViewVisibility(holId, View.VISIBLE)
                    } else {
                        views.setViewVisibility(holId, View.GONE)
                    }
                }

                // 이전/다음 달 칸에도 일정 알약을 그대로 보여줘요 (삼성 캘린더처럼)
                val dayOccurrences = occurrencesByDate[dateStr].orEmpty()

                if (dayOccurrences.isEmpty()) {
                    views.setViewVisibility(ev1Id, View.GONE)
                    views.setViewVisibility(ev2Id, View.GONE)
                } else {
                    val first = dayOccurrences.first()
                    bindPill(views, ev1Id, first, pillTextSize, muted = !inDisplayedMonth)
                    if (dayOccurrences.size > 1 && showSecondPill) {
                        if (dayOccurrences.size > 2) {
                            bindMorePill(views, ev2Id, "+${dayOccurrences.size - 1}", pillTextSize)
                        } else {
                            bindPill(views, ev2Id, dayOccurrences[1], pillTextSize, muted = !inDisplayedMonth)
                        }
                    } else {
                        views.setViewVisibility(ev2Id, View.GONE)
                    }
                }
            }

            manager.updateAppWidget(widgetId, views)
        }

        private fun bindPill(
            views: RemoteViews,
            pillId: Int,
            occurrence: DayOccurrence,
            textSizeSp: Float,
            muted: Boolean
        ) {
            val event = occurrence.event
            val drawableId = resolvePillDrawable(event.colorTag, occurrence.position)
            val hex = ColorPalette.pillHex(event.colorTag)
            val textHex = ColorPalette.textColorForHex(hex)
            views.setTextViewText(pillId, event.title)
            views.setTextViewTextSize(pillId, TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            views.setInt(pillId, "setBackgroundResource", drawableId)
            val textColor = Color.parseColor(textHex)
            views.setTextColor(pillId, if (muted) blendWith(textColor, Color.parseColor("#FFFDFB"), 0.28f) else textColor)
            views.setViewVisibility(pillId, View.VISIBLE)
        }

        private fun bindMorePill(views: RemoteViews, pillId: Int, label: String, textSizeSp: Float) {
            views.setTextViewText(pillId, label)
            views.setTextViewTextSize(pillId, TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            views.setInt(pillId, "setBackgroundResource", R.drawable.widget_pill_more)
            views.setTextColor(pillId, Color.WHITE)
            views.setViewVisibility(pillId, View.VISIBLE)
        }

        /** v1.5.0: continuous bar drawables — rounded left on START, flat MIDDLE, rounded right on END. */
        private fun resolvePillDrawable(colorTag: String, position: SpanPosition): Int {
            val key = ColorPalette.parseColorTag(colorTag).colorKey
            val suffix = when (position) {
                SpanPosition.START -> "_start"
                SpanPosition.MIDDLE -> "_mid"
                SpanPosition.END -> "_end"
                SpanPosition.SINGLE -> ""
            }
            return when (key + suffix) {
                "green" -> R.drawable.widget_pill_green
                "pink" -> R.drawable.widget_pill_pink
                "coral" -> R.drawable.widget_pill_coral
                "blue" -> R.drawable.widget_pill_blue
                "purple" -> R.drawable.widget_pill_purple
                "orange" -> R.drawable.widget_pill_orange
                "teal" -> R.drawable.widget_pill_teal
                "gray" -> R.drawable.widget_pill_gray
                "green_start" -> R.drawable.widget_pill_green_start
                "pink_start" -> R.drawable.widget_pill_pink_start
                "coral_start" -> R.drawable.widget_pill_coral_start
                "blue_start" -> R.drawable.widget_pill_blue_start
                "purple_start" -> R.drawable.widget_pill_purple_start
                "orange_start" -> R.drawable.widget_pill_orange_start
                "teal_start" -> R.drawable.widget_pill_teal_start
                "gray_start" -> R.drawable.widget_pill_gray_start
                "green_mid" -> R.drawable.widget_pill_green_mid
                "pink_mid" -> R.drawable.widget_pill_pink_mid
                "coral_mid" -> R.drawable.widget_pill_coral_mid
                "blue_mid" -> R.drawable.widget_pill_blue_mid
                "purple_mid" -> R.drawable.widget_pill_purple_mid
                "orange_mid" -> R.drawable.widget_pill_orange_mid
                "teal_mid" -> R.drawable.widget_pill_teal_mid
                "gray_mid" -> R.drawable.widget_pill_gray_mid
                "green_end" -> R.drawable.widget_pill_green_end
                "pink_end" -> R.drawable.widget_pill_pink_end
                "coral_end" -> R.drawable.widget_pill_coral_end
                "blue_end" -> R.drawable.widget_pill_blue_end
                "purple_end" -> R.drawable.widget_pill_purple_end
                "orange_end" -> R.drawable.widget_pill_orange_end
                "teal_end" -> R.drawable.widget_pill_teal_end
                "gray_end" -> R.drawable.widget_pill_gray_end
                else -> R.drawable.widget_pill_gray
            }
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

        private fun blendWith(color: Int, target: Int, ratio: Float): Int {
            val r = ratio.coerceIn(0f, 1f)
            val red = (Color.red(color) * (1f - r) + Color.red(target) * r).toInt().coerceIn(0, 255)
            val green = (Color.green(color) * (1f - r) + Color.green(target) * r).toInt().coerceIn(0, 255)
            val blue = (Color.blue(color) * (1f - r) + Color.blue(target) * r).toInt().coerceIn(0, 255)
            return Color.rgb(red, green, blue)
        }

        private fun openAppPendingIntent(context: Context, openAddEvent: Boolean): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_CALENDAR)
                if (openAddEvent) putExtra(MainActivity.EXTRA_OPEN_ADD_EVENT, true)
            }
            return PendingIntent.getActivity(
                context,
                if (openAddEvent) 104 else 100,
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
