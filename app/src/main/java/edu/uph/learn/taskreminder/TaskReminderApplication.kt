package edu.uph.learn.taskreminder

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import dagger.hilt.android.HiltAndroidApp
import edu.uph.learn.taskreminder.data.assignment.*
import edu.uph.learn.taskreminder.reminder.ReminderScheduler
import javax.inject.Inject
import kotlinx.coroutines.*

@HiltAndroidApp
class TaskReminderApplication : Application(), Configuration.Provider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var repository: AssignmentRepository
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var database: AssignmentDatabase
    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    private var observation: Job? = null
    private var remoteListener: ListenerRegistration? = null
    private var activeUser: String? = null

    override fun onCreate() {
        super.onCreate()
        auth.addAuthStateListener { auth ->
            val userId = auth.currentUser?.uid
            if (userId == activeUser && observation != null) {
                return@addAuthStateListener
            }

            // A cold start with the same saved login must preserve alarms and snoozes.
            if (activeUser != null || userId == null) {
                scheduler.cancelAll()
            }

            activeUser = userId
            observation?.cancel()
            remoteListener?.remove()
            repository.reportSyncError(null)

            if (userId != null) {
                observation = scope.launch {
                    repository.observeAll(userId).collect { tasks ->
                        if (activeUser == userId) {
                            tasks.forEach(scheduler::update)
                        }
                    }
                }
                AssignmentSyncWorker.enqueue(this, userId)
                listenForAssignments(userId)
            }
        }
    }

    fun retrySync() {
        val userId = auth.currentUser?.uid ?: return
        listenForAssignments(userId)
        repository.retrySync(userId)
    }

    private fun listenForAssignments(userId: String) {
        remoteListener?.remove()
        remoteListener =
            repository.collection(userId).addSnapshotListener(MetadataChanges.INCLUDE) {
                snapshot,
                error ->
                if (activeUser != userId) {
                    return@addSnapshotListener
                }
                if (error != null) {
                    repository.reportSyncError(
                        "Cloud sync is unavailable. Your assignments are saved on this device."
                    )
                } else if (snapshot != null && !snapshot.metadata.isFromCache) {
                    scope.launch {
                        try {
                            for (document in snapshot.documents) {
                                if (activeUser != userId) {
                                    break
                                }
                                repository.merge(
                                    AssignmentDocument.decode(document.id, userId, document.data!!)
                                )
                            }
                            repository.reportSyncError(null)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.e(
                                "AssignmentSync",
                                "Unable to read cloud assignments",
                                e,
                            )
                            repository.reportSyncError(
                                "Some cloud assignments could not be loaded. Your local data is still available."
                            )
                        }
                    }
                }
            }
    }

    fun restoreReminders(onFinished: () -> Unit = {}) {
        scope.launch {
            try {
                val userId = auth.currentUser?.uid

                if (userId != null) {
                    val tasks =
                        database
                            .assignmentDao()
                            .getAll(userId)
                    if (auth.currentUser?.uid == userId) {
                        tasks.forEach(scheduler::update)
                    }
                } else {
                    scheduler.cancelAll()
                }
            } finally {
                onFinished()
            }
        }
    }
}
