package edu.uph.learn.taskreminder

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import edu.uph.learn.taskreminder.data.assignment.*
import edu.uph.learn.taskreminder.reminder.ReminderScheduler
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AssignmentDatabaseTest {
    @Test fun migrationPreservesExistingAssignmentsAndHidesDeletedRecords() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
            old.execSQL("""CREATE TABLE assignments (id TEXT NOT NULL PRIMARY KEY, user_id TEXT NOT NULL,
                title TEXT NOT NULL, course TEXT NOT NULL, description TEXT NOT NULL, due_date INTEGER NOT NULL,
                is_completed INTEGER NOT NULL, reminder_time INTEGER, reminder_enabled INTEGER NOT NULL,
                updated_at INTEGER NOT NULL, sync_status TEXT NOT NULL)""")
            old.execSQL("INSERT INTO assignments VALUES ('id', 'alice', 'Report', 'Mobile', '', 2000000, 0, 1100000, 1, 100, 'PENDING')")
            old.version = 1
        }
        val database = Room.databaseBuilder(context, AssignmentDatabase::class.java, name)
            .addMigrations(AssignmentDatabase.MIGRATION_1_2).build()
        try {
            val dao = database.assignmentDao()
            val existing = requireNotNull(dao.get("alice", "id"))
            assertFalse(existing.isDeleted)
            assertEquals(1_100_000L, existing.reminderTime)
            assertEquals("PENDING", existing.syncStatus)
            assertTrue(dao.observeAssignmentByUser("bob").first().isEmpty())
            dao.upsert(existing.copy(isDeleted = true))
            assertTrue(dao.observeAssignmentByUser("alice").first().isEmpty())
            assertTrue(dao.pending("alice").single().isDeleted)
            assertNull(dao.get("bob", "id"))
        } finally { database.close(); context.deleteDatabase(name) }
    }
    @Test fun cloudMergePreservesPendingEditsAndPropagatesDeletions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AssignmentDatabase::class.java).build()
        try {
            val dao = database.assignmentDao()
            val repository = AssignmentRepository(database,
                ReminderScheduler(context), {})
            val local = Assignment("merge-id", "alice", "Local", "Mobile", dueDate = 2000, updatedAt = 100)
            dao.insert(local)
            repository.merge(local.copy(title = "Old remote", updatedAt = 90, syncStatus = "SYNCED"))
            assertEquals(local, dao.get("alice", local.id))
            repository.merge(local.copy(title = "New remote", updatedAt = 110, syncStatus = "SYNCED"))
            assertEquals("New remote", dao.get("alice", local.id)?.title)
            assertEquals("SYNCED", dao.get("alice", local.id)?.syncStatus)
            dao.upsert(local.copy(updatedAt = 120))
            repository.merge(local.copy(isDeleted = true, updatedAt = 110, syncStatus = "SYNCED"))
            assertTrue(requireNotNull(dao.get("alice", local.id)).isDeleted)
            repository.merge(local.copy(updatedAt = 130, syncStatus = "SYNCED"))
            assertTrue(requireNotNull(dao.get("alice", local.id)).isDeleted)
        } finally { database.close() }
    }

}
