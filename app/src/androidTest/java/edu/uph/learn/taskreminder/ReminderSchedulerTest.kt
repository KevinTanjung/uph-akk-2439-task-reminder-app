package edu.uph.learn.taskreminder

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.reminder.ReminderScheduler
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class ReminderSchedulerTest {
    private fun isolatedContext(): Context {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = UUID.randomUUID().toString()
        return object : ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int) = super.getSharedPreferences("$prefix-$name", mode)
        }
    }

    @Test fun snoozeSurvivesRecreationAndRejectsDuplicateOrStaleActions() {
        val context = isolatedContext()
        val scheduler = ReminderScheduler(context) { "student" }
        val now = System.currentTimeMillis()
        val task = Assignment(UUID.randomUUID().toString(), "student", "Report", "Mobile",
            dueDate = now + 3_600_000, reminderEnabled = true, reminderTime = now - 1000, updatedAt = now)
        val key = "${task.userId}/${task.id}"
        val delivered = context.getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE)
        try {
            scheduler.update(task)
            assertFalse(scheduler.snooze(task, task.reminderTime!!, task.reminderTime, now))
            delivered.edit().putLong(key, task.reminderTime).commit()
            assertTrue(scheduler.snooze(task, task.reminderTime, task.reminderTime, now))
            assertEquals(now + 300_000, scheduler.snoozedTime(task))
            assertFalse(scheduler.snooze(task, task.reminderTime, task.reminderTime, now + 1))
            val restored = ReminderScheduler(context) { "student" }
            restored.update(task)
            assertEquals(now + 300_000, restored.snoozedTime(task))
            val changed = task.copy(updatedAt = now + 1, title = "Updated report")
            restored.update(changed)
            assertEquals(0L, restored.snoozedTime(changed))
            assertEquals(0L, restored.snoozedTime(task))
        } finally { scheduler.cancelAll() }
    }

    @Test fun completionDeletionAndSignOutClearSnoozesAndOtherUsersCannotSnooze() {
        val context = isolatedContext()
        var owner: String? = "student"
        val scheduler = ReminderScheduler(context) { owner }
        val now = System.currentTimeMillis()
        try {
            for (kind in listOf("completed", "deleted", "off", "logout")) {
                val task = Assignment(UUID.randomUUID().toString(), "student", "Report", "Mobile",
                    dueDate = now + 3_600_000, reminderEnabled = true, reminderTime = now - 1000, updatedAt = now)
                val time = task.reminderTime!!
                scheduler.update(task)
                context.getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE).edit()
                    .putLong("${task.userId}/${task.id}", time).commit()
                owner = "other"
                assertFalse(scheduler.snooze(task, time, time, now))
                owner = "student"
                assertTrue(scheduler.snooze(task, time, time, now))
                when (kind) {
                    "completed" -> scheduler.update(task.copy(isCompleted = true))
                    "deleted" -> scheduler.update(task.copy(isDeleted = true))
                    "off" -> scheduler.update(task.copy(reminderEnabled = false))
                    else -> scheduler.cancelAll()
                }
                assertEquals(0L, scheduler.snoozedTime(task))
            }
        } finally { scheduler.cancelAll() }
    }
}
