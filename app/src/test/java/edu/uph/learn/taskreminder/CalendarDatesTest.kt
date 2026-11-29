package edu.uph.learn.taskreminder

import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.ui.calendar.assignmentsByDate
import edu.uph.learn.taskreminder.ui.calendar.monthCells
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class CalendarDatesTest {
    @Test fun mondayFirstGridIncludesLeapDayAndPadding() {
        val cells = monthCells(YearMonth.of(2028, 2))
        assertEquals(35, cells.size)
        assertNull(cells.first())
        assertEquals(LocalDate.of(2028, 2, 1), cells[1])
        assertEquals(LocalDate.of(2028, 2, 29), cells[29])
        assertNull(cells.last())
    }

    @Test fun sixWeekMonthAndYearRollover() {
        assertEquals(42, monthCells(YearMonth.of(2026, 3)).size)
        val january = YearMonth.of(2026, 12).plusMonths(1)
        assertEquals(LocalDate.of(2027, 1, 1), monthCells(january).filterNotNull().first())
        assertEquals(28, monthCells(YearMonth.of(2027, 2)).filterNotNull().size)
    }

    @Test fun groupsAtLocalMidnightAndKeepsCompletedButExcludesDeleted() {
        val early = task("early", "2026-11-29T17:00:00Z").copy(isCompleted = true)
        val late = task("late", "2026-11-30T16:59:59Z")
        val next = task("next", "2026-11-30T17:00:00Z")
        val deleted = early.copy(id = "deleted", isDeleted = true)
        val grouped = assignmentsByDate(listOf(late, next, deleted, early), ZoneId.of("Asia/Jakarta"))
        assertEquals(listOf(early, late), grouped[LocalDate.of(2026, 11, 30)])
        assertEquals(listOf(next), grouped[LocalDate.of(2026, 12, 1)])
    }

    @Test fun groupsAcrossDaylightSavingChangeWithoutAssuming24Hours() {
        val first = task("first", "2026-11-01T04:00:00Z")
        val last = task("last", "2026-11-02T04:59:59Z")
        val next = task("next", "2026-11-02T05:00:00Z")
        val grouped = assignmentsByDate(listOf(first, last, next), ZoneId.of("America/New_York"))
        assertEquals(listOf(first, last), grouped[LocalDate.of(2026, 11, 1)])
        assertEquals(listOf(next), grouped[LocalDate.of(2026, 11, 2)])
    }

    private fun task(id: String, due: String) = Assignment(
        id = id, userId = "student", title = id, course = "Course",
        dueDate = Instant.parse(due).toEpochMilli(), updatedAt = 0L
    )
}
