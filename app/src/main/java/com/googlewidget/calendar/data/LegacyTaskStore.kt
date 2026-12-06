package com.googlewidget.calendar.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** Read-only access to the pre-Room task store. Never written to again. */
private val Context.legacyTaskDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_tasks"
)

object LegacyTaskStore {

    private val key = stringSetPreferencesKey("tasks_v1")

    suspend fun read(context: Context): List<TaskItem> {
        val prefs = context.legacyTaskDataStore.data.first()
        return (prefs[key] ?: emptySet()).mapNotNull(TaskCodec::decode)
    }
}
