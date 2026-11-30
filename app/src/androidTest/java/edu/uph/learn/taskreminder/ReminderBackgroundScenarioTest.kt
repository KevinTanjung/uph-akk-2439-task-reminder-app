package edu.uph.learn.taskreminder

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.data.assignment.AssignmentDatabase
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

// Host-driven phases allow the process and emulator to restart between scheduling and delivery.
@DeviceScenario
class ReminderBackgroundScenarioTest {
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val fixture
        get() = context.getSharedPreferences("background_reminder_fixture", Context.MODE_PRIVATE)

    private fun guard() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("deviceScenarios") == "true")
        check(Build.HARDWARE in listOf("ranchu", "goldfish"))
        assertEquals("taskreminder-4755e", FirebaseApp.getInstance().options.projectId)
    }

    @Test
    fun prepareReminder(): Unit = runBlocking {
        guard()
        val auth = FirebaseAuth.getInstance()
        val owner = fixture.getString("owner", null)
        val user =
            if (owner == null) {
                assertNull("Never replace an existing account", auth.currentUser)
                val suffix = UUID.randomUUID().toString()
                requireNotNull(
                        auth
                            .createUserWithEmailAndPassword(
                                "background-test-$suffix@example.com",
                                "$suffix-Aa1!",
                            )
                            .await()
                            .user
                    )
                    .also {
                        assertTrue(
                            fixture
                                .edit()
                                .putString("owner", it.uid)
                                .putString("email", it.email)
                                .commit()
                        )
                    }
            } else {
                requireNotNull(auth.currentUser).also { assertEquals(owner, it.uid) }
            }
        val app = context.applicationContext as TaskReminderApplication
        app.scheduler.cancelAll()
        AssignmentDatabase.getInstance(context)
            .openHelper
            .writableDatabase
            .execSQL("DELETE FROM assignments WHERE user_id = ?", arrayOf(user.uid))
        val now = System.currentTimeMillis()
        val args = InstrumentationRegistry.getArguments()
        val scenario = args.getString("scenario") ?: "closed"
        val delay = requireNotNull(args.getString("delaySeconds")).toLong() * 1000
        val original =
            if (scenario == "snooze") {
                now - 1000
            } else {
                now + delay
            }
        val task =
            Assignment(
                UUID.randomUUID().toString(),
                user.uid,
                "Emulator $scenario reminder",
                "Device verification",
                dueDate = now + 3_600_000,
                reminderEnabled = true,
                reminderTime = original,
                updatedAt = now,
                syncStatus = "SYNCED",
            )
        AssignmentDatabase.getInstance(context).assignmentDao().insert(task)
        app.scheduler.update(task)
        val delivery =
            if (scenario == "snooze") {
                context
                    .getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE)
                    .edit()
                    .putLong("${user.uid}/${task.id}", original)
                    .commit()
                assertTrue(app.scheduler.snooze(task, original, original, now))
                app.scheduler.snoozedTime(task)
            } else {
                original
            }
        assertTrue(
            fixture
                .edit()
                .putString("id", task.id)
                .putString("scenario", scenario)
                .putLong("original", original)
                .putLong("delivery", delivery)
                .commit()
        )
        withContext(Dispatchers.Main) {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        delay(2_000)
        println("Prepared $scenario reminder for $delivery")
    }

    @Test
    fun cleanup(): Unit = runBlocking {
        guard()
        val auth = FirebaseAuth.getInstance()
        val owner =
            fixture.getString("owner", null)
                ?: run {
                    val stale = auth.currentUser ?: return@runBlocking
                    assertEquals(
                        InstrumentationRegistry.getArguments().getString("cleanupEmail"),
                        stale.email,
                    )
                    assertTrue(stale.email.orEmpty().startsWith("background-test-"))
                    try {
                        stale.delete().await()
                    } catch (e: FirebaseAuthInvalidUserException) {
                        check(
                            e.errorCode == "ERROR_USER_NOT_FOUND" ||
                                e.errorCode == "ERROR_USER_TOKEN_EXPIRED"
                        )
                    }
                    auth.signOut()
                    delay(2_000)
                    return@runBlocking
                }
        val user =
            auth.currentUser
                ?: run {
                    val email =
                        fixture.getString("email", null)
                            ?: InstrumentationRegistry.getArguments().getString("cleanupEmail")
                    requireNotNull(email)
                    require(email.startsWith("background-test-") && email.endsWith("@example.com"))
                    val suffix = email.removePrefix("background-test-").removeSuffix("@example.com")
                    requireNotNull(
                        auth.signInWithEmailAndPassword(email, "$suffix-Aa1!").await().user
                    )
                }
        assertEquals(owner, user.uid)
        assertTrue(user.email.orEmpty().startsWith("background-test-"))
        val app = context.applicationContext as TaskReminderApplication
        app.scheduler.cancelAll()
        AssignmentDatabase.getInstance(context)
            .openHelper
            .writableDatabase
            .execSQL("DELETE FROM assignments WHERE user_id = ?", arrayOf(owner))
        withTimeout(30_000) { user.delete().await() }
        FirebaseAuth.getInstance().signOut()
        delay(2_000)
        assertTrue(fixture.edit().clear().commit())
    }
}
