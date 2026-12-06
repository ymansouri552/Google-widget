package com.googlewidget.calendar.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID

/** Room-backed task storage. The public API is unchanged from the DataStore version. */
class TaskRepository(private val context: Context) {

    private val dao = TaskDatabase.get(context).taskDao()
    private val writeMutex = Mutex()

    val tasks: Flow<List<TaskItem>> = flow {
        migrateOnce()
        emitAll(dao.observeAll().map { rows -> rows.map { it.toTaskItem() } })
    }

    suspend fun add(draft: TaskDraft) {
        val title = draft.title.trim()
        if (title.isBlank()) return
        update { list ->
            val nextOrder = (list.maxOfOrNull { it.sortOrder } ?: -1) + 1
            list + TaskItem(
                title = title,
                note = draft.note.trim(),
                dueDate = draft.dueDate,
                reminderAt = draft.reminderAt,
                priority = draft.priority,
                subtasks = draft.subtasks,
                listName = draft.listName,
                recurrence = draft.recurrence,
                sortOrder = nextOrder
            )
        }
    }

    suspend fun update(draft: TaskDraft) {
        val id = draft.id ?: return
        val title = draft.title.trim()
        if (title.isBlank()) return
        update { list ->
            list.map {
                if (it.id == id) it.copy(
                    title = title,
                    note = draft.note.trim(),
                    dueDate = draft.dueDate,
                    reminderAt = draft.reminderAt,
                    priority = draft.priority,
                    subtasks = draft.subtasks,
                    listName = draft.listName,
                    recurrence = draft.recurrence
                ) else it
            }
        }
    }

    suspend fun toggle(id: String) {
        val today = LocalDate.now()
        val at = System.currentTimeMillis()
        update { list ->
            val nextInstances = mutableListOf<TaskItem>()
            val updated = list.map { task ->
                if (task.id != id) {
                    task
                } else {
                    val done = !task.done
                    if (done && task.recurrence != TaskRecurrence.NONE) {
                        nextInstances += task.copy(
                            id = UUID.randomUUID().toString(),
                            dueDate = TaskLogic.nextDueDate(task, today),
                            done = false,
                            createdAt = at,
                            archived = false,
                            reminderAt = TaskLogic.nextReminderAt(task, today),
                            subtasks = task.subtasks.map { it.copy(done = false) },
                            sortOrder = (list.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                            completedAt = null
                        )
                    }
                    task.copy(done = done, completedAt = if (done) at else null)
                }
            }
            updated + nextInstances
        }
    }

    suspend fun toggleSubtask(taskId: String, subtaskId: String) {
        update { list ->
            list.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        subtasks = task.subtasks.map {
                            if (it.id == subtaskId) it.copy(done = !it.done) else it
                        }
                    )
                } else task
            }
        }
    }

    suspend fun setArchived(id: String, archived: Boolean) {
        setArchivedForIds(listOf(id), archived)
    }

    suspend fun setArchivedForIds(ids: List<String>, archived: Boolean) {
        if (ids.isEmpty()) return
        update { list ->
            list.map {
                if (it.id in ids) it.copy(archived = archived) else it
            }
        }
    }

    /** Applies a caller-supplied order to the given ids; ties keep creation order. */
    suspend fun reorder(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        val ranks = orderedIds.withIndex().associate { it.value to it.index }
        update { list ->
            list.map {
                if (it.id in ranks) it.copy(sortOrder = ranks.getValue(it.id)) else it
            }
        }
    }

    /** Reinserts an exact record for Undo, keeping its id and all child data. */
    suspend fun restore(task: TaskItem) {
        update { list -> if (list.any { it.id == task.id }) list else list + task }
    }

    suspend fun delete(id: String) {
        update { list -> list.filterNot { it.id == id } }
    }

    private suspend fun update(transform: (List<TaskItem>) -> List<TaskItem>) =
        writeMutex.withLock {
            migrateOnce()
            val current = dao.all().map { it.toTaskItem() }
            dao.replaceAll(transform(current).map { it.toRow() })
        }

    private suspend fun migrateOnce() = migrationMutex.withLock {
        if (migrationPrefs.getBoolean(KEY_MIGRATED, false)) return@withLock
        val legacy = LegacyTaskStore.read(context)
        if (dao.count() == 0 && legacy.isNotEmpty()) {
            dao.replaceAll(legacy.map { it.toRow() })
        }
        migrationPrefs.edit().putBoolean(KEY_MIGRATED, true).apply()
    }

    private val migrationPrefs by lazy {
        context.applicationContext.getSharedPreferences("task_migration", Context.MODE_PRIVATE)
    }

    companion object {
        private const val KEY_MIGRATED = "datastore_to_room_v1"
        private val migrationMutex = Mutex()
    }
}

private fun TaskWithSubtasks.toTaskItem() = TaskItem(
    id = task.id,
    title = task.title,
    note = task.note,
    dueDate = task.dueDate,
    done = task.done,
    createdAt = task.createdAt,
    archived = task.archived,
    reminderAt = task.reminderAt,
    priority = runCatching { TaskPriority.valueOf(task.priority) }
        .getOrDefault(TaskPriority.NORMAL),
    subtasks = subtasks.sortedBy { it.position }.map {
        Subtask(id = it.id, title = it.title, done = it.done)
    },
    listName = task.listName,
    recurrence = runCatching { TaskRecurrence.valueOf(task.recurrence) }
        .getOrDefault(TaskRecurrence.NONE),
    sortOrder = task.sortOrder,
    completedAt = task.completedAt
)

private fun TaskItem.toRow() = TaskWithSubtasks(
    task = TaskEntity(
        id = id,
        title = title,
        note = note,
        dueDate = dueDate,
        done = done,
        createdAt = createdAt,
        archived = archived,
        reminderAt = reminderAt,
        priority = priority.name,
        listName = listName,
        recurrence = recurrence.name,
        sortOrder = sortOrder,
        completedAt = completedAt
    ),
    subtasks = subtasks.mapIndexed { index, subtask ->
        SubtaskEntity(
            id = subtask.id,
            taskId = id,
            title = subtask.title,
            done = subtask.done,
            position = index
        )
    }
)
