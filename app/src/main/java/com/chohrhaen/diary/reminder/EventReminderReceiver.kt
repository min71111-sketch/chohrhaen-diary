package com.chohrhaen.diary.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.chohrhaen.diary.MainActivity
import com.chohrhaen.diary.R
import com.chohrhaen.diary.data.DiaryEvent
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.ReminderStore
import java.time.LocalDate

/**
 * Shows the event reminder notification when the AlarmManager alarm fires (v1.3.0).
 */
class EventReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_EVENT_REMINDER) return
        val eventId = intent.getStringExtra(ReminderScheduler.EXTRA_EVENT_ID) ?: return
        val appContext = context.applicationContext

        val event = DiaryRepository.readSnapshot(appContext).events.firstOrNull { it.id == eventId && !it.deleted }
        val title = event?.title?.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra(ReminderScheduler.EXTRA_TITLE).orEmpty()
        if (title.isBlank()) return

        ensureChannel(appContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val offset = intent.getIntExtra(ReminderScheduler.EXTRA_OFFSET, ReminderStore.OFFSET_AT_TIME)
        val whenText = whenTextFor(event, offset)
        val offsetText = ReminderStore.labelFor(offset)
        val body = listOf(whenText, offsetText).filter { it.isNotBlank() }.joinToString(" · ")

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_CALENDAR)
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            ReminderScheduler.requestCodeFor(eventId) + 17,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bigText = if (!event?.memo.isNullOrBlank()) "$body\n${event?.memo}" else body

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_heart)
            .setContentTitle("♥ $title")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(ReminderScheduler.requestCodeFor(eventId), notification)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private fun whenTextFor(event: DiaryEvent?, offset: Int): String {
        if (event == null) return ""
        val time = event.time.trim()
        return try {
            val date = LocalDate.parse(event.date.trim())
            val dateLabel = "${date.monthValue}월 ${date.dayOfMonth}일"
            if (offset >= ReminderStore.OFFSET_1_DAY_9AM) {
                "내일 ($dateLabel${if (time.isNotBlank()) " $time" else ""})"
            } else if (time.isNotBlank()) {
                "$dateLabel $time"
            } else {
                dateLabel
            }
        } catch (_: Exception) {
            event.date
        }
    }

    companion object {
        const val CHANNEL_ID = "chohrhaen_reminders"
        const val CHANNEL_NAME = "초르핸일기장♥ 일정 알림"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "일정 알림 (정각 · 10분 전 · 30분 전 · 1시간 전 · 하루 전 오전 9시)"
            }
            manager.createNotificationChannel(channel)
        }
    }
}
