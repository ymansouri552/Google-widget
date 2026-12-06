package com.googlewidget.calendar.sync

import com.googlewidget.calendar.data.TaskReminderSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class DailyTaskReminderSchedulerTest {

    private val zone = ZoneOffset.UTC

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDate.of(2026, 11, day).atTime(hour, minute).toInstant(zone).toEpochMilli()

    @Test
    fun nextTriggerAt_usesTheSameDayWhenTheTimeIsStillAhead() {
        val settings = TaskReminderSettings(enabled = true, hour = 8, minute = 30)
        assertEquals(at(20, 8, 30), DailyTaskReminderScheduler.nextTriggerAt(settings, at(20, 7, 0), zone))
    }

    @Test
    fun nextTriggerAt_rollsToTomorrowAtTheExactBoundary() {
        val settings = TaskReminderSettings(enabled = true, hour = 8, minute = 30)
        assertEquals(at(21, 8, 30), DailyTaskReminderScheduler.nextTriggerAt(settings, at(20, 8, 30), zone))
        assertEquals(at(21, 8, 30), DailyTaskReminderScheduler.nextTriggerAt(settings, at(20, 9, 0), zone))
    }

    @Test
    fun nextTriggerAt_handlesLateEveningTimesAcrossMidnight() {
        val settings = TaskReminderSettings(enabled = true, hour = 23, minute = 45)
        assertEquals(at(21, 23, 45), DailyTaskReminderScheduler.nextTriggerAt(settings, at(20, 23, 46), zone))
    }

    @Test
    fun nextTriggerAt_returnsAnInstantAfterNow() {
        val settings = TaskReminderSettings(enabled = true, hour = 0, minute = 0)
        val now = at(20, 23, 59)
        val next = DailyTaskReminderScheduler.nextTriggerAt(settings, now, zone)
        assert(Instant.ofEpochMilli(next).isAfter(Instant.ofEpochMilli(now)))
    }
}
