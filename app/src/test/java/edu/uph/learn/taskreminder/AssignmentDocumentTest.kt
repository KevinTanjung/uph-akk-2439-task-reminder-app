package edu.uph.learn.taskreminder

import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.data.assignment.AssignmentDocument
import org.junit.Assert.*
import org.junit.Test

class AssignmentDocumentTest {
    private val task = Assignment("id", "alice", "Report", "Mobile", "Notes", 2_000_000,
        reminderTime = 1_100_000, reminderEnabled = true, updatedAt = 100)

    @Test fun `cloud round trip preserves fields and deletion`() {
        for (record in listOf(task, task.copy(isDeleted = true), task.copy(reminderEnabled = false, reminderTime = null))) {
            assertEquals(record.copy(syncStatus = "SYNCED"), AssignmentDocument.decode(record.id, "alice", AssignmentDocument.encode(record)))
        }
    }

    @Test fun `reject a different owner and invalid remote reminders`() {
        assertThrows(IllegalArgumentException::class.java) { AssignmentDocument.decode("id", "bob", AssignmentDocument.encode(task)) }
        assertThrows(IllegalArgumentException::class.java) {
            AssignmentDocument.decode("id", "alice", AssignmentDocument.encode(task) + ("reminder_time" to 3_000_000L))
        }
    }
    @Test fun `reject malformed disabled reminder values and oversized cloud text`() {
        assertThrows(IllegalArgumentException::class.java) {
            AssignmentDocument.decode("id", "alice", AssignmentDocument.encode(task.copy(reminderEnabled = false)) + ("reminder_time" to "invalid"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            AssignmentDocument.decode("id", "alice", AssignmentDocument.encode(task.copy(title = "t".repeat(201))))
        }
    }

}
