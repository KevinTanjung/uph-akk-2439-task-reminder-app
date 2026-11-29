package edu.uph.learn.taskreminder.ui.calendar

import edu.uph.learn.taskreminder.data.assignment.Assignment
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

internal fun monthCells(month: YearMonth): List<LocalDate?> {
    val offset = month.atDay(1).dayOfWeek.value - 1
    val cellCount = ((offset + month.lengthOfMonth() + 6) / 7) * 7
    return List(cellCount) { index ->
        val day = index - offset + 1
        if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
    }
}

internal fun assignmentsByDate(assignments: List<Assignment>, zone: ZoneId): Map<LocalDate, List<Assignment>> =
    assignments.filterNot { it.isDeleted }.sortedBy { it.dueDate }.groupBy {
        Instant.ofEpochMilli(it.dueDate).atZone(zone).toLocalDate()
    }
