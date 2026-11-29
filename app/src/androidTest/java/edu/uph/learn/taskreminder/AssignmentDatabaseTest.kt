package edu.uph.learn.taskreminder

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import edu.uph.learn.taskreminder.data.assignment.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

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
}
