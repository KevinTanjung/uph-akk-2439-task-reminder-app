package edu.uph.learn.taskreminder.ui.profile

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.auth.FirebaseAuth
import edu.uph.learn.taskreminder.TaskReminderApplication
import edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy
import edu.uph.learn.taskreminder.ui.component.InternalHeader
import edu.uph.learn.taskreminder.ui.component.PrimaryButton
import edu.uph.learn.taskreminder.ui.theme.*

@Composable
fun ReminderOptions(
    enabled: Boolean,
    minutes: Long,
    onEnabledChange: (Boolean) -> Unit,
    onMinutesChange: (Long) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as TaskReminderApplication
    var allowed by remember { mutableStateOf(app.scheduler.notificationsAllowed()) }
    var exact by remember { mutableStateOf(app.scheduler.exactAlarmsAllowed()) }
    var permissionError by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allowed = app.scheduler.notificationsAllowed()
                exact = app.scheduler.exactAlarmsAllowed()
                app.restoreReminders()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allowed = app.scheduler.notificationsAllowed()
            if (granted && allowed) {
                onEnabledChange(true)
                permissionError = false
            } else {
                permissionError = true
            }
        }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AssignmentCardBorder),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Enable Reminders",
                    color = Ink,
                    fontFamily = interFamily,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Notify me before assignment deadlines",
                    color = MutedText,
                    fontFamily = interFamily,
                )
            }
            Switch(
                modifier = Modifier.semantics { contentDescription = "Enable assignment reminder" },
                checked = enabled,
                colors = SwitchDefaults.colors(checkedTrackColor = PrimaryTeal),
                onCheckedChange = { value ->
                    if (!value) {
                        onEnabledChange(false)
                    } else if (app.scheduler.notificationsAllowed()) {
                        onEnabledChange(true)
                        permissionError = false
                    } else if (
                        Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionError = true
                    }
                },
            )
        }
    }

    if (permissionError || (enabled && !allowed)) {
        Text(
            "Notifications are blocked. Allow assignment reminders in Android settings.",
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
        ) {
            Text("Open notification settings")
        }
    }

    if (enabled) {
        Text(
            "REMINDER TIME",
            color = MutedText,
            fontFamily = interFamily,
            fontWeight = FontWeight.SemiBold,
        )
        ReminderPolicy.intervals.forEach { (value, label) ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border =
                    BorderStroke(
                        1.dp,
                        if (minutes == value) {
                            PrimaryTeal
                        } else {
                            AssignmentCardBorder
                        },
                    ),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(
                            selected = minutes == value,
                            role = Role.RadioButton,
                            onClick = { onMinutesChange(value) },
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = minutes == value,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = PrimaryTeal),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("$label before deadline", color = Ink, fontFamily = interFamily)
                }
            }
        }
        if (!exact && Build.VERSION.SDK_INT >= 31) {
            Text("Android may delay reminders. Allow alarms and reminders for more precise timing.")
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}"),
                        )
                    )
                }
            ) {
                Text("Allow precise reminders")
            }
        }
    }
}

@Composable
fun ReminderSettingsScreen(onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val prefs =
        remember(uid) {
            context.getSharedPreferences(
                "reminder_defaults_$uid",
                Context.MODE_PRIVATE,
            )
        }
    var enabled by rememberSaveable(uid) { mutableStateOf(prefs.getBoolean("enabled", false)) }
    var minutes by rememberSaveable(uid) { mutableLongStateOf(prefs.getLong("minutes", 1440)) }

    Column(
        Modifier.fillMaxSize()
            .background(WarmBackground)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        InternalHeader(
            "Reminder settings",
            "Choose defaults for new assignments. Existing reminders keep their settings.",
            onBack,
        )
        ReminderOptions(enabled, minutes, { enabled = it }, { minutes = it })
        PrimaryButton(
            "Save preferences",
            {
                prefs.edit().putBoolean("enabled", enabled).putLong("minutes", minutes).apply()
                onSaved()
            },
        )
    }
}
