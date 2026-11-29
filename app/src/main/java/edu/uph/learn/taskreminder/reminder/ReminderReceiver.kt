package edu.uph.learn.taskreminder.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.room.withTransaction
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import edu.uph.learn.taskreminder.MainActivity
import edu.uph.learn.taskreminder.R
import edu.uph.learn.taskreminder.data.assignment.AssignmentDatabase
import edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy
import kotlinx.coroutines.*
import java.text.DateFormat
import java.util.Date

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val uri = intent.data ?: return@launch
                val userId = uri.pathSegments.getOrNull(0) ?: return@launch
                val id = uri.pathSegments.getOrNull(1) ?: return@launch
                val database = AssignmentDatabase.getInstance(context)
                database.withTransaction {
                    val task = database.assignmentDao().get(userId, id) ?: return@withTransaction
                    val time = intent.getLongExtra("time", 0)
                    if (!ReminderPolicy.shouldNotify(task, FirebaseAuth.getInstance().currentUser?.uid, time, System.currentTimeMillis())) return@withTransaction
                    val scheduler = ReminderScheduler(context)
                    if (!scheduler.notificationsAllowed()) return@withTransaction
                    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return@withTransaction
                    val prefs = context.getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE)
                    val key = "$userId/$id"
                    if (prefs.getLong(key, 0) == time) return@withTransaction
                    val open = Intent(context, MainActivity::class.java)
                        .setAction(Intent.ACTION_VIEW)
                        .setData(android.net.Uri.parse("taskreminder://assignment/$id"))
                        .putExtra("user_id", userId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    val content = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    val due = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(task.dueDate))
                    val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL)
                        .setSmallIcon(R.drawable.ic_reminder)
                        .setContentTitle(task.title)
                        .setContentText("${task.course} · Due $due")
                        .setStyle(NotificationCompat.BigTextStyle().bigText("${task.course} · Due $due"))
                        .setContentIntent(content).setAutoCancel(true)
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setPriority(NotificationCompat.PRIORITY_HIGH).build()
                    withContext(Dispatchers.Main.immediate) {
                        if (FirebaseAuth.getInstance().currentUser?.uid != userId || prefs.getLong(key, 0) == time) return@withContext
                        NotificationManagerCompat.from(context).notify(key, 0, notification)
                        prefs.edit().putLong(key, time).apply()
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ReminderReceiver", "Unable to deliver reminder", e)
            } finally { result.finish() }
        }
    }
}
