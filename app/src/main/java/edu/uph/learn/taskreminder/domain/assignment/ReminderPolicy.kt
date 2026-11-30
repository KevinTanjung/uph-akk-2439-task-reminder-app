package edu.uph.learn.taskreminder.domain.assignment

import edu.uph.learn.taskreminder.data.assignment.Assignment

object ReminderPolicy {
    val intervals =
        linkedMapOf(
            15L to "15 minutes",
            30L to "30 minutes",
            60L to "1 hour",
            1440L to "1 day",
            4320L to "3 days",
            10080L to "1 week",
        )

    fun time(dueDate: Long, minutesBefore: Long?, now: Long = System.currentTimeMillis()): Long? {
        if (minutesBefore == null) {
            return null
        }

        require(minutesBefore in intervals) { "Choose a reminder interval." }
        val time = dueDate - minutesBefore * 60_000
        require(time > now && time < dueDate) {
            "Choose a shorter reminder interval. The reminder must be in the future."
        }
        return time
    }

    fun triggerTime(
        task: Assignment,
        deliveredTime: Long,
        now: Long = System.currentTimeMillis(),
        snoozedTime: Long = 0,
        deliveredSnooze: Long = 0,
    ): Long? {
        val time = task.reminderTime ?: return null
        if (
            task.isDeleted ||
                task.isCompleted ||
                !task.reminderEnabled ||
                task.dueDate <= now ||
                time <= 0 ||
                time >= task.dueDate
        ) {
            return null
        }

        val next =
            if (snoozedTime > 0) {
                if (deliveredSnooze == snoozedTime || snoozedTime >= task.dueDate) {
                    return null
                }
                snoozedTime
            } else {
                if (deliveredTime == time) {
                    return null
                }
                time
            }

        return maxOf(next, now + 1_000).takeIf { it < task.dueDate }
    }

    fun snoozeTime(task: Assignment, userId: String?, scheduledTime: Long, now: Long): Long? =
        (now + 5 * 60_000).takeIf {
            shouldNotify(task, userId, scheduledTime, now) && it < task.dueDate
        }

    fun shouldNotify(task: Assignment, userId: String?, scheduledTime: Long, now: Long): Boolean =
        task.userId == userId &&
            !task.isDeleted &&
            !task.isCompleted &&
            task.reminderEnabled &&
            task.reminderTime == scheduledTime &&
            now >= scheduledTime &&
            now < task.dueDate
}
