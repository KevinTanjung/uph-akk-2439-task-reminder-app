package edu.uph.learn.taskreminder

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import edu.uph.learn.taskreminder.data.assignment.AssignmentDatabase
import edu.uph.learn.taskreminder.data.assignment.AssignmentService
import edu.uph.learn.taskreminder.reminder.ReminderReceiver
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class AssignmentLiveSyncTest {
    // Opt in explicitly: this test creates two temporary accounts in the real project.
    @Test fun offlineChangesSyncBothWaysAndRemainPrivate(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveSync") == "true")
        assertTrue("This test changes connectivity; run it only on an emulator.",
            Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.applicationContext as TaskReminderApplication
        val firebaseApp = FirebaseApp.getInstance()
        assertEquals("taskreminder-4755e", firebaseApp.options.projectId)
        val auth = FirebaseAuth.getInstance()
        assertNull("Use a signed-out test emulator; never replace an existing login.", auth.currentUser)
        val dao = AssignmentDatabase.getInstance(context).assignmentDao()
        val service = AssignmentService(app.repository)
        val suffix = UUID.randomUUID().toString()
        val email = "sync-test-$suffix@example.com"
        val password = UUID.randomUUID().toString() + "aA1!"
        val secondApp = requireNotNull(FirebaseApp.initializeApp(context, firebaseApp.options, "sync-second-$suffix"))
        val otherApp = requireNotNull(FirebaseApp.initializeApp(context, firebaseApp.options, "sync-other-$suffix"))
        val secondAuth = FirebaseAuth.getInstance(secondApp)
        val otherAuth = FirebaseAuth.getInstance(otherApp)
        val secondFirestore = FirebaseFirestore.getInstance(secondApp)
        val otherFirestore = FirebaseFirestore.getInstance(otherApp)
        var owner: FirebaseUser? = null
        var otherUser: FirebaseUser? = null
        var taskId: String? = null
        try {
            owner = requireNotNull(auth.createUserWithEmailAndPassword(email, password).await().user)
            val uid = owner.uid
            secondAuth.signInWithEmailAndPassword(email, password).await()
            otherUser = requireNotNull(otherAuth.createUserWithEmailAndPassword(
                "sync-other-$suffix@example.com", UUID.randomUUID().toString() + "aA1!"
            ).await().user)

            setConnectivity(false)
            service.createAssignment("Live sync check", "Integration test", "Generated test data", System.currentTimeMillis() + 172_800_000, 60)
            val local = dao.getAll(uid).single()
            taskId = local.id
            assertEquals("PENDING", local.syncStatus)
            assertTrue(local.reminderEnabled)
            assertEquals(local.dueDate - 3_600_000, local.reminderTime)
            val remote = secondFirestore.collection("users").document(uid).collection("assignments").document(local.id)
            delay(2_000)
            assertNull(context.getSystemService(ConnectivityManager::class.java).activeNetwork)
            assertEquals("PENDING", dao.get(uid, local.id)?.syncStatus)
            Log.i("LiveSyncTest", "Offline save stayed in Room without a cloud write.")

            setConnectivity(true)
            awaitRemote(remote) { it.getString("title") == local.title }
            withTimeout(90_000) {
                while (dao.get(uid, local.id)?.syncStatus != "SYNCED") delay(250)
            }
            Log.i("LiveSyncTest", "WorkManager uploaded the queued task after reconnecting.")

            withContext(Dispatchers.Main.immediate) { app.retrySync() }
            val beforeEdit = remote.get(Source.SERVER).await()
            remote.update(mapOf("title" to "Edited on second client", "updated_at" to maxOf(
                System.currentTimeMillis(), requireNotNull(beforeEdit.getLong("updated_at")) + 1
            ))).await()
            withTimeout(90_000) {
                while (dao.get(uid, local.id)?.title != "Edited on second client") delay(250)
            }
            assertEquals("SYNCED", dao.get(uid, local.id)?.syncStatus)
            Log.i("LiveSyncTest", "A second client's edit reached Room after restarting the app listener with Retry.")

            val forbidden = otherFirestore.document(remote.path)
            assertDenied { forbidden.get(Source.SERVER).await() }
            assertDenied { forbidden.update("title", "Not the owner").await() }
            assertEquals("Edited on second client", remote.get(Source.SERVER).await().getString("title"))
            Log.i("LiveSyncTest", "Another account could neither read nor change the assignment.")

            if (Build.VERSION.SDK_INT >= 33) {
                InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
                    context.packageName, Manifest.permission.POST_NOTIFICATIONS)
            }
            val notificationTime = System.currentTimeMillis() - 1_000
            app.repository.change(uid, local.id) { it.copy(reminderTime = notificationTime, reminderEnabled = true) }
            val reminderTask = requireNotNull(dao.get(uid, local.id))
            val notificationKey = "$uid/${local.id}"
            val manager = context.getSystemService(NotificationManager::class.java)
            context.sendBroadcast(Intent(context, ReminderReceiver::class.java)
                .setAction("edu.uph.learn.taskreminder.REMIND")
                .setData(Uri.parse("taskreminder://reminder/$notificationKey"))
                .putExtra("time", notificationTime))
            val notification = withTimeout(30_000) {
                var posted = manager.activeNotifications.firstOrNull { it.tag == notificationKey }
                while (posted == null) {
                    delay(100)
                    posted = manager.activeNotifications.firstOrNull { it.tag == notificationKey }
                }
                posted.notification
            }
            assertTrue(notification.actions.any { it.title.toString() == "Open assignment" })
            notification.actions.single { it.title.toString() == "Snooze 5 min" }.actionIntent.send()
            withTimeout(30_000) { while (app.scheduler.snoozedTime(reminderTask) <= notificationTime) delay(100) }
            val snoozedTime = app.scheduler.snoozedTime(reminderTask)
            assertTrue(snoozedTime > System.currentTimeMillis())
            app.scheduler.update(reminderTask)
            assertEquals(snoozedTime, app.scheduler.snoozedTime(reminderTask))
            Log.i("LiveSyncTest", "The real notification offered Open assignment and Snooze; Snooze persisted locally.")

            service.complete(local.id, true)
            awaitRemote(remote) { it.getBoolean("is_completed") == true }
            assertEquals(0L, app.scheduler.snoozedTime(requireNotNull(dao.get(uid, local.id))))
            service.delete(local.id)
            awaitRemote(remote) { it.getBoolean("is_deleted") == true }
            assertTrue(app.repository.observeAssignmentByUser(uid).first().isEmpty())
            Log.i("LiveSyncTest", "Completion and deletion synced; the deleted task disappeared locally.")
        } finally {
            withContext(NonCancellable) {
                try {
                    withTimeout(30_000) {
                        setConnectivity(true)
                        val uid = owner?.uid
                        val id = taskId
                        if (uid != null && id != null && auth.currentUser?.uid == uid && dao.get(uid, id)?.isDeleted == false) {
                            service.delete(id)
                            app.repository.sync(uid)
                        }
                        otherUser?.delete()?.await()
                        if (owner != null) {
                            auth.signInWithEmailAndPassword(email, password).await()
                            auth.currentUser?.delete()?.await()
                        }
                    }
                } finally {
                    if (owner != null && auth.currentUser?.uid == owner.uid) auth.signOut()
                    secondAuth.signOut()
                    secondFirestore.terminate().await()
                    otherFirestore.terminate().await()
                    secondApp.delete()
                    otherApp.delete()
                }
            }
        }
    }

    private suspend fun setConnectivity(enabled: Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val action = if (enabled) "enable" else "disable"
        for (transport in listOf("wifi", "data")) {
            ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("svc $transport $action"))
                .use { it.readBytes() }
        }
        val connectivity = instrumentation.targetContext.getSystemService(ConnectivityManager::class.java)
        withTimeout(30_000) {
            while ((connectivity.activeNetwork != null) != enabled) delay(250)
        }
    }

    private suspend fun awaitRemote(ref: DocumentReference, matches: (DocumentSnapshot) -> Boolean) {
        withTimeout(90_000) {
            while (!matches(ref.get(Source.SERVER).await())) delay(500)
        }
    }

    private suspend fun assertDenied(action: suspend () -> Unit) {
        try {
            action()
            fail("A different account must be denied.")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }
}
