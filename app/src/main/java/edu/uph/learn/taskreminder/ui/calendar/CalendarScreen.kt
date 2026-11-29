package edu.uph.learn.taskreminder.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import edu.uph.learn.taskreminder.ui.dashboard.DashboardAssignmentCard
import edu.uph.learn.taskreminder.ui.dashboard.DashboardAssignmentStatus
import edu.uph.learn.taskreminder.ui.dashboard.DashboardUiState
import edu.uph.learn.taskreminder.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarScreen(state: DashboardUiState, onAssignmentClick: (String) -> Unit) {
    var selectedDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedDay)
    val zone = ZoneId.systemDefault()
    val grouped = remember(state.assignments, zone) { assignmentsByDate(state.assignments, zone) }
    val assignments = grouped[selectedDate].orEmpty()
    val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
    val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    val today = LocalDate.now(zone)
    val now = System.currentTimeMillis()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(WarmBackground),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Calendar", color = Ink, fontFamily = interFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("See your workload before it gets busy.", color = MutedText, fontFamily = interFamily)
            }
        }
        item {
            MonthCalendar(
                selectedDate = selectedDate,
                dueDates = grouped.keys,
                onSelect = { selectedDay = it.toEpochDay() },
                onMonthChange = { delta -> selectedDay = selectedDate.plusMonths(delta).toEpochDay() }
            )
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(selectedDate.format(dateFormat), color = Ink, fontFamily = interFamily,
                    fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (!state.isLoading && state.error == null) {
                    Text("${assignments.size} ${if (assignments.size == 1) "assignment" else "assignments"}",
                        color = MutedText, fontFamily = interFamily)
                }
            }
        }
        when {
            state.isLoading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryTeal, modifier = Modifier.semantics {
                        contentDescription = "Loading assignments"
                    })
                }
            }
            state.error != null -> item {
                Text("Unable to load assignments. ${state.error}", color = Danger,
                    modifier = Modifier.padding(horizontal = 16.dp))
            }
            assignments.isEmpty() -> item {
                Text("No assignments due on this date.", color = MutedText,
                    fontFamily = interFamily, modifier = Modifier.padding(horizontal = 16.dp))
            }
            else -> items(assignments, key = { it.id }) { assignment ->
                val due = Instant.ofEpochMilli(assignment.dueDate).atZone(zone)
                val status = when {
                    assignment.isCompleted -> DashboardAssignmentStatus.COMPLETED
                    assignment.dueDate < now -> DashboardAssignmentStatus.OVERDUE
                    due.toLocalDate() == today -> DashboardAssignmentStatus.DUE_TODAY
                    due.toLocalDate() == today.plusDays(1) -> DashboardAssignmentStatus.DUE_TOMORROW
                    else -> DashboardAssignmentStatus.UPCOMING
                }
                DashboardAssignmentCard(
                    title = assignment.title, course = assignment.course,
                    dueLabel = due.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)),
                    dueTimeLabel = due.format(timeFormat), status = status,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClick = { onAssignmentClick(assignment.id) }
                )
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
private fun MonthCalendar(
    selectedDate: LocalDate,
    dueDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    onMonthChange: (Long) -> Unit
) {
    val month = YearMonth.from(selectedDate)
    val fullDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
    Surface(shape = RoundedCornerShape(24.dp), color = Color.White,
        border = BorderStroke(1.dp, AssignmentCardBorder)) {
        // Keep day targets at least 48dp; very narrow windows can scroll the month horizontally.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val calendarWidth = maxOf(maxWidth, 336.dp)
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Column(Modifier.width(calendarWidth).padding(vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                            modifier = Modifier.weight(1f), color = Ink, fontFamily = interFamily,
                            fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { onMonthChange(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month", tint = MutedText)
                        }
                        IconButton(onClick = { onMonthChange(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month", tint = MutedText)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(day, color = MutedText, fontFamily = interFamily)
                            }
                        }
                    }
                    monthCells(month).chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                if (date == null) {
                                    Spacer(Modifier.weight(1f).height(52.dp))
                                } else {
                                    val selected = date == selectedDate
                                    val hasAssignments = date in dueDates
                                    Box(Modifier.weight(1f).height(52.dp)
                                        .selectable(selected = selected, role = Role.Button,
                                            onClick = { onSelect(date) })
                                        .semantics {
                                            contentDescription = date.format(fullDate) +
                                                if (hasAssignments) ", assignments due" else ""
                                        }, contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(40.dp)
                                            .background(if (selected) PrimaryTeal else Color.Transparent, CircleShape),
                                            contentAlignment = Alignment.Center) {
                                            Text(date.dayOfMonth.toString(), color = if (selected) Color.White else Ink,
                                                fontFamily = interFamily, fontSize = 16.sp)
                                        }
                                        if (hasAssignments) {
                                            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                                                .size(6.dp).background(CoralAccent, CircleShape))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        CalendarLegend("Assignment Due", CoralAccent, Modifier.weight(1f))
                        CalendarLegend("Selected Date", PrimaryTeal, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegend(label: String, color: Color, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(label, color = MutedText, fontFamily = interFamily, fontSize = 12.sp)
    }
}
