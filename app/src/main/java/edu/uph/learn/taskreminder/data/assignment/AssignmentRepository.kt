package edu.uph.learn.taskreminder.data.assignment

import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import edu.uph.learn.taskreminder.domain.assignment.AssignmentSyncPolicy
import edu.uph.learn.taskreminder.reminder.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

class AssignmentRepository(
    private val database: AssignmentDatabase,
    private val scheduler: ReminderScheduler,
    private val requestSync: (String) -> Unit,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val dao = database.assignmentDao()
    private val syncMutex = Mutex()
    private val _syncError = MutableStateFlow<String?>(null)
    val syncError = _syncError.asStateFlow()

    fun observeAssignmentByUser(userId: String) = dao.observeAssignmentByUser(userId)
    fun observeAll(userId: String) = dao.observeAll(userId)
    suspend fun get(userId: String, id: String) = dao.get(userId, id)

    suspend fun insert(assignment: Assignment) {
        require(auth.currentUser?.uid == assignment.userId) { "You must be signed in." }
        dao.insert(assignment)
        scheduler.update(assignment)
        requestSync(assignment.userId)
    }

    suspend fun change(userId: String, id: String, transform: (Assignment) -> Assignment) {
        require(auth.currentUser?.uid == userId) { "You must be signed in." }
        val updated = database.withTransaction {
            val old = requireNotNull(dao.get(userId, id)) { "Assignment not found." }
            require(!old.isDeleted) { "Assignment was deleted." }
            transform(old).copy(updatedAt = maxOf(System.currentTimeMillis(), old.updatedAt + 1), syncStatus = "PENDING")
                .also { dao.upsert(it) }
        }
        scheduler.update(updated)
        requestSync(userId)
    }

    fun collection(userId: String) = firestore.collection("users").document(userId).collection("assignments")

    suspend fun merge(remote: Assignment) {
        database.withTransaction {
            val local = dao.get(remote.userId, remote.id)
            if (local == null || (remote.isDeleted && !local.isDeleted) || (!local.isDeleted && remote.updatedAt > local.updatedAt) ||
                (remote.updatedAt == local.updatedAt && local.syncStatus != "PENDING" && !local.isDeleted)) {
                dao.upsert(remote.copy(syncStatus = "SYNCED"))
            }
        }
    }

    suspend fun sync(userId: String) = syncMutex.withLock {
        require(auth.currentUser?.uid == userId) { "Account changed." }
        for (local in dao.pending(userId)) {
            require(auth.currentUser?.uid == userId) { "Account changed." }
            val ref = collection(userId).document(local.id)
            val winner = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                val remote = if (snapshot.exists()) AssignmentDocument.decode(snapshot.id, userId, snapshot.data!!) else null
                val winner = AssignmentSyncPolicy.winner(local, remote)
                if (winner != remote) transaction.set(ref, AssignmentDocument.encode(winner))
                winner.copy(syncStatus = "SYNCED")
            }.await()
            database.withTransaction {
                if (dao.get(userId, local.id) == local) dao.upsert(winner.copy(syncStatus = "SYNCED"))
            }
        }
        _syncError.value = null
    }

    fun reportSyncError(message: String?) { _syncError.value = message }
    fun retrySync(userId: String) { requestSync(userId) }
}
