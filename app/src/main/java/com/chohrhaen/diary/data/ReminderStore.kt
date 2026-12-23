package com.chohrhaen.diary.data

import android.content.Context

/**
 * Event reminder offsets (v1.3.0) — kept locally in SharedPreferences keyed by event.id,
 * so events.memo text stays clean and no SQL change is needed.
 *
 * offsetMinutes:
 *   0    = 정각
 *   10   = 10분 전
 *   30   = 30분 전
 *   60   = 1시간 전
 *   1440 = 하루 전 (오전 9시)
 */
class ReminderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(eventId: String): Int? {
        if (eventId.isBlank()) return null
        val key = KEY_PREFIX + eventId
        if (!prefs.contains(key)) return null
        return prefs.getInt(key, -1).takeIf { it >= 0 }
    }

    fun set(eventId: String, offsetMinutes: Int) {
        if (eventId.isBlank()) return
        prefs.edit().putInt(KEY_PREFIX + eventId, offsetMinutes.coerceAtLeast(0)).apply()
    }

    fun remove(eventId: String) {
        if (eventId.isBlank()) return
        prefs.edit().remove(KEY_PREFIX + eventId).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    fun all(): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for ((k, v) in prefs.all) {
            if (k.startsWith(KEY_PREFIX) && v is Int && v >= 0) {
                out[k.removePrefix(KEY_PREFIX)] = v
            }
        }
        return out
    }

    companion object {
        private const val PREFS_NAME = "chohrhaen_reminders"
        private const val KEY_PREFIX = "reminder_"

        const val OFFSET_NONE = -1
        const val OFFSET_AT_TIME = 0
        const val OFFSET_10_MIN = 10
        const val OFFSET_30_MIN = 30
        const val OFFSET_1_HOUR = 60
        const val OFFSET_1_DAY_9AM = 1440

        val OPTIONS: List<Pair<String, Int>> = listOf(
            "알림 없음" to OFFSET_NONE,
            "정각" to OFFSET_AT_TIME,
            "10분 전" to OFFSET_10_MIN,
            "30분 전" to OFFSET_30_MIN,
            "1시간 전" to OFFSET_1_HOUR,
            "하루 전 (오전 9시)" to OFFSET_1_DAY_9AM
        )

        fun labelFor(offset: Int): String = when (offset) {
            OFFSET_AT_TIME -> "정각"
            OFFSET_10_MIN -> "10분 전"
            OFFSET_30_MIN -> "30분 전"
            OFFSET_1_HOUR -> "1시간 전"
            OFFSET_1_DAY_9AM -> "하루 전 (오전 9시)"
            else -> if (offset > 0) "${offset}분 전" else ""
        }
    }
}
