package edu.uph.learn.taskreminder.ui.dashboard

import androidx.compose.foundation.layout.*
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
import java.text.DateFormat
import java.util.Date

@Composable
fun AssignmentDetailScreen(task: Assignment, service: AssignmentService, onBack: () -> Unit, onEdit: () -> Unit) {
    var deleting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun change(delete: Boolean) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                if (delete) { service.delete(task.id); onBack() }
                else service.complete(task.id, !task.isCompleted)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { error = e.message ?: "Unable to save assignment." }
            finally { saving = false }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        InternalHeader("Assignment details", task.course, onBack)
        Card(colors = CardDefaults.cardColors(containerColor = edu.uph.learn.taskreminder.ui.theme.PrimaryTeal), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (task.isCompleted) "Completed" else if (task.dueDate < System.currentTimeMillis()) "Overdue" else "Upcoming", color = androidx.compose.ui.graphics.Color.White)
                Text(task.title, style = MaterialTheme.typography.headlineSmall, color = androidx.compose.ui.graphics.Color.White)
                Text(task.course, color = androidx.compose.ui.graphics.Color.White)
            }
        }
        Text("Deadline", style = MaterialTheme.typography.titleMedium)
        Text(DateFormat.getDateTimeInstance().format(Date(task.dueDate)))
        if (task.description.isNotBlank()) {
            Text("Notes", style = MaterialTheme.typography.titleMedium)
            Text(task.description)
        }
        Text("Reminder", style = MaterialTheme.typography.titleMedium)
        Text(if (task.reminderEnabled && task.reminderTime != null)
            "Reminder: ${DateFormat.getDateTimeInstance().format(Date(task.reminderTime))}" else "Reminder off")
        if (task.isCompleted) Text("Reminders are paused while this assignment is completed.")
        Text(if (task.syncStatus == "PENDING") "Saved on this device. Waiting for cloud sync." else "Synced with cloud")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = onEdit, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Edit assignment") }
        OutlinedButton(onClick = { change(false) }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
            Text(if (task.isCompleted) "Mark as incomplete" else "Mark as completed")
        }
        TextButton(onClick = { deleting = true }, enabled = !saving) { Text("Delete assignment", color = MaterialTheme.colorScheme.error) }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Delete assignment?") },
        text = { Text("This removes the assignment and cancels its reminder on your devices after syncing.") },
        confirmButton = { TextButton(onClick = { deleting = false; change(true) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } })
}
