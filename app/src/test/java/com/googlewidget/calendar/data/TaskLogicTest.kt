package com.googlewidget.calendar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TaskLogicTest {

    private val today = LocalDate.of(2026, 11, 20)

    private fun task(
        title: String,
        due: String? = null,
        done: Boolean = false,
        created: Long = 0L,
        archived: Boolean = false,
        priority: TaskPriority = TaskPriority.NORMAL
    ) = TaskItem(
        id = title,
        title = title,
        dueDate = due,
        done = done,
        createdAt = created,
        archived = archived,
        priority = priority
    )

    @Test
    fun codec_roundTripsFieldsIncludingSeparatorsAndNewlines() {
        val original = TaskItem(
            id = "id|1",
            title = "Read\\write | draft\nnext line",
            note = "Note with | pipe",
            dueDate = "2026-11-21",
            done = true,
            createdAt = 12345L
        )
        val decoded = TaskCodec.decode(TaskCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun codec_rejectsMalformedRecords() {
        assertNull(TaskCodec.decode("only|three|fields"))
        assertNull(TaskCodec.decode("||note||0|1"))
    }

    @Test
    fun codec_readsOlderSixFieldRecordsAsActive() {
        val decoded = TaskCodec.decode("id|title|note|2026-11-20|1|123")
        assertEquals("title", decoded?.title)
        assertEquals(false, decoded?.archived)
    }

    @Test
    fun codec_roundTripsTheArchivedFlag() {
        val original = TaskItem(id = "a", title = "Archived task", archived = true)
        assertEquals(original, TaskCodec.decode(TaskCodec.encode(original)))
    }

    @Test
    fun archived_tasksLeaveEverydayListsAndGetTheirOwnBucket() {
        val archived = task("archived", "2026-11-20", archived = true)
        assertEquals("Archived", TaskLogic.bucket(archived, today))
        assertEquals(emptyList<String>(), TaskLogic.forDate(listOf(archived), today).map { it.title })
        assertEquals(
            emptyList<String>(),
            TaskLogic.filter(listOf(archived), TaskFilter.ALL, today).map { it.title }
        )
        assertEquals(
            emptyList<String>(),
            TaskLogic.filter(listOf(archived), TaskFilter.COMPLETED, today).map { it.title }
        )
        assertEquals(
            listOf("archived"),
            TaskLogic.filter(listOf(archived), TaskFilter.ARCHIVED, today).map { it.title }
        )
    }

    @Test
    fun codec_roundTripsPriorityReminderAndSubtasksWithSeparators() {
        val original = TaskItem(
            id = "x",
            title = "Plan | trip",
            note = "first line\nsecond line",
            dueDate = "2026-11-21",
            createdAt = 10L,
            priority = TaskPriority.HIGH,
            reminderAt = 1_763_000_000_000L,
            subtasks = listOf(
                Subtask(id = "s:1", title = "Book; flight: 9am", done = true),
                Subtask(id = "s2", title = "Pack", done = false)
            )
        )
        assertEquals(original, TaskCodec.decode(TaskCodec.encode(original)))
    }

    @Test
    fun codec_roundTripsListAndRecurrence() {
        val original = TaskItem(
            id = "l",
            title = "Standup | notes",
            dueDate = "2026-11-20",
            reminderAt = 1_763_000_000_000L,
            listName = "Work|Team",
            recurrence = TaskRecurrence.WEEKLY
        )
        assertEquals(original, TaskCodec.decode(TaskCodec.encode(original)))
    }

    @Test
    fun legacyRecordsDefaultToNoListAndNoRecurrence() {
        val decoded = TaskCodec.decode("id|title|note|2026-11-20|0|1")
        assertEquals("", decoded?.listName)
        assertEquals(TaskRecurrence.NONE, decoded?.recurrence)
    }

    @Test
    fun nextDueDate_advancesByTheChosenRecurrence() {
        val base = task("standup", "2026-11-20")
        assertEquals("2026-11-20", TaskLogic.nextDueDate(base, today))
        assertEquals(
            "2026-11-21",
            TaskLogic.nextDueDate(base.copy(recurrence = TaskRecurrence.DAILY), today)
        )
        assertEquals(
            "2026-11-27",
            TaskLogic.nextDueDate(base.copy(recurrence = TaskRecurrence.WEEKLY), today)
        )
        assertEquals(
            "2026-12-20",
            TaskLogic.nextDueDate(base.copy(recurrence = TaskRecurrence.MONTHLY), today)
        )
    }

    @Test
    fun nextReminderAt_keepsTheTimeOfDayOnTheNewDate() {
        val at = LocalDate.of(2026, 11, 20).atTime(9, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        val base = task("standup", "2026-11-20").copy(
            recurrence = TaskRecurrence.DAILY, reminderAt = at
        )
        assertEquals(
            LocalDate.of(2026, 11, 21).atTime(9, 30).toInstant(ZoneOffset.UTC).toEpochMilli(),
            TaskLogic.nextReminderAt(base, today, ZoneOffset.UTC)
        )
    }

    @Test
    fun filter_canRestrictToASingleList() {
        val work = task("work", "2026-11-20").copy(listName = "Work")
        val home = task("home", "2026-11-20").copy(listName = "Home")
        assertEquals(
            listOf("work"),
            TaskLogic.filter(listOf(work, home), TaskFilter.ALL, today, listName = "Work")
                .map { it.title }
        )
        assertEquals(2, TaskLogic.filter(listOf(work, home), TaskFilter.ALL, today).size)
    }

    @Test
    fun codec_roundTripsManualOrderAndCompletionTime() {
        val original = TaskItem(
            id = "o",
            title = "Ordered",
            dueDate = "2026-11-20",
            done = true,
            sortOrder = 7,
            completedAt = 1_764_000_000_000L
        )
        assertEquals(original, TaskCodec.decode(TaskCodec.encode(original)))
    }

    @Test
    fun legacyRecordsDefaultToZeroOrderAndNoCompletionTime() {
        val decoded = TaskCodec.decode("id|title|note|2026-11-20|0|1")
        assertEquals(0, decoded?.sortOrder)
        assertNull(decoded?.completedAt)
    }

    @Test
    fun sort_manualRespectsStoredOrderInsideEachBucket() {
        val tasks = listOf(
            task("third", "2026-11-20", created = 1).copy(sortOrder = 2),
            task("first", "2026-11-20", created = 2).copy(sortOrder = 0),
            task("second", "2026-11-20", created = 3).copy(sortOrder = 1)
        )
        assertEquals(
            listOf("first", "second", "third"),
            TaskLogic.sort(tasks, today, TaskSort.MANUAL).map { it.title }
        )
    }

    @Test
    fun history_isChronologicalAndFallsBackToCreationTime() {
        val older = task("older", done = true, created = 1).copy(completedAt = 100L)
        val newer = task("newer", done = true, created = 2).copy(completedAt = 200L)
        val noStamp = task("no stamp", done = true, created = 300L)
        val open = task("open")
        val archived = task("archived", done = true, created = 4).copy(archived = true)
        assertEquals(
            listOf("no stamp", "newer", "older"),
            TaskLogic.history(listOf(older, open, newer, noStamp, archived)).map { it.title }
        )
        assertEquals(
            listOf("no stamp", "newer", "older"),
            TaskLogic.filter(
                listOf(older, open, newer, noStamp), TaskFilter.HISTORY, today
            ).map { it.title }
        )
    }

    @Test
    fun sort_putsHighPriorityFirstAndDateModeUsesTheEarlierDueDate() {
        val sameDay = listOf(
            task("low", "2026-11-20", priority = TaskPriority.LOW, created = 3),
            task("high", "2026-11-20", priority = TaskPriority.HIGH, created = 1),
            task("normal", "2026-11-20", priority = TaskPriority.NORMAL, created = 2)
        )
        assertEquals(
            listOf("high", "normal", "low"),
            TaskLogic.sort(sameDay, today).map { it.title }
        )

        val overdue = listOf(
            task("later", "2026-11-19", priority = TaskPriority.HIGH),
            task("earlier", "2026-11-18", priority = TaskPriority.LOW)
        )
        assertEquals(
            listOf("earlier", "later"),
            TaskLogic.sort(overdue, today, TaskSort.DATE).map { it.title }
        )
    }

    @Test
    fun matchesQuery_searchesTitleNoteAndStepTitles() {
        val taskWithSteps = task("Write report").copy(
            note = "rough draft",
            subtasks = listOf(Subtask(title = "Collect figures"))
        )
        assertTrue(TaskLogic.matchesQuery(taskWithSteps, "figures"))
        assertTrue(TaskLogic.matchesQuery(taskWithSteps, "draft"))
        assertTrue(TaskLogic.matchesQuery(taskWithSteps, "REPORT"))
        assertEquals(false, TaskLogic.matchesQuery(taskWithSteps, "meeting"))
    }

    @Test
    fun bucket_classifiesByDueDateAndCompletion() {
        assertEquals("Overdue", TaskLogic.bucket(task("a", "2026-11-19"), today))
        assertEquals("Today", TaskLogic.bucket(task("b", "2026-11-20"), today))
        assertEquals("Upcoming", TaskLogic.bucket(task("c", "2026-11-22"), today))
        assertEquals("No date", TaskLogic.bucket(task("d"), today))
        assertEquals("Completed", TaskLogic.bucket(task("e", "2026-11-19", done = true), today))
    }

    @Test
    fun sort_putsOverdueFirstAndCompletedLast() {
        val sorted = TaskLogic.sort(
            listOf(
                task("done", "2026-11-19", done = true),
                task("no date"),
                task("later", "2026-11-25"),
                task("today", "2026-11-20"),
                task("late", "2026-11-18")
            ),
            today
        )
        assertEquals(listOf("late", "today", "later", "no date", "done"), sorted.map { it.title })
    }

    @Test
    fun filter_respectsTheSelectedBucket() {
        val tasks = listOf(
            task("late", "2026-11-18"),
            task("today", "2026-11-20"),
            task("later", "2026-11-25"),
            task("no date"),
            task("done", done = true)
        )
        assertEquals(listOf("today"), TaskLogic.filter(tasks, TaskFilter.TODAY, today).map { it.title })
        assertEquals(listOf("later"), TaskLogic.filter(tasks, TaskFilter.UPCOMING, today).map { it.title })
        assertEquals(listOf("no date"), TaskLogic.filter(tasks, TaskFilter.NO_DATE, today).map { it.title })
        assertEquals(listOf("done"), TaskLogic.filter(tasks, TaskFilter.COMPLETED, today).map { it.title })
        assertTrue(TaskLogic.filter(tasks, TaskFilter.ALL, today).size == 5)
    }

    @Test
    fun forDate_includesUndatedTasks() {
        val result = TaskLogic.forDate(
            listOf(task("today", "2026-11-20"), task("other", "2026-11-21"), task("undated")),
            today
        )
        assertEquals(setOf("today", "undated"), result.map { it.title }.toSet())
    }
}
