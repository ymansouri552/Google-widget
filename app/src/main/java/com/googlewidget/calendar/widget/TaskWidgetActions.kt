package com.googlewidget.calendar.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.googlewidget.calendar.data.TaskRepository
import com.googlewidget.calendar.sync.TaskReminderScheduler

/** Ticking a box in the widget goes through the same repository path as the app. */
class TaskWidgetToggleAction : ActionCallback {

    companion object {
        val KEY_TASK_ID = ActionParameters.Key<String>("task_widget_task_id")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[KEY_TASK_ID] ?: return
        TaskRepository(context).toggle(taskId)
        TaskReminderScheduler.rescheduleAll(context)
        TaskListGlanceWidget().updateAll(context)
    }
}
