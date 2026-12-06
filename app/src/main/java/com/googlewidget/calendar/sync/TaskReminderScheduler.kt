package com.googlewidget.calendar.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.googlewidget.calendar.data.TaskRepository
import kotlinx.coroutines.flow.first

/**
 * Rebuilds one alarm per task with a future reminder time. Scheduled ids are
 * remembered so alarms for deleted or completed tasks can be cancelled too.
 */
object TaskReminderScheduler {

    const val ACTION_REMIND = "com.googlewidget.calendar.TASK_REMIND"
    const val EXTRA_TASK_TITLE = "task_title"
    const val CHANNEL_ID = "task_reminders"

    private const val PREFS_NAME = "task_reminder_alarms"
    private const val KEY_SCHEDULED_IDS = "scheduled_task_ids"
    private const val REQUEST_CODE_BASE = 20000
    private const val WINDOW_MS = 60_000L

    suspend fun rescheduleAll(context: Context) {
        val prefs = prefs(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        prefs.getStringSet(KEY_SCHEDULED_IDS, emptySet()).orEmpty().forEach { id ->
            alarmManager.cancel(pendingIntent(context, requestCode(id), null))
        }

        val now = System.currentTimeMillis()
        val upcoming = TaskRepository(context).tasks.first().filter {
            !it.done && !it.archived && it.reminderAt != null && it.reminderAt!! > now
        }
        upcoming.forEach { task ->
            setAlarm(
                alarmManager,
                pendingIntent(context, requestCode(task.id), task.title),
                task.reminderAt!!
            )
        }
        prefs.edit().putStringSet(KEY_SCHEDULED_IDS, upcoming.map { it.id }.toSet()).apply()
    }

    private fun setAlarm(alarmManager: AlarmManager, pendingIntent: PendingIntent, at: Long) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()
            ) {
                alarmManager.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent)
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    private fun requestCode(id: String): Int = REQUEST_CODE_BASE + (id.hashCode() and 0x7FFF)

    private fun pendingIntent(
        context: Context,
        requestCode: Int,
        title: String?
    ): PendingIntent {
        val intent = Intent(context, TaskReminderReceiver::class.java)
            .setAction(ACTION_REMIND)
        if (title != null) intent.putExtra(EXTRA_TASK_TITLE, title)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
