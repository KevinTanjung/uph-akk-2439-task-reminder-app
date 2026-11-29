package edu.uph.learn.taskreminder.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.uph.learn.taskreminder.ui.theme.CoralAccent
import edu.uph.learn.taskreminder.ui.theme.Danger
import edu.uph.learn.taskreminder.ui.theme.Ink
import edu.uph.learn.taskreminder.ui.theme.MutedText
import edu.uph.learn.taskreminder.ui.theme.PrimaryTeal
import edu.uph.learn.taskreminder.ui.theme.SoftMint
import edu.uph.learn.taskreminder.ui.theme.WarmBackground
import edu.uph.learn.taskreminder.ui.component.currentTimeMillis
import java.time.Instant
import java.time.ZoneId

private enum class AssignmentFilter {
    TODAY,
    THIS_WEEK,
    ALL_TASKS
}

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onProfileClick: () -> Unit = {},
    onAssignmentClick: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as edu.uph.learn.taskreminder.TaskReminderApplication
    val syncError by app.repository.syncError.collectAsStateWithLifecycle()
    DashboardContent(uiState, syncError, onProfileClick, onAssignmentClick) {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid?.let(app.repository::retrySync)
    }
}

@Composable
internal fun DashboardContent(
    uiState: DashboardUiState,
    syncError: String? = null,
    onProfileClick: () -> Unit = {},
    onAssignmentClick: (String) -> Unit = {},
    onRetrySync: () -> Unit = {}
) {
    var selectedFilter by rememberSaveable { mutableStateOf(AssignmentFilter.TODAY) }
    val assignments = uiState.assignments.filterNot { it.isDeleted }.sortedBy { it.dueDate }
    val clock = currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(clock).atZone(zone).toLocalDate()
    val week = assignmentsDueThisWeek(assignments, today, zone)
    val dueSoon = week.count { !it.isCompleted && it.dueDate > clock }
    val completed = week.count { it.isCompleted }
    val visibleAssignments = when (selectedFilter) {
        AssignmentFilter.TODAY -> assignments.filter { Instant.ofEpochMilli(it.dueDate).atZone(zone).toLocalDate() == today }
        AssignmentFilter.THIS_WEEK -> week
        AssignmentFilter.ALL_TASKS -> assignments
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBackground)
            .padding(horizontal = 24.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
    ) {
        item {
        Spacer(Modifier.height(24.dp))

        // Greeting and profile
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = greetingForCurrentTime(),
                    fontSize = 14.sp,
                    color = MutedText
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Let's get things done",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
            }

            Surface(
                onClick = onProfileClick,
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = PrimaryTeal.copy(alpha = 0.12f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = "User profile",
                    tint = PrimaryTeal,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // Weekly summary
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = PrimaryTeal
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "YOUR WEEK AT A GLANCE",
                    fontSize = 10.sp,
                    color = Color.White,
                    letterSpacing = 1.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "${week.size} ${if (week.size == 1) "assignment" else "assignments"}",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "$dueSoon due soon · $completed completed",
                    fontSize = 12.sp,
                    color = Color.White
                )

                Spacer(Modifier.height(16.dp))

                LinearProgressIndicator(
                    progress = {
                        if (week.isEmpty()) 0f
                        else completed.toFloat() / week.size
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                    color = CoralAccent,
                    trackColor = Color(0xFF6B9694),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        syncError?.let { message ->
            Text(message, color = Danger)
            androidx.compose.material3.TextButton(onClick = onRetrySync) { Text("Retry cloud sync") }
        }
        if (assignments.any { it.syncStatus == "PENDING" }) Text("Changes saved on this device. Waiting for cloud sync.", color = MutedText)

        // Coming up section
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Coming up", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = Ink, modifier = Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = { selectedFilter = AssignmentFilter.ALL_TASKS }) {
                        Text("See all", color = PrimaryTeal)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPill(
                        text = "Today",
                        selected = selectedFilter == AssignmentFilter.TODAY,
                        modifier = Modifier.weight(1f)
                    ) {
                        selectedFilter = AssignmentFilter.TODAY
                    }

                    FilterPill(
                        text = "This Week",
                        selected = selectedFilter == AssignmentFilter.THIS_WEEK,
                        modifier = Modifier.weight(1f)
                    ) {
                        selectedFilter = AssignmentFilter.THIS_WEEK
                    }

                    FilterPill(
                        text = "All Tasks",
                        selected = selectedFilter == AssignmentFilter.ALL_TASKS,
                        modifier = Modifier.weight(1f)
                    ) {
                        selectedFilter = AssignmentFilter.ALL_TASKS
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        }
        when {
            uiState.isLoading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryTeal)
                }
            }

            uiState.error != null -> item {
                Text(
                    text = uiState.error ?: "Unable to load assignments",
                    color = Danger,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            visibleAssignments.isEmpty() -> item {
                Text(
                    text = when (selectedFilter) {
                        AssignmentFilter.TODAY ->
                            "No assignments due today."

                        AssignmentFilter.THIS_WEEK ->
                            "No assignments due this week."

                        AssignmentFilter.ALL_TASKS ->
                            "No assignments yet."
                    },
                    color = MutedText,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            else -> items(visibleAssignments, key = { it.id }) { assignment ->
                DashboardAssignmentCard(
                    title = assignment.title,
                    course = assignment.course,
                    dueLabel = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                        .format(java.util.Date(assignment.dueDate)),
                    dueTimeLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                        .format(java.util.Date(assignment.dueDate)),
                    status = assignment.deadlineStatus(clock, zone),
                    onClick = { onAssignmentClick(assignment.id) }
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(50),
        color = if (selected) SoftMint else Color.Transparent
    ) {
        Box(
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = if (selected) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Normal
                },
                color = if (selected) PrimaryTeal else MutedText
            )
        }
    }
}

private fun greetingForCurrentTime(): String {
    return when (java.time.LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
}
