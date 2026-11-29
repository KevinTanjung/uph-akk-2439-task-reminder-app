package edu.uph.learn.taskreminder

import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.domain.assignment.AssignmentSyncPolicy
import org.junit.Assert.*
import org.junit.Test

class AssignmentSyncPolicyTest {
    private val local = Assignment("id", "alice", "Report", "Mobile", dueDate = 1000, updatedAt = 100)
    @Test fun `newest edit wins and server wins ties`() {
        val remote = local.copy(title = "Remote", updatedAt = 101)
        assertEquals(remote, AssignmentSyncPolicy.winner(local, remote))
        assertEquals(local, AssignmentSyncPolicy.winner(local, remote.copy(updatedAt = 99)))
        assertEquals(remote.copy(updatedAt = 100), AssignmentSyncPolicy.winner(local, remote.copy(updatedAt = 100)))
        assertEquals(local, AssignmentSyncPolicy.winner(local, null))
    }
    @Test fun `deletion wins even against a later offline edit`() {
        val deleted = local.copy(isDeleted = true, updatedAt = 50)
        assertEquals(deleted, AssignmentSyncPolicy.winner(local, deleted))
        assertEquals(deleted.copy(updatedAt = 101), AssignmentSyncPolicy.winner(deleted, local))
    }
}
