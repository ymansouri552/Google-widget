package com.googlewidget.calendar.sync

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
import androidx.core.content.ContextCompat
import com.googlewidget.calendar.R
import com.googlewidget.calendar.data.TaskRepository
import com.googlewidget.calendar.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Delivers the morning count and arms the alarm for the following day. */
class DailyTaskReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != DailyTaskReminderScheduler.ACTION_REMIND) {
            DailyTaskReminderScheduler.rescheduleIfEnabled(context)
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val today = LocalDate.now().toString()
                val remaining = TaskRepository(context).tasks.first().count {
                    !it.done && !it.archived && (it.dueDate == null || it.dueDate == today)
                }
                showNotification(context, remaining)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                DailyTaskReminderScheduler.rescheduleIfEnabled(context)
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, remaining: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                DailyTaskReminderScheduler.CHANNEL_ID,
                context.getString(R.string.daily_reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.daily_reminder_channel_description)
            }
            manager.createNotificationChannel(channel)
        }

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val message = if (remaining == 0) {
            context.getString(R.string.daily_reminder_all_clear)
        } else {
            context.resources.getQuantityString(
                R.plurals.daily_reminder_open_tasks, remaining, remaining
            )
        }

        val notification = NotificationCompat.Builder(context, DailyTaskReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_task_reminder)
            .setContentTitle(context.getString(R.string.daily_reminder_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(DailyTaskReminderScheduler.NOTIFICATION_ID, notification)
    }
}
