package edu.uph.learn.taskreminder.reminder

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import edu.uph.learn.taskreminder.data.assignment.Assignment

class ReminderScheduler(
    private val context: Context,
    private val currentUserId: () -> String? = {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
    },
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences("scheduled_reminders", Context.MODE_PRIVATE)

    init {
        context
            .getSystemService(NotificationManager::class.java)
            .createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    "Assignment reminders",
                    NotificationManager.IMPORTANCE_HIGH,
                )
            )
    }

    fun notificationsAllowed(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            context
                .getSystemService(NotificationManager::class.java)
                .getNotificationChannel(CHANNEL)
                .importance != NotificationManager.IMPORTANCE_NONE

    fun exactAlarmsAllowed() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    private fun key(task: Assignment) = "${task.userId}/${task.id}"

    private fun intent(key: String, time: Long = 0L, deliveryTime: Long = time) =
        Intent(context, ReminderReceiver::class.java)
            .setAction("edu.uph.learn.taskreminder.REMIND")
            .setData(
                Uri.Builder()
                    .scheme("taskreminder")
                    .authority("reminder")
                    .appendEncodedPath(key)
                    .build()
            )
            .putExtra("time", time)
            .putExtra("delivery_time", deliveryTime)

    private fun pending(key: String, time: Long = 0L, deliveryTime: Long = time) =
        PendingIntent.getBroadcast(
            context,
            0,
            intent(key, time, deliveryTime),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    @Synchronized
    fun update(task: Assignment) {
        val key = key(task)

        if (currentUserId() != task.userId) {
            return
        }
        if (prefs.getLong("revision:$key", 0) != task.updatedAt) {
            NotificationManagerCompat.from(context).cancel(key, 0)
            prefs.edit().putLong("revision:$key", task.updatedAt).remove("snooze:$key").apply()
        }

        alarms.cancel(pending(key))
        val tracked = prefs.getStringSet("keys", emptySet())!!.toMutableSet()
        tracked.remove(key)
        val delivered = context.getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE)
        if (task.isDeleted || task.isCompleted || !task.reminderEnabled) {
            prefs.edit().remove("snooze:$key").apply()
        }

        val snoozed = snoozedTime(task)
        val triggerTime =
            edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy.triggerTime(
                task,
                delivered.getLong(key, 0),
                snoozedTime = snoozed,
                deliveredSnooze = delivered.getLong("snooze:$key", 0),
            )

        if (triggerTime != null) {
            val pi =
                pending(
                    key,
                    requireNotNull(task.reminderTime),
                    if (snoozed > 0) {
                        snoozed
                    } else {
                        task.reminderTime
                    },
                )
            try {
                if (exactAlarmsAllowed()) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi)
                } else {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi)
                }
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

    fun snoozedTime(task: Assignment): Long =
        if (prefs.getLong("revision:${key(task)}", 0) == task.updatedAt) {
            prefs.getLong("snooze:${key(task)}", 0)
        } else {
            0
        }

    @Synchronized
    fun snooze(
        task: Assignment,
        scheduledTime: Long,
        sourceDeliveryTime: Long,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        val next =
            edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy.snoozeTime(
                task,
                currentUserId(),
                scheduledTime,
                now,
            ) ?: return false
        val key = key(task)
        val delivered = context.getSharedPreferences("delivered_reminders", Context.MODE_PRIVATE)
        if (delivered.getLong(key, 0) != scheduledTime) {
            return false
        }

        val previous = snoozedTime(task)
        if (sourceDeliveryTime == scheduledTime) {
            if (previous != 0L) {
                return false
            }
        } else if (
            previous != sourceDeliveryTime ||
                delivered.getLong("snooze:$key", 0) != sourceDeliveryTime
        ) {
            return false
        }

        prefs.edit().putLong("revision:$key", task.updatedAt).putLong("snooze:$key", next).apply()
        update(task)
        NotificationManagerCompat.from(context).cancel(key, 0)
        return true
    }

    @Synchronized
    fun cancelAll() {
        for (key in prefs.getStringSet("keys", emptySet())!!) {
            alarms.cancel(pending(key))
        }
        NotificationManagerCompat.from(context).cancelAll()
        prefs
            .edit()
            .apply {
                putStringSet("keys", emptySet())
                prefs.all.keys.filter { it.startsWith("snooze:") }.forEach(::remove)
            }
            .apply()
    }

    companion object {
        const val CHANNEL = "assignment_reminders"
        const val ACTION_SNOOZE = "edu.uph.learn.taskreminder.SNOOZE"
    }
}
