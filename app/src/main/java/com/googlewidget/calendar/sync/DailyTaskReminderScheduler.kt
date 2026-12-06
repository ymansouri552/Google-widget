package com.googlewidget.calendar.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.googlewidget.calendar.data.TaskReminderPreferences
import com.googlewidget.calendar.data.TaskReminderSettings
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * One-shot daily alarm that re-arms itself after it fires. A repeating alarm
 * drifts under Doze, so the receiver picks the next day fresh each time.
 */
object DailyTaskReminderScheduler {

    const val ACTION_REMIND = "com.googlewidget.calendar.REMIND_DAILY_TASKS"
    const val CHANNEL_ID = "daily_tasks"
    const val NOTIFICATION_ID = 1801

    private const val REQUEST_CODE = 9201
    private const val WINDOW_MS = 60_000L

    /** First strictly-future occurrence of [settings]' wall-clock time. */
    fun nextTriggerAt(
        settings: TaskReminderSettings,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val now = Instant.ofEpochMilli(nowMillis)
        val local = ZonedDateTime.ofInstant(now, zone)
        var next = local.toLocalDate().atTime(settings.hour, settings.minute).atZone(zone)
        if (!next.toInstant().isAfter(now)) next = next.plusDays(1)
        return next.toInstant().toEpochMilli()
    }

    fun rescheduleIfEnabled(context: Context) {
        TaskReminderPreferences.ensureLoaded(context)
        schedule(context, TaskReminderPreferences.get(context))
    }

    fun schedule(context: Context, settings: TaskReminderSettings) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = pendingIntent(context)
        if (!settings.enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val triggerAt = nextTriggerAt(settings, System.currentTimeMillis())
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, WINDOW_MS, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, DailyTaskReminderReceiver::class.java).setAction(ACTION_REMIND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
