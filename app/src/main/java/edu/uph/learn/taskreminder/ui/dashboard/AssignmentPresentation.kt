package edu.uph.learn.taskreminder.ui.dashboard

import edu.uph.learn.taskreminder.data.assignment.Assignment
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal fun Assignment.deadlineStatus(now: Long, zone: ZoneId): DashboardAssignmentStatus {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val due = Instant.ofEpochMilli(dueDate).atZone(zone).toLocalDate()
    return when {
        isCompleted -> DashboardAssignmentStatus.COMPLETED
        dueDate <= now -> DashboardAssignmentStatus.OVERDUE
        due == today -> DashboardAssignmentStatus.DUE_TODAY
        due == today.plusDays(1) -> DashboardAssignmentStatus.DUE_TOMORROW
        else -> DashboardAssignmentStatus.UPCOMING
    }
}

internal fun assignmentsDueThisWeek(tasks: List<Assignment>, today: LocalDate, zone: ZoneId): List<Assignment> {
    val monday = today.with(DayOfWeek.MONDAY).atStartOfDay(zone).toInstant().toEpochMilli()
    val nextMonday = today.with(DayOfWeek.MONDAY).plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return tasks.filter { !it.isDeleted && it.dueDate >= monday && it.dueDate < nextMonday }
}
