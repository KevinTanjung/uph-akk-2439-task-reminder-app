package edu.uph.learn.taskreminder

import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.ui.dashboard.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssignmentPresentationTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val now = Instant.parse("2026-11-30T12:00:00Z").toEpochMilli()
    private fun task(due: String) = Assignment("id", "student", "Report", "Mobile",
        dueDate = Instant.parse(due).toEpochMilli(), updatedAt = 1L)

    @Test fun statusesUseLocalDatesAndElapsedDeadlines() {
        assertEquals(DashboardAssignmentStatus.DUE_TODAY, task("2026-11-30T16:00:00Z").deadlineStatus(now, zone))
        assertEquals(DashboardAssignmentStatus.DUE_TOMORROW, task("2026-11-30T17:00:00Z").deadlineStatus(now, zone))
        assertEquals(DashboardAssignmentStatus.OVERDUE, task("2026-11-30T12:00:00Z").deadlineStatus(now, zone))
        assertEquals(DashboardAssignmentStatus.UPCOMING, task("2026-12-02T00:00:00Z").deadlineStatus(now, zone))
        assertEquals(DashboardAssignmentStatus.COMPLETED, task("2026-11-29T00:00:00Z").copy(isCompleted = true).deadlineStatus(now, zone))
    }

    @Test fun weeklySummaryUsesMondayThroughSundayNotAllTasksOrNextSevenDays() {
        val sunday = task("2026-11-29T16:59:59Z")
        val monday = task("2026-11-29T17:00:00Z")
        val last = task("2026-12-06T16:59:59Z")
        val next = task("2026-12-06T17:00:00Z")
        val tasks = listOf(sunday, monday, last, next, monday.copy(isDeleted = true))
        for (date in listOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6))) {
            assertEquals(listOf(monday, last), assignmentsDueThisWeek(tasks, date, zone))
        }
    }
}
