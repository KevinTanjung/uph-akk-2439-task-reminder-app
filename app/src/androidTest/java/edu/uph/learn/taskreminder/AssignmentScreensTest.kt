package edu.uph.learn.taskreminder

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.ui.dashboard.*
import edu.uph.learn.taskreminder.ui.profile.ReminderOptions
import edu.uph.learn.taskreminder.ui.theme.TaskReminderTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AssignmentScreensTest {
    @get:Rule val compose = createComposeRule()
    private fun task(id: String, date: LocalDate) = Assignment(id, "student", id, "Mobile Development",
        description = "Prepare the report.", dueDate = date.atTime(20, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        updatedAt = 1L)

    @Test fun dashboardSeeAllAndSyncRetryRemainReachableOnSmallScreens() {
        var retried = false
        val today = LocalDate.now()
        compose.setContent {
            TaskReminderTheme {
                Box(Modifier.height(500.dp)) {
                    DashboardContent(DashboardUiState(listOf(task("Distant task", today.plusWeeks(2))), false),
                        syncError = "Could not sync", onRetrySync = { retried = true })
                }
            }
        }
        compose.onNodeWithText("0 assignments").assertExists()
        compose.onNodeWithText("Retry cloud sync").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(retried) }
        compose.onNodeWithText("See all").performScrollTo().performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Distant task"))
        compose.onNodeWithText("Distant task").assertIsDisplayed()
    }

    @Test fun detailShowsDeadlineReminderAndRequiresDeletionConfirmation() {
        var deleted = false
        var edited = false
        val tomorrow = LocalDate.now().plusDays(1)
        val task = task("Proposal", tomorrow).let { it.copy(reminderEnabled = true, reminderTime = it.dueDate - 3 * 86_400_000) }
        compose.setContent {
            TaskReminderTheme { AssignmentDetailContent(task, onEdit = { edited = true }, onDelete = { deleted = true }) }
        }
        compose.onNodeWithText("Tomorrow").assertExists()
        compose.onNodeWithText("3 days before deadline").performScrollTo().assertIsDisplayed()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.cacheDir.resolve("assignment-detail-preview.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithText("Edit").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(edited) }
        compose.onNodeWithText("Delete assignment").performScrollTo().performClick()
        compose.runOnIdle { assertFalse(deleted) }
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertFalse(deleted) }
        compose.onNodeWithText("Delete assignment").performClick()
        compose.onNodeWithText("Delete", substring = false).performClick()
        compose.runOnIdle { assertTrue(deleted) }
    }

    @Test fun detailCompletionUpdatesAndSavingDisablesActions() {
        val task = mutableStateOf(task("Completed report", LocalDate.now().minusDays(1)))
        val saving = mutableStateOf(false)
        compose.setContent {
            TaskReminderTheme {
                AssignmentDetailContent(task.value, saving = saving.value,
                    onToggleComplete = { task.value = task.value.copy(isCompleted = true) })
            }
        }
        compose.onNodeWithText("Overdue").assertExists()
        compose.onNodeWithText("Mark as completed").performScrollTo().performClick()
        compose.onNodeWithText("Mark as incomplete").assertExists()
        compose.onNodeWithText("Completed", substring = false).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { saving.value = true }
        compose.onNodeWithText("Edit").assertIsNotEnabled()
        compose.onNodeWithText("Delete assignment").performScrollTo().assertIsNotEnabled()
    }

    @Test fun reminderOptionsIncludeTheThreeDefaultIntervalsFromTheDesign() {
        var selected by mutableLongStateOf(1440L)
        compose.setContent {
            TaskReminderTheme {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ReminderOptions(true, selected, {}, { selected = it })
                }
            }
        }
        for ((label, minutes) in listOf("1 day" to 1440L, "3 days" to 4320L, "1 week" to 10080L)) {
            compose.onNodeWithText("$label before deadline").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(minutes, selected) }
        }
    }
}
