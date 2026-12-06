package com.googlewidget.calendar.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Importance is a stored field, not a color picked from the event palette. */
enum class TaskPriority { LOW, NORMAL, HIGH }

/** How tasks order inside their due-date bucket. */
enum class TaskSort { PRIORITY, DATE, MANUAL }

/** A completed repeating task spawns its next occurrence with a fresh id. */
enum class TaskRecurrence { NONE, DAILY, WEEKLY, MONTHLY }

data class Subtask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val done: Boolean = false
)

/** A personal to-do. Dates are ISO yyyy-MM-dd so they stay readable in storage. */
data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val note: String = "",
    val dueDate: String? = null,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val archived: Boolean = false,
    val reminderAt: Long? = null,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val subtasks: List<Subtask> = emptyList(),
    val listName: String = "",
    val recurrence: TaskRecurrence = TaskRecurrence.NONE,
    /** Position inside a bucket when the user chooses manual ordering. */
    val sortOrder: Int = 0,
    /** Set when the task was ticked off, cleared when it is reopened. */
    val completedAt: Long? = null
)

/** What the editor produces. A null id means the task has not been saved yet. */
data class TaskDraft(
    val id: String?,
    val title: String,
    val note: String,
    val dueDate: String?,
    val reminderAt: Long?,
    val priority: TaskPriority,
    val subtasks: List<Subtask>,
    val listName: String,
    val recurrence: TaskRecurrence
)

enum class TaskFilter { ALL, TODAY, UPCOMING, NO_DATE, COMPLETED, HISTORY, ARCHIVED }

/**
 * Tasks live in one DataStore string-set entry each. Fields are escaped so a
 * title containing a separator or newline cannot corrupt the record. Older
 * six- and seven-field records decode with the new fields left at defaults.
 */
object TaskCodec {

    private const val SEPARATOR = '|'
    private const val ITEM_SEPARATOR = ';'
    private const val PART_SEPARATOR = ':'

    fun encode(task: TaskItem): String = listOf(
        task.id, task.title, task.note, task.dueDate.orEmpty(),
        if (task.done) "1" else "0", task.createdAt.toString(),
        if (task.archived) "1" else "0",
        task.reminderAt?.toString().orEmpty(),
        task.priority.name,
        encodeSubtasks(task.subtasks),
        task.listName,
        task.recurrence.name,
        task.sortOrder.toString(),
        task.completedAt?.toString().orEmpty()
    ).joinToString(SEPARATOR.toString()) { escape(it) }

    fun decode(raw: String): TaskItem? {
        val parts = split(raw, SEPARATOR)
        if (parts.size < 6) return null
        val id = parts[0]
        val title = parts[1]
        if (id.isBlank() || title.isBlank()) return null
        val priority = runCatching { TaskPriority.valueOf(parts.getOrNull(8).orEmpty()) }
            .getOrDefault(TaskPriority.NORMAL)
        val recurrence = runCatching { TaskRecurrence.valueOf(parts.getOrNull(11).orEmpty()) }
            .getOrDefault(TaskRecurrence.NONE)
        return TaskItem(
            id = id,
            title = title,
            note = parts[2],
            dueDate = parts[3].ifBlank { null },
            done = parts[4] == "1",
            createdAt = parts[5].toLongOrNull() ?: 0L,
            archived = parts.getOrNull(6) == "1",
            reminderAt = parts.getOrNull(7)?.toLongOrNull(),
            priority = priority,
            subtasks = decodeSubtasks(parts.getOrNull(9).orEmpty()),
            listName = parts.getOrNull(10).orEmpty(),
            recurrence = recurrence,
            sortOrder = parts.getOrNull(12)?.toIntOrNull() ?: 0,
            completedAt = parts.getOrNull(13)?.toLongOrNull()
        )
    }

    private fun encodeSubtasks(subtasks: List<Subtask>): String =
        subtasks.joinToString(ITEM_SEPARATOR.toString()) { subtask ->
            listOf(nestedEscape(subtask.id), nestedEscape(subtask.title), if (subtask.done) "1" else "0")
                .joinToString(PART_SEPARATOR.toString())
        }

    private fun decodeSubtasks(raw: String): List<Subtask> {
        if (raw.isBlank()) return emptyList()
        return split(raw, ITEM_SEPARATOR).mapNotNull { item ->
            val parts = split(item, PART_SEPARATOR)
            if (parts.size != 3 || parts[0].isBlank() || parts[1].isBlank()) {
                return@mapNotNull null
            }
            Subtask(
                id = nestedUnescape(parts[0]),
                title = nestedUnescape(parts[1]),
                done = parts[2] == "1"
            )
        }
    }

    /** Nested fields cannot reuse [escape]: the outer split would unescape them first. */
    private fun nestedEscape(value: String): String = buildString {
        value.forEach { char ->
            if (char in "%|;:\\\n\r") {
                append('%')
                append(char.code.toString(16).padStart(2, '0'))
            } else {
                append(char)
            }
        }
    }

