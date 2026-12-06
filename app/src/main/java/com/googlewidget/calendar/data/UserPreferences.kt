package com.googlewidget.calendar.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The name shown in the Today header. Blank means the greeting stays generic. */
object UserPreferences {

    private const val PREFS_NAME = "calendar_widget_user"
    private const val KEY_DISPLAY_NAME = "display_name"

    private val _displayName = MutableStateFlow("")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    @Volatile
    private var loaded = false

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        _displayName.value = prefs(context).getString(KEY_DISPLAY_NAME, "").orEmpty()
        loaded = true
    }

    fun getDisplayName(context: Context): String {
        ensureLoaded(context)
        return _displayName.value
    }

    fun setDisplayName(context: Context, name: String) {
        ensureLoaded(context)
        val normalized = name.trim().take(40)
        prefs(context).edit().putString(KEY_DISPLAY_NAME, normalized).apply()
        _displayName.value = normalized
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
