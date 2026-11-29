package edu.uph.learn.taskreminder.reminder

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import edu.uph.learn.taskreminder.data.assignment.Assignment

class ReminderScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences("scheduled_reminders", Context.MODE_PRIVATE)

    init {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Assignment reminders", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    fun notificationsAllowed(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL).importance != NotificationManager.IMPORTANCE_NONE

    fun exactAlarmsAllowed() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    private fun key(task: Assignment) = "${task.userId}/${task.id}"
    private fun intent(key: String, time: Long = 0L) = Intent(context, ReminderReceiver::class.java)
        .setAction("edu.uph.learn.taskreminder.REMIND")
        .setData(Uri.Builder().scheme("taskreminder").authority("reminder").appendEncodedPath(key).build())
        .putExtra("time", time)

    private fun pending(key: String, time: Long = 0L) = PendingIntent.getBroadcast(
        context, 0, intent(key, time), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    @Synchronized
    fun update(task: Assignment) {
        val key = key(task)
        if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid != task.userId) return
        if (prefs.getLong("revision:$key", 0) != task.updatedAt) {
            NotificationManagerCompat.from(context).cancel(key, 0)
            prefs.edit().putLong("revision:$key", task.updatedAt).apply()
        }
        alarms.cancel(pending(key))
        val tracked = prefs.getStringSet("keys", emptySet())!!.toMutableSet()
        tracked.remove(key)
        val delivered = context.getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE).getLong(key, 0)
        val triggerTime = edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy.triggerTime(task, delivered)
        if (triggerTime != null) {
            val pi = pending(key, requireNotNull(task.reminderTime))
            try {
                if (exactAlarmsAllowed()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi)
                else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi)
            } catch (_: SecurityException) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi)
            }
            tracked.add(key)
        }
        if (task.isDeleted || task.isCompleted || !task.reminderEnabled) {
            NotificationManagerCompat.from(context).cancel(key, 0)
        }
        prefs.edit().putStringSet("keys", tracked).apply()
    }

    @Synchronized
    fun cancelAll() {
        for (key in prefs.getStringSet("keys", emptySet())!!) alarms.cancel(pending(key))
        NotificationManagerCompat.from(context).cancelAll()
        prefs.edit().putStringSet("keys", emptySet()).apply()
    }

    companion object { const val CHANNEL = "assignment_reminders" }
}
