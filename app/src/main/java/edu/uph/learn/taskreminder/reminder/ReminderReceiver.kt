package edu.uph.learn.taskreminder.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.AndroidEntryPoint
import edu.uph.learn.taskreminder.MainActivity
import edu.uph.learn.taskreminder.R
import edu.uph.learn.taskreminder.data.assignment.AssignmentDatabase
import edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.*

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var database: AssignmentDatabase

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val uri = intent.data ?: return@launch
                val userId = uri.pathSegments.getOrNull(0) ?: return@launch
                val id = uri.pathSegments.getOrNull(1) ?: return@launch

                database.withTransaction {
                    val task = database.assignmentDao().get(userId, id) ?: return@withTransaction
                    val time = intent.getLongExtra("time", 0)
                    if (
                        !ReminderPolicy.shouldNotify(
                            task,
                            auth.currentUser?.uid,
                            time,
                            System.currentTimeMillis(),
                        )
                    ) {
                        return@withTransaction
                    }

                    val deliveryTime = intent.getLongExtra("delivery_time", time)
                    if (intent.action == ReminderScheduler.ACTION_SNOOZE) {
                        if (intent.getLongExtra("revision", 0) == task.updatedAt) {
                            scheduler.snooze(task, time, deliveryTime)
                        }
                        return@withTransaction
                    }
                    if (!scheduler.notificationsAllowed()) {
                        return@withTransaction
                    }
                    if (
                        Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        return@withTransaction
                    }

                    val prefs =
                        context.getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE)
                    val key = "$userId/$id"
                    val snoozed = deliveryTime != time
                    val deliveryKey =
                        if (snoozed) {
                            "snooze:$key"
                        } else {
                            key
                        }
                    if (
                        snoozed &&
                            (scheduler.snoozedTime(task) != deliveryTime ||
                                System.currentTimeMillis() < deliveryTime)
                    ) {
                        return@withTransaction
                    }
                    if (!snoozed && scheduler.snoozedTime(task) != 0L) {
                        return@withTransaction
                    }
                    if (prefs.getLong(deliveryKey, 0) == deliveryTime) {
                        return@withTransaction
                    }

                    val open =
                        Intent(context, MainActivity::class.java)
                            .setAction(Intent.ACTION_VIEW)
                            .setData(Uri.parse("taskreminder://assignment/$id"))
                            .putExtra("user_id", userId)
                            .addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            )
                    val content =
                        PendingIntent.getActivity(
                            context,
                            0,
                            open,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                    val due =
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(task.dueDate))
                    val builder =
                        NotificationCompat.Builder(context, ReminderScheduler.CHANNEL)
                            .setSmallIcon(R.drawable.ic_reminder)
                            .setContentTitle(task.title)
                            .setContentText("${task.course} · Due $due")
                            .setStyle(
                                NotificationCompat.BigTextStyle()
                                    .bigText("${task.course} · Due $due")
                            )
                            .setContentIntent(content)
                            .setAutoCancel(true)
                            .addAction(R.drawable.ic_reminder, "Open assignment", content)
                            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                            .setPriority(NotificationCompat.PRIORITY_HIGH)

                    if (
                        ReminderPolicy.snoozeTime(task, userId, time, System.currentTimeMillis()) !=
                            null
                    ) {
                        val snooze =
                            Intent(context, ReminderReceiver::class.java)
                                .setAction(ReminderScheduler.ACTION_SNOOZE)
                                .setData(uri)
                                .putExtra("time", time)
                                .putExtra("delivery_time", deliveryTime)
                                .putExtra("revision", task.updatedAt)
                        val action =
                            PendingIntent.getBroadcast(
                                context,
                                0,
                                snooze,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                            )
                        builder.addAction(R.drawable.ic_reminder, "Snooze 5 min", action)
                    }

                    val notification = builder.build()
                    withContext(Dispatchers.Main.immediate) {
                        if (
                            auth.currentUser?.uid != userId ||
                                prefs.getLong(deliveryKey, 0) == deliveryTime
                        ) {
                            return@withContext
                        }
                        NotificationManagerCompat.from(context).notify(key, 0, notification)
                        prefs.edit().putLong(deliveryKey, deliveryTime).apply()
                    }
                }
            } catch (e: Exception) {
                Log.e("ReminderReceiver", "Unable to deliver reminder", e)
            } finally {
                result.finish()
            }
        }
    }
}