    private fun nestedUnescape(value: String): String {
        val result = StringBuilder()
        var index = 0
        while (index < value.length) {
            if (value[index] == '%' && index + 2 < value.length) {
                val code = value.substring(index + 1, index + 3).toIntOrNull(16)
                if (code != null) {
                    result.append(code.toChar())
                    index += 3
                    continue
                }
            }
            result.append(value[index])
            index++
        }
        return result.toString()
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace(SEPARATOR.toString(), "\\|")
        .replace(ITEM_SEPARATOR.toString(), "\\;")
        .replace(PART_SEPARATOR.toString(), "\\:")
        .replace("\n", "\\n")
        .replace("\r", "\\r")

    private fun split(raw: String, separator: Char = SEPARATOR): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        raw.forEach { char ->
            when {
                escaped -> {
                    current.append(
                        when (char) {
                            'n' -> '\n'
                            'r' -> '\r'
                            else -> char
                        }
                    )
                    escaped = false
                }
                char == '\\' -> escaped = true
                char == separator -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(char)
            }
        }
        result.add(current.toString())
        return result
    }
}

/** Pure task ordering and filtering, shared by every screen. */
object TaskLogic {

    fun bucket(task: TaskItem, today: LocalDate): String {
        if (task.archived) return "Archived"
        if (task.done) return "Completed"
        val due = task.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return when {
            due == null -> "No date"
            due.isBefore(today) -> "Overdue"
            due == today -> "Today"
            else -> "Upcoming"
        }
    }

    private val bucketOrder =
        listOf("Overdue", "Today", "Upcoming", "No date", "Completed", "Archived")

    fun sort(
        tasks: List<TaskItem>,
        today: LocalDate,
        sortMode: TaskSort = TaskSort.PRIORITY
    ): List<TaskItem> {
        val byBucket = compareBy<TaskItem> { bucketOrder.indexOf(bucket(it, today)) }
        val dueKey: (TaskItem) -> String = { it.dueDate ?: "9999-12-31" }
        return when (sortMode) {
            TaskSort.PRIORITY -> tasks.sortedWith(
                byBucket.thenByDescending { it.priority.ordinal }
                    .thenBy(dueKey)
                    .thenByDescending { it.createdAt }
            )
            TaskSort.DATE -> tasks.sortedWith(
                byBucket.thenBy(dueKey)
                    .thenByDescending { it.priority.ordinal }
                    .thenByDescending { it.createdAt }
            )
            TaskSort.MANUAL -> tasks.sortedWith(
                byBucket.thenBy { it.sortOrder }
                    .thenByDescending { it.createdAt }
            )
        }
    }

    /** Chronological completion log. Records without a timestamp use creation time. */
    fun history(tasks: List<TaskItem>): List<TaskItem> =
        tasks.filter { it.done && !it.archived }
            .sortedByDescending { it.completedAt ?: it.createdAt }

    fun nextDueDate(task: TaskItem, today: LocalDate): String? {
        if (task.recurrence == TaskRecurrence.NONE) return task.dueDate
        val base = task.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
        val next = when (task.recurrence) {
            TaskRecurrence.DAILY -> base.plusDays(1)
            TaskRecurrence.WEEKLY -> base.plusWeeks(1)
            TaskRecurrence.MONTHLY -> base.plusMonths(1)
            TaskRecurrence.NONE -> base
        }
        return next.toString()
    }

    /** Moves the reminder's time of day to the new due date, including DST shifts. */
    fun nextReminderAt(
        task: TaskItem,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val at = task.reminderAt ?: return null
        if (task.recurrence == TaskRecurrence.NONE) return at
        val newDate = nextDueDate(task, today)?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: return at
        val local = Instant.ofEpochMilli(at).atZone(zone).toLocalDateTime()
        return local.withYear(newDate.year).withMonth(newDate.monthValue)
            .withDayOfMonth(newDate.dayOfMonth).atZone(zone).toInstant().toEpochMilli()
    }

    fun filter(
        tasks: List<TaskItem>,
        filter: TaskFilter,
        today: LocalDate,
        sortMode: TaskSort = TaskSort.PRIORITY,
        listName: String? = null
    ): List<TaskItem> {
        val active = tasks.filterNot { it.archived }
        val inList: (List<TaskItem>) -> List<TaskItem> = { list ->
            if (listName == null) list else list.filter { it.listName == listName }
        }
        if (filter == TaskFilter.HISTORY) return inList(history(tasks))
        return sort(
            when (filter) {
                // Already returned above; kept so the `when` stays exhaustive.
                TaskFilter.HISTORY -> inList(history(tasks))
                TaskFilter.ARCHIVED -> inList(tasks.filter { it.archived })
                TaskFilter.ALL -> inList(active)
                TaskFilter.TODAY -> inList(active.filter { bucket(it, today) == "Today" })
                TaskFilter.UPCOMING -> inList(active.filter { bucket(it, today) == "Upcoming" })
                TaskFilter.NO_DATE -> inList(active.filter { bucket(it, today) == "No date" })
                TaskFilter.COMPLETED -> inList(active.filter { it.done })
            },
            today,
            sortMode
        )
    }

    fun forDate(
        tasks: List<TaskItem>,
        date: LocalDate,
        sortMode: TaskSort = TaskSort.PRIORITY
    ): List<TaskItem> =
        sort(
            tasks.filterNot { it.archived }
                .filter { it.dueDate == date.toString() || it.dueDate == null },
            date,
            sortMode
        )

    fun matchesQuery(task: TaskItem, query: String): Boolean {
        if (query.isBlank()) return true
        return task.title.contains(query, true) ||
            task.note.contains(query, true) ||
            task.subtasks.any { it.title.contains(query, true) }
    }
}
