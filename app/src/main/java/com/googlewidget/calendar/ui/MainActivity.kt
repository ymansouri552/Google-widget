package com.googlewidget.calendar.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.googlewidget.calendar.ui.app.AppScreen
import com.googlewidget.calendar.ui.theme.GoogleWidgetTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val launchRequest = MutableStateFlow(
        LaunchRequest(id = 0, taskId = null, addTask = false, notes = false)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launchRequest.value = LaunchRequest.from(intent, nextId())
        setContent {
            GoogleWidgetTheme {
                val request by launchRequest.collectAsState()
                AppScreen(launchRequest = request)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchRequest.value = LaunchRequest.from(intent, nextId())
    }

    private fun nextId(): Int = launchRequest.value.id + 1

    companion object {
        /** Widget row tap: open the editor for this task. */
        const val EXTRA_TASK_ID = "task_widget_task_id"
        /** Widget plus button: open the new-task editor. */
        const val EXTRA_ADD_TASK = "task_widget_add"
        /** Widget overflow link: open the Notes tab. */
        const val EXTRA_NOTES = "task_widget_notes"
    }
}

/** A numbered request so a second widget tap is handled even with the app open. */
data class LaunchRequest(
    val id: Int,
    val taskId: String?,
    val addTask: Boolean,
    val notes: Boolean
) {
    companion object {
        fun from(intent: Intent?, id: Int) = LaunchRequest(
            id = id,
            taskId = intent?.getStringExtra(MainActivity.EXTRA_TASK_ID),
            addTask = intent?.getBooleanExtra(MainActivity.EXTRA_ADD_TASK, false) == true,
            notes = intent?.getBooleanExtra(MainActivity.EXTRA_NOTES, false) == true
        )
    }
}
