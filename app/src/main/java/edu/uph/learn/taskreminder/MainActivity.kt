package edu.uph.learn.taskreminder

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import edu.uph.learn.taskreminder.navigation.AppNavigation
import edu.uph.learn.taskreminder.ui.theme.TaskReminderTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var notificationTask by
        mutableStateOf<Pair<String, String>?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readNotification(intent)
    }

    private fun readNotification(intent: Intent) {
        val id =
            intent.data
                ?.takeIf { it.scheme == "taskreminder" && it.host == "assignment" }
                ?.lastPathSegment
        val uid = intent.getStringExtra("user_id")
        if (id != null && uid != null) {
            notificationTask = uid to id
        }
    }

    override fun onResume() {
        super.onResume()
        (application as TaskReminderApplication).restoreReminders()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readNotification(intent)

        setContent {
            TaskReminderTheme {
                AppNavigation(notificationTask) {
                    notificationTask = null
                    intent.data = null
                    intent.removeExtra("user_id")
                }
            }
        }
    }
}
