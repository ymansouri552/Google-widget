package com.googlewidget.calendar.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Opt-in daily nudge. Off by default so installing the app never prompts for notifications. */
data class TaskReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 8,
    val minute: Int = 0
)

object TaskReminderPreferences {

    private const val PREFS_NAME = "calendar_widget_task_reminder"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"

    private val _settings = MutableStateFlow(TaskReminderSettings())
    val settings: StateFlow<TaskReminderSettings> = _settings.asStateFlow()

    @Volatile
    private var loaded = false

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        val prefs = prefs(context)
        _settings.value = TaskReminderSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            hour = prefs.getInt(KEY_HOUR, 8).coerceIn(0, 23),
            minute = prefs.getInt(KEY_MINUTE, 0).coerceIn(0, 59)
        )
        loaded = true
    }

    fun get(context: Context): TaskReminderSettings {
        ensureLoaded(context)
        return _settings.value
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(enabled = enabled)
    }

    fun setTime(context: Context, hour: Int, minute: Int) {
        ensureLoaded(context)
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        prefs(context).edit().putInt(KEY_HOUR, h).putInt(KEY_MINUTE, m).apply()
        _settings.value = _settings.value.copy(hour = h, minute = m)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
