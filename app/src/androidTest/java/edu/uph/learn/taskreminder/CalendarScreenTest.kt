package edu.uph.learn.taskreminder

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.ui.calendar.CalendarScreen
import edu.uph.learn.taskreminder.ui.dashboard.DashboardUiState
import edu.uph.learn.taskreminder.ui.theme.TaskReminderTheme
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CalendarScreenTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.now()
    private val fullDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

    @Test fun selectingDateShowsOnlyItsAssignmentsAndOpensDetails() {
        val date = today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1)
        var opened: String? = null
        compose.setContent {
            TaskReminderTheme {
                CalendarScreen(DashboardUiState(assignments = listOf(
                    task("later", date, 20), task("other", today, 12), task("earlier", date, 8)
                ), isLoading = false)) { opened = it }
            }
        }
        compose.onNodeWithContentDescription("${date.format(fullDate)}, assignments due")
            .performClick().assertIsSelected()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.cacheDir.resolve("calendar-preview.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithText("2 assignments").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("other").assertDoesNotExist()
        compose.onNodeWithText("earlier").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("earlier", opened) }
        compose.onNodeWithText("later").performScrollTo().assertIsDisplayed()
    }

    @Test fun monthNavigationAndSelectedDateSurviveRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            TaskReminderTheme { CalendarScreen(DashboardUiState(isLoading = false)) {} }
        }
        compose.onNodeWithContentDescription("Next month").performClick()
        val next = today.plusMonths(1)
        compose.onNodeWithContentDescription(next.format(fullDate)).assertIsSelected()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription(next.format(fullDate)).assertIsSelected()
        compose.onNodeWithContentDescription("Previous month").performClick()
        val previous = next.minusMonths(1)
        compose.onNodeWithContentDescription(previous.format(fullDate)).assertIsSelected()
        compose.onNodeWithText("No assignments due on this date.").performScrollTo().assertIsDisplayed()
    }

    @Test fun assignmentChangesRefreshMarkersAndList() {
        val state = mutableStateOf(DashboardUiState(isLoading = false))
        compose.setContent { TaskReminderTheme { CalendarScreen(state.value) {} } }
        compose.onNodeWithContentDescription(today.format(fullDate)).assertIsSelected()
        compose.runOnIdle {
            state.value = DashboardUiState(assignments = listOf(task("Synced assignment", today, 12)), isLoading = false)
        }
        compose.onNodeWithContentDescription("${today.format(fullDate)}, assignments due").assertIsSelected()
        compose.onNodeWithText("Synced assignment").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state.value = DashboardUiState(isLoading = false) }
        compose.onNodeWithText("Synced assignment").assertDoesNotExist()
        compose.onNodeWithText("No assignments due on this date.").performScrollTo().assertIsDisplayed()
    }

    @Test fun loadingAndErrorAreShownInsteadOfAnEmptyResult() {
        val state = mutableStateOf(DashboardUiState())
        compose.setContent { TaskReminderTheme { CalendarScreen(state.value) {} } }
        compose.onNodeWithContentDescription("Loading assignments").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("0 assignments").assertDoesNotExist()
        compose.runOnIdle { state.value = DashboardUiState(isLoading = false, error = "Database unavailable") }
        compose.onNodeWithText("Unable to load assignments. Database unavailable")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No assignments due on this date.").assertDoesNotExist()
    }

    private fun task(id: String, date: LocalDate, hour: Int) = Assignment(
        id = id, userId = "student", title = id, course = "Course",
        dueDate = date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        updatedAt = 0L
    )
}
