package com.googlewidget.calendar.ui.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.googlewidget.calendar.data.Subtask
import com.googlewidget.calendar.data.TaskDraft
import com.googlewidget.calendar.data.TaskFilter
import com.googlewidget.calendar.data.TaskItem
import com.googlewidget.calendar.data.TaskLogic
import com.googlewidget.calendar.data.TaskPriority
import com.googlewidget.calendar.data.TaskRecurrence
import com.googlewidget.calendar.data.TaskSort
import com.googlewidget.calendar.ui.theme.CalendarTheme
import com.googlewidget.calendar.ui.theme.LocalCalendarTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Collections
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TasksScreen(
    modifier: Modifier,
    tasks: List<TaskItem>,
    today: LocalDate,
    isLoading: Boolean,
    errorMessage: String?,
    availableLists: List<String>,
    onToggle: (String) -> Unit,
    onToggleSubtask: (String, String) -> Unit,
    onReorder: (List<String>) -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (TaskItem) -> Unit,
    onArchive: (String) -> Unit,
    onRestore: (String) -> Unit,
    onArchiveAllDone: () -> Unit
) {
    val theme = LocalCalendarTheme.current
    var filter by remember { mutableStateOf(TaskFilter.ALL) }
    var sortMode by remember { mutableStateOf(TaskSort.PRIORITY) }
    var query by remember { mutableStateOf("") }
    var selectedList by remember { mutableStateOf<String?>(null) }
    val active = tasks.filterNot { it.archived }
    val visible = TaskLogic.filter(tasks, filter, today, sortMode, selectedList)
        .filter { TaskLogic.matchesQuery(it, query) }
    val doneCount = active.count { it.done }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Spacer(Modifier.height(14.dp)) }

        item {
            NeonSectionTitle("My tasks", theme) {
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(theme.chipBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        "${active.size}", color = theme.todayCircleBg,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("$doneCount of ${active.size} done", color = theme.sub, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (active.isEmpty()) 0f else doneCount.toFloat() / active.size },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                color = theme.todayCircleBg,
                trackColor = theme.grid
            )
            if (doneCount > 0) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    modifier = Modifier.heightIn(min = 44.dp),
                    onClick = onArchiveAllDone
                ) { Text("Archive all done ($doneCount)", fontSize = 12.sp) }
            }
        }

        item { NeonSearchField(query, { query = it }, theme, placeholder = "Search tasks") }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Sort: ${sortLabel(sortMode)}",
                    color = theme.sub, fontSize = 12.sp
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    modifier = Modifier.heightIn(min = 44.dp),
                    onClick = {
                        sortMode = when (sortMode) {
                            TaskSort.PRIORITY -> TaskSort.DATE
                            TaskSort.DATE -> TaskSort.MANUAL
                            TaskSort.MANUAL -> TaskSort.PRIORITY
                        }
                    }
                ) {
                    Text(sortNextLabel(sortMode))
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(filterLabel(option), fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = theme.chipBg.copy(alpha = 0.6f),
                            labelColor = theme.chipText,
                            selectedContainerColor = theme.chipBg,
                            selectedLabelColor = theme.text
                        )
                    )
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf<String?>(null) + availableLists).forEach { list ->
                    FilterChip(
                        selected = selectedList == list,
                        onClick = { selectedList = list },
                        label = { Text(if (list == null) "All lists" else listLabel(list), fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = theme.chipBg.copy(alpha = 0.6f),
                            labelColor = theme.chipText,
                            selectedContainerColor = theme.chipBg,
                            selectedLabelColor = theme.text
                        )
                    )
                }
            }
        }

        when {
            errorMessage != null -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = theme.todayCol),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            errorMessage,
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            color = theme.text, fontSize = 13.sp
                        )
                    }
                }
            }
            isLoading && tasks.isEmpty() -> {
                item {
                    Box(
                        Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = theme.todayCircleBg)
                    }
                }
            }
            visible.isEmpty() -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = theme.todayCol),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            text = when {
                                query.isNotBlank() -> "No tasks match your search."
                                tasks.isEmpty() -> "No tasks yet. Use the + button to add one."
                                filter == TaskFilter.ARCHIVED -> "Nothing archived yet."
                                else -> "No tasks in this list."
                            },
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            color = theme.sub, fontSize = 13.sp
                        )
                    }
                }
            }
            else -> {
                items(visible, key = { it.id }) { task ->
                    Column {
                        Text(
                            if (filter == TaskFilter.HISTORY) {
                                completionLabel(task).ifBlank { "Completed" }
                            } else TaskLogic.bucket(task, today),
                            color = theme.sub, fontSize = 11.sp,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                        )
                        val bucket = TaskLogic.bucket(task, today)
                        fun move(direction: Int) {
                            if (sortMode != TaskSort.MANUAL) return
                            val ids = visible.filter { TaskLogic.bucket(it, today) == bucket }
                                .map { it.id }.toMutableList()
                            val from = ids.indexOf(task.id)
                            val to = from + direction
                            if (from < 0 || to !in ids.indices) return
                            Collections.swap(ids, from, to)
                            onReorder(ids)
                        }
                        TaskRow(
                            task, theme,
                            { onToggle(task.id) },
                            { subId -> onToggleSubtask(task.id, subId) },
                            { onDelete(task.id) },
                            { onEdit(task) },
                            { onArchive(task.id) },
                            { onRestore(task.id) },
                            if (sortMode == TaskSort.MANUAL) ({ move(-1) }) else null,
                            if (sortMode == TaskSort.MANUAL) ({ move(1) }) else null
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private fun filterLabel(filter: TaskFilter): String = when (filter) {
    TaskFilter.ALL -> "All"
    TaskFilter.TODAY -> "Today"
    TaskFilter.UPCOMING -> "Upcoming"
    TaskFilter.NO_DATE -> "No date"
    TaskFilter.COMPLETED -> "Completed"
    TaskFilter.HISTORY -> "History"
    TaskFilter.ARCHIVED -> "Archived"
}

private fun sortLabel(mode: TaskSort): String = when (mode) {
    TaskSort.PRIORITY -> "priority"
    TaskSort.DATE -> "date"
    TaskSort.MANUAL -> "manual"
}

private fun sortNextLabel(mode: TaskSort): String = when (mode) {
    TaskSort.PRIORITY -> "By date"
    TaskSort.DATE -> "By manual"
    TaskSort.MANUAL -> "By priority"
}

private fun completionLabel(task: TaskItem): String {
    val at = task.completedAt ?: return ""
    val date = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    return "Done $date"
}

private fun priorityLabel(priority: TaskPriority): String = when (priority) {
    TaskPriority.LOW -> "Low"
    TaskPriority.NORMAL -> "Normal"
    TaskPriority.HIGH -> "High"
}

private fun listLabel(name: String): String = name.ifBlank { "Inbox" }

private fun recurrenceLabel(recurrence: TaskRecurrence): String = when (recurrence) {
    TaskRecurrence.NONE -> ""
    TaskRecurrence.DAILY -> "Repeats daily"
    TaskRecurrence.WEEKLY -> "Repeats weekly"
    TaskRecurrence.MONTHLY -> "Repeats monthly"
}

private fun repeatOptionLabel(recurrence: TaskRecurrence): String = when (recurrence) {
    TaskRecurrence.NONE -> "Never"
    TaskRecurrence.DAILY -> "Daily"
    TaskRecurrence.WEEKLY -> "Weekly"
    TaskRecurrence.MONTHLY -> "Monthly"
}

private fun formatInstant(value: Long): String =
    Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()).toLocalDateTime()
        .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault()))

@Composable
private fun TaskRow(
    task: TaskItem,
    theme: CalendarTheme,
    onToggle: () -> Unit,
    onToggleSubtask: (String) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val dimmed = task.done || task.archived
    val stepsDone = task.subtasks.count { it.done }

    Column {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (dimmed) theme.chipBg.copy(alpha = 0.35f)
                    else theme.chipBg.copy(alpha = 0.75f)
                )
                .clickable(onClick = onEdit)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeonTaskCheckbox(checked = task.done, theme = theme, onClick = onToggle)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        task.title,
                        modifier = Modifier.weight(1f),
                        color = if (dimmed) theme.sub else theme.text,
                        fontSize = 14.sp,
                        textDecoration = if (dimmed) TextDecoration.LineThrough else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    NeonPriorityMark(task.priority, theme)
                }
                val detail = listOfNotNull(
                    task.note.ifBlank { null },
                    task.dueDate,
                    task.listName.ifBlank { null },
                    recurrenceLabel(task.recurrence).ifBlank { null },
                    if (task.done) completionLabel(task).ifBlank { null } else null
                ).joinToString("  ·  ")
                if (detail.isNotBlank()) NeonCaption(detail, theme)
                if (task.subtasks.isNotEmpty()) {
                    Text(
                        "$stepsDone of ${task.subtasks.size} steps",
                        color = theme.sub, fontSize = 11.sp
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            if (task.subtasks.isNotEmpty()) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        if (expanded) "Hide steps" else "Show steps",
                        tint = theme.sub, modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (onMoveUp != null) {
                IconButton(onClick = onMoveUp) {
                    Icon(Icons.Default.ArrowUpward, "Move up", tint = theme.sub,
                        modifier = Modifier.size(18.dp))
                }
            }
            if (onMoveDown != null) {
                IconButton(onClick = onMoveDown) {
                    Icon(Icons.Default.ArrowDownward, "Move down", tint = theme.sub,
                        modifier = Modifier.size(18.dp))
                }
            }
            when {
                task.archived -> {
                    IconButton(onClick = onRestore) {
                        Icon(Icons.Default.Unarchive, "Restore task", tint = theme.chipText,
                            modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, "Delete task", tint = theme.sub,
                            modifier = Modifier.size(18.dp))
                    }
                }
                task.done -> {
                    IconButton(onClick = onArchive) {
                        Icon(Icons.Default.Archive, "Archive task", tint = theme.chipText,
                            modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, "Delete task", tint = theme.sub,
                            modifier = Modifier.size(18.dp))
                    }
                }
                else -> {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, "Delete task", tint = theme.sub,
                            modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (expanded && task.subtasks.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(start = 44.dp, end = 8.dp, top = 2.dp, bottom = 6.dp)
            ) {
                task.subtasks.forEach { subtask ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.chipBg.copy(alpha = 0.4f))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeonTaskCheckbox(
                            checked = subtask.done,
                            theme = theme,
                            onClick = { onToggleSubtask(subtask.id) }
                        )
                        Text(
                            subtask.title,
                            color = if (subtask.done) theme.sub else theme.text,
                            fontSize = 13.sp,
                            textDecoration = if (subtask.done) TextDecoration.LineThrough else null,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TaskEditorDialog(
    task: TaskItem,
    availableLists: List<String>,
    onDismiss: () -> Unit,
    onSave: (TaskDraft) -> Unit
) {
    val context = LocalContext.current
    val theme = LocalCalendarTheme.current
    var title by remember { mutableStateOf(task.title) }
    var note by remember { mutableStateOf(task.note) }
    var due by remember { mutableStateOf(task.dueDate.orEmpty()) }
    var reminderAt by remember { mutableStateOf(task.reminderAt) }
    var priority by remember { mutableStateOf(task.priority) }
    var subtasks by remember { mutableStateOf(task.subtasks) }
    var listName by remember { mutableStateOf(task.listName) }
    var recurrence by remember { mutableStateOf(task.recurrence) }
    val selectedDate = runCatching { LocalDate.parse(due) }.getOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (task.title.isEmpty()) "New task" else "Edit task") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Title") }, singleLine = true,
                    isError = title.isBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Note") }, maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = selectedDate?.format(
                        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
                    ) ?: "No date",
                    onValueChange = {},
                    label = { Text("Due date") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().clickable {
                        val start = selectedDate ?: LocalDate.now()
                        DatePickerDialog(
                            context,
                            { _, year, month, day -> due = LocalDate.of(year, month + 1, day).toString() },
                            start.year, start.monthValue - 1, start.dayOfMonth
                        ).show()
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(modifier = Modifier.heightIn(min = 44.dp),
                        onClick = { due = LocalDate.now().toString() }) { Text("Today") }
                    TextButton(modifier = Modifier.heightIn(min = 44.dp),
                        onClick = { due = LocalDate.now().plusDays(1).toString() }) {
                        Text("Tomorrow")
                    }
                    TextButton(modifier = Modifier.heightIn(min = 44.dp),
                        onClick = { due = "" }) { Text("No date") }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = reminderAt?.let(::formatInstant) ?: "No reminder",
                    onValueChange = {},
                    label = { Text("Remind me at") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().clickable {
                        val start = reminderAt?.let {
                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime()
                        } ?: (selectedDate ?: LocalDate.now()).atTime(9, 0)
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                val picked = LocalDate.of(year, month + 1, day)
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        reminderAt = picked.atTime(hour, minute)
                                            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                    },
                                    start.hour, start.minute, false
                                ).show()
                            },
                            start.year, start.monthValue - 1, start.dayOfMonth
                        ).show()
                    }
                )
                if (reminderAt != null) {
                    TextButton(modifier = Modifier.heightIn(min = 44.dp),
                        onClick = { reminderAt = null }) { Text("Clear reminder") }
                }
                Spacer(Modifier.height(4.dp))
                Text("Priority", color = theme.sub, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { option ->
                        FilterChip(
                            selected = priority == option,
                            onClick = { priority = option },
                            label = { Text(priorityLabel(option), fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = theme.chipBg.copy(alpha = 0.6f),
                                labelColor = theme.chipText,
                                selectedContainerColor = theme.chipBg,
                                selectedLabelColor = theme.text
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = listName, onValueChange = { listName = it },
                    label = { Text("List") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (listOf("") + availableLists.filter { it.isNotBlank() }).distinct()
                        .forEach { option ->
                            FilterChip(
                                selected = listName == option,
                                onClick = { listName = option },
                                label = {
                                    Text(if (option.isBlank()) "Inbox" else option, fontSize = 12.sp)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = theme.chipBg.copy(alpha = 0.6f),
                                    labelColor = theme.chipText,
                                    selectedContainerColor = theme.chipBg,
                                    selectedLabelColor = theme.text
                                )
                            )
                        }
                }
                Spacer(Modifier.height(4.dp))
                Text("Repeat", color = theme.sub, fontSize = 12.sp)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskRecurrence.entries.forEach { option ->
                        FilterChip(
                            selected = recurrence == option,
                            onClick = { recurrence = option },
                            label = { Text(repeatOptionLabel(option), fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = theme.chipBg.copy(alpha = 0.6f),
                                labelColor = theme.chipText,
                                selectedContainerColor = theme.chipBg,
                                selectedLabelColor = theme.text
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Steps", color = theme.sub, fontSize = 12.sp)
                subtasks.forEachIndexed { index, subtask ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeonTaskCheckbox(
                            checked = subtask.done,
                            theme = theme,
                            onClick = {
                                subtasks = subtasks.mapIndexed { i, item ->
                                    if (i == index) item.copy(done = !item.done) else item
                                }
                            }
                        )
                        OutlinedTextField(
                            value = subtask.title,
                            onValueChange = { value ->
                                subtasks = subtasks.mapIndexed { i, item ->
                                    if (i == index) item.copy(title = value) else item
                                }
                            },
                            label = { Text("Step ${index + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            subtasks = subtasks.filterIndexed { i, _ -> i != index }
                        }) {
                            Icon(Icons.Default.Delete, "Remove step", tint = theme.sub)
                        }
                    }
                }
                TextButton(modifier = Modifier.heightIn(min = 44.dp), onClick = {
                    subtasks = subtasks + Subtask(title = "")
                }) { Text("Add step") }
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.heightIn(min = 44.dp),
                onClick = {
                    onSave(
                        TaskDraft(
                            id = task.id.takeIf { task.title.isNotBlank() },
                            title = title.trim(),
                            note = note.trim(),
                            dueDate = due.ifBlank { null },
                            reminderAt = reminderAt,
                            priority = priority,
                            subtasks = subtasks.map { it.copy(title = it.title.trim()) }
                                .filter { it.title.isNotBlank() },
                            listName = listName.trim(),
                            recurrence = recurrence
                        )
                    )
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = 44.dp),
                onClick = onDismiss) { Text("Cancel") }
        }
    )
}
