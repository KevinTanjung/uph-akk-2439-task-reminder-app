package edu.uph.learn.taskreminder

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import edu.uph.learn.taskreminder.ui.auth.RegisterScreen
import edu.uph.learn.taskreminder.ui.auth.ResetPasswordScreen
import edu.uph.learn.taskreminder.ui.dashboard.CreateAssignmentScreen
import edu.uph.learn.taskreminder.ui.theme.TaskReminderTheme
import org.junit.Rule
import org.junit.Test

class FormsTest {
    @get:Rule val compose = createAndroidComposeRule<FormTestActivity>()

    @Test fun assignmentValidationKeepsValuesAndDateTimeControlsAreAccessible() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { TaskReminderTheme { CreateAssignmentScreen({}, {}) } }
        compose.onNodeWithContentDescription("Assignment Name").performTextInput("Course report")
        compose.onNodeWithText("Save Assignment").performScrollTo().performClick()
        compose.onNodeWithText("Course or subject is required.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Assignment Name").assertTextContains("Course report")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("Assignment Name").assertTextContains("Course report")
        compose.onNodeWithContentDescription("Choose due date", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("OK").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithContentDescription("Choose due time", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Select Due Time").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
    }

    @Test fun registrationRejectsInvalidEmailWeakPasswordAndMismatchedConfirmation() {
        compose.setContent { TaskReminderTheme { RegisterScreen({}, {}) } }
        compose.onNodeWithContentDescription("Email Address").performTextInput("invalid")
        compose.onNodeWithContentDescription("Password", substring = false).performScrollTo().performTextInput("short")
        compose.onNodeWithContentDescription("Confirm Password").performScrollTo().performTextInput("different")
        compose.onNodeWithText("Create Account").performScrollTo().performClick()
        compose.onNodeWithText("Enter a valid email address.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Password must be at least 8 characters.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Passwords do not match.").performScrollTo().assertIsDisplayed()
    }

    @Test fun resetPasswordRetainsEmailAndValidatesWithoutSendingMail() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { TaskReminderTheme { ResetPasswordScreen({}) } }
        compose.onNodeWithContentDescription("Email Address").performTextInput("invalid-email")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("Email Address").assertTextContains("invalid-email")
        compose.onNodeWithText("Send Reset Instructions").performScrollTo().performClick()
        compose.onNodeWithText("Enter a valid email address.").performScrollTo().assertIsDisplayed()
    }
}
