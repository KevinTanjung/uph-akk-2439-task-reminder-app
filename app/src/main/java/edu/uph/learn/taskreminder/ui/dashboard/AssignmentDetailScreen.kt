package edu.uph.learn.taskreminder.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.saveable.rememberSaveable
import edu.uph.learn.taskreminder.ui.component.currentTimeMillis
import edu.uph.learn.taskreminder.ui.theme.*
import edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.data.assignment.AssignmentService
import edu.uph.learn.taskreminder.ui.component.InternalHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AssignmentDetailScreen(task: Assignment, service: AssignmentService, onBack: () -> Unit, onEdit: () -> Unit) {
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun change(delete: Boolean) {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            try {
                if (delete) { service.delete(task.id); onBack() }
                else service.complete(task.id, !task.isCompleted)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { error = e.message ?: "Unable to save assignment." }
            finally { saving = false }
        }
    }
    AssignmentDetailContent(task, saving, error, onBack, onEdit,
        onToggleComplete = { change(false) }, onDelete = { change(true) })
}

@Composable
internal fun AssignmentDetailContent(
    task: Assignment,
    saving: Boolean = false,
    error: String? = null,
    onBack: () -> Unit = {},
    onEdit: () -> Unit = {},
    onToggleComplete: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    var deleting by rememberSaveable(task.id) { mutableStateOf(false) }
    val now = currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val due = Instant.ofEpochMilli(task.dueDate).atZone(zone)
    val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
    val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    Column(Modifier.fillMaxSize().background(WarmBackground).verticalScroll(rememberScrollState())
        .padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        InternalHeader("Assignment Details", "", onBack, action = {
            TextButton(onClick = onEdit, enabled = !saving) { Text("Edit", color = PrimaryTeal) }
        })
        Surface(shape = RoundedCornerShape(24.dp), color = PrimaryTeal, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AssignmentStatusBadge(task.deadlineStatus(now, zone))
                Text(task.title, color = Color.White, fontFamily = interFamily, fontSize = 26.sp,
                    fontWeight = FontWeight.Bold)
                Text(task.course, color = SoftMint, fontFamily = interFamily)
            }
        }
        Text("Deadline", color = MutedText, fontFamily = interFamily, fontWeight = FontWeight.SemiBold)
        DetailCard(due.format(dateFormat), due.format(timeFormat))
        Text("Reminder", color = MutedText, fontFamily = interFamily, fontWeight = FontWeight.SemiBold)
        val reminder = task.reminderTime
        val reminderLabel = if (task.reminderEnabled && reminder != null) {
            ReminderPolicy.intervals[(task.dueDate - reminder) / 60_000]?.let { "$it before deadline" }
                ?: Instant.ofEpochMilli(reminder).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH))
        } else "No notification scheduled"
        DetailCard(if (task.reminderEnabled) "Enabled" else "Off", reminderLabel)
        if (task.isCompleted && task.reminderEnabled) Text("Reminders are paused while this assignment is completed.",
            color = MutedText, fontFamily = interFamily)
        if (task.description.isNotBlank()) {
            Text("Notes", color = MutedText, fontFamily = interFamily, fontWeight = FontWeight.SemiBold)
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White,
                border = BorderStroke(1.dp, AssignmentCardBorder), modifier = Modifier.fillMaxWidth()) {
                Text(task.description, color = Ink, fontFamily = interFamily, modifier = Modifier.padding(16.dp))
            }
        }
        Text(if (task.syncStatus == "PENDING") "Saved on this device. Waiting for cloud sync." else "Synced with cloud",
            color = MutedText, fontFamily = interFamily, fontSize = 12.sp)
        error?.let { Text(it, color = Danger) }
        Button(onClick = onToggleComplete, enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Completed)) {
            Text(if (saving) "Saving..." else if (task.isCompleted) "Mark as incomplete" else "Mark as completed")
        }
        TextButton(onClick = { deleting = true }, enabled = !saving, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Delete assignment", color = Danger)
        }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Delete assignment?") },
        text = { Text("This removes the assignment and cancels its reminder on your devices after syncing.") },
        confirmButton = { TextButton(onClick = { deleting = false; onDelete() }) { Text("Delete", color = Danger) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } })
}

@Composable
private fun DetailCard(title: String, subtitle: String) {
    Surface(shape = RoundedCornerShape(20.dp), color = Color.White,
        border = BorderStroke(1.dp, AssignmentCardBorder), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = PrimaryTeal)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, color = Ink, fontFamily = interFamily, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = MutedText, fontFamily = interFamily)
            }
        }
    }
}
