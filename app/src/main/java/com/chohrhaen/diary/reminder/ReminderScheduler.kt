package com.chohrhaen.diary.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.chohrhaen.diary.data.DiaryEvent
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.ReminderStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Schedules event reminders with AlarmManager (v1.3.0).
 * - Android 12+ without SCHEDULE_EXACT_ALARM permission → falls back to inexact setAndAllowWhileIdle
 *   (never crashes; may arrive a few minutes late when the phone is in Doze).
 * - Reminders whose trigger time has already passed are simply canceled.
 */
object ReminderScheduler {
    const val ACTION_EVENT_REMINDER = "com.chohrhaen.diary.reminder.ACTION_EVENT_REMINDER"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_OFFSET = "extra_offset"

    private const val DEFAULT_REMINDER_HOUR = 9
    private const val DEFAULT_REMINDER_MINUTE = 0

    /** Re-syncs every stored reminder with the current events (cancel removed/deleted events). */
    fun rescheduleAll(context: Context) {
        val appContext = context.applicationContext
        try {
            val store = ReminderStore(appContext)
            val data = DiaryRepository.readSnapshot(appContext)
            val byId = data.events.filter { !it.deleted }.associateBy { it.id }
            val saved = store.all()
            for ((eventId, offset) in saved) {
                val event = byId[eventId]
                if (event == null) {
                    cancel(appContext, eventId)
                    store.remove(eventId)
                } else {
                    schedule(appContext, event, offset)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun schedule(context: Context, event: DiaryEvent, offsetMinutes: Int) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(appContext, event.id, event.title, offsetMinutes)
        val triggerAt = computeTriggerMillis(event, offsetMinutes)
        if (triggerAt == null || triggerAt <= System.currentTimeMillis()) {
            try {
                alarmManager.cancel(pi)
            } catch (_: Exception) {
            }
            return
        }
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    fun cancel(context: Context, eventId: String) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            alarmManager.cancel(buildPendingIntent(appContext, eventId, "", 0))
        } catch (_: Exception) {
        }
    }

    /** Milliseconds (epoch) when the notification should fire, or null when the date is invalid. */
    fun computeTriggerMillis(event: DiaryEvent, offsetMinutes: Int): Long? {
        val date = try {
            LocalDate.parse(event.date.trim())
        } catch (_: Exception) {
            return null
        }
        val zone = ZoneId.systemDefault()
        return if (offsetMinutes >= ReminderStore.OFFSET_1_DAY_9AM) {
            // 하루 전 (오전 9시) — regardless of the event time
            LocalDateTime.of(date.minusDays(1), LocalTime.of(DEFAULT_REMINDER_HOUR, DEFAULT_REMINDER_MINUTE))
                .atZone(zone).toInstant().toEpochMilli()
        } else {
            val time = parseTimeOrNull(event.time) ?: LocalTime.of(DEFAULT_REMINDER_HOUR, DEFAULT_REMINDER_MINUTE)
            LocalDateTime.of(date, time).minusMinutes(offsetMinutes.toLong().coerceAtLeast(0L))
                .atZone(zone).toInstant().toEpochMilli()
        }
    }

    private fun parseTimeOrNull(text: String?): LocalTime? {
        val value = text?.trim().orEmpty()
        if (value.isEmpty()) return null
        val match = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$").find(value) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        return try {
            LocalTime.of(hour, minute)
        } catch (_: Exception) {
            null
        }
    }

    private fun buildPendingIntent(
        context: Context,
        eventId: String,
        title: String,
        offsetMinutes: Int
    ): PendingIntent {
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            action = ACTION_EVENT_REMINDER
            putExtra(EXTRA_EVENT_ID, eventId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_OFFSET, offsetMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(eventId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun requestCodeFor(eventId: String): Int = eventId.hashCode()
}
