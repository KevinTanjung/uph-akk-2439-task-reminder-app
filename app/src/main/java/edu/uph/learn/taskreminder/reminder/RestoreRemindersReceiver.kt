package edu.uph.learn.taskreminder.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import edu.uph.learn.taskreminder.TaskReminderApplication

class RestoreRemindersReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (
            intent.action in
                setOf(
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
                )
        ) {
            val result = goAsync()
            (context.applicationContext as TaskReminderApplication).restoreReminders {
                result.finish()
            }
        }
    }
}
