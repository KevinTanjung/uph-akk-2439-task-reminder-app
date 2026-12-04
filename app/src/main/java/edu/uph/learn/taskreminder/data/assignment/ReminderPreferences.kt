package edu.uph.learn.taskreminder.data.assignment

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

data class ReminderDefaults(val enabled: Boolean = false, val minutes: Long = 1440)

class ReminderPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: FirebaseAuth,
) {
    private fun preferences() = auth.currentUser?.uid?.let {
        context.getSharedPreferences("reminder_defaults_$it", Context.MODE_PRIVATE)
    }

    fun read(): ReminderDefaults = preferences()?.let {
        ReminderDefaults(it.getBoolean("enabled", false), it.getLong("minutes", 1440))
    } ?: ReminderDefaults()

    fun save(defaults: ReminderDefaults) {
        preferences()?.edit()?.putBoolean("enabled", defaults.enabled)
            ?.putLong("minutes", defaults.minutes)?.apply()
    }
}
