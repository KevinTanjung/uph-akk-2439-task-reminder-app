package edu.uph.learn.taskreminder

import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy
import org.junit.Assert.*
import org.junit.Test

class ReminderPolicyTest {
    private val task = Assignment("id", "alice", "Report", "Mobile", dueDate = 2_000_000,
        reminderTime = 1_100_000, reminderEnabled = true, updatedAt = 100)

    @Test fun `calculate reminder and allow no reminder`() {
        assertEquals(1_100_000L, ReminderPolicy.time(2_000_000, 15, 1_000_000))
        assertNull(ReminderPolicy.time(2_000_000, null, 1_000_000))
    }

    @Test fun `reject elapsed or unknown intervals`() {
        for (minutes in listOf(15L, 0L, -1L, Long.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { ReminderPolicy.time(1_900_000, minutes, 1_000_000) }
        }
    }

    @Test fun `deliver only the current active reminder for its owner before the deadline`() {
        assertTrue(ReminderPolicy.shouldNotify(task, "alice", 1_100_000, 1_100_000))
        assertFalse(ReminderPolicy.shouldNotify(task, "bob", 1_100_000, 1_100_000))
        assertFalse(ReminderPolicy.shouldNotify(task, null, 1_100_000, 1_100_000))
        assertFalse(ReminderPolicy.shouldNotify(task, "alice", 1_100_000, 1_099_999))
        assertFalse(ReminderPolicy.shouldNotify(task, "alice", 1_100_000, 2_000_000))
        assertFalse(ReminderPolicy.shouldNotify(task, "alice", 1_000_000, 1_100_000))
        for (inactive in listOf(task.copy(isCompleted = true), task.copy(isDeleted = true),
                task.copy(reminderEnabled = false), task.copy(reminderTime = null))) {
            assertFalse(ReminderPolicy.shouldNotify(inactive, "alice", 1_100_000, 1_100_000))
        }
    }
    @Test fun `restore a missed reminder once while its deadline is still ahead`() {
        assertEquals(1_100_000L, ReminderPolicy.triggerTime(task, 0, 1_000_000))
        assertEquals(1_501_000L, ReminderPolicy.triggerTime(task, 0, 1_500_000))
        assertNull(ReminderPolicy.triggerTime(task, 1_100_000, 1_500_000))
        assertNull(ReminderPolicy.triggerTime(task, 0, 2_000_000))
        assertNull(ReminderPolicy.triggerTime(task.copy(isCompleted = true), 0, 1_000_000))
        assertNull(ReminderPolicy.triggerTime(task.copy(isDeleted = true), 0, 1_000_000))
        assertNull(ReminderPolicy.triggerTime(task.copy(reminderEnabled = false), 0, 1_000_000))
        assertNull(ReminderPolicy.triggerTime(task.copy(reminderTime = null), 0, 1_000_000))
    }

    @Test fun `snooze only an active reminder with five minutes left before its deadline`() {
        assertEquals(1_400_000L, ReminderPolicy.snoozeTime(task, "alice", 1_100_000, 1_100_000))
        assertNull(ReminderPolicy.snoozeTime(task, "bob", 1_100_000, 1_100_000))
        assertNull(ReminderPolicy.snoozeTime(task, "alice", 1_000_000, 1_100_000))
        assertNull(ReminderPolicy.snoozeTime(task, "alice", 1_100_000, 1_700_000))
        assertNull(ReminderPolicy.snoozeTime(task.copy(isCompleted = true), "alice", 1_100_000, 1_100_000))
    }

    @Test fun `restore snooze once and cancel it for inactive or changed assignments`() {
        assertEquals(1_800_000L, ReminderPolicy.triggerTime(task, 1_100_000, 1_500_000, 1_800_000))
        assertEquals(1_901_000L, ReminderPolicy.triggerTime(task, 1_100_000, 1_900_000, 1_800_000))
        assertNull(ReminderPolicy.triggerTime(task, 1_100_000, 1_900_000, 1_800_000, 1_800_000))
        assertNull(ReminderPolicy.triggerTime(task, 1_100_000, 1_999_999, 1_800_000))
        assertNull(ReminderPolicy.triggerTime(task.copy(isDeleted = true), 1_100_000, 1_500_000, 1_800_000))
        assertNull(ReminderPolicy.triggerTime(task.copy(reminderEnabled = false), 1_100_000, 1_500_000, 1_800_000))
    }

}
