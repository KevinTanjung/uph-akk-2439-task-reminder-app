package edu.uph.learn.taskreminder

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import edu.uph.learn.taskreminder.ui.profile.ReminderOptions
import edu.uph.learn.taskreminder.ui.theme.TaskReminderTheme
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

// Opt-in: the host runner resets permissions between these system-dialog tests.
@DeviceScenario
class ReminderPermissionDialogTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation
        get() = InstrumentationRegistry.getInstrumentation()

    private val ui
        get() = instrumentation.uiAutomation

    private fun showOptions(initiallyEnabled: Boolean = false) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("deviceScenarios") == "true")
        check(Build.HARDWARE in listOf("ranchu", "goldfish"))
        ui.serviceInfo =
            ui.serviceInfo.apply {
                flags =
                    flags or
                        AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            }
        compose.setContent {
            var enabled by remember { mutableStateOf(initiallyEnabled) }
            TaskReminderTheme { Column { ReminderOptions(enabled, 15, { enabled = it }, {}) } }
        }
    }

    private fun systemClick(predicate: (AccessibilityNodeInfo) -> Boolean) {
        fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) {
                return null
            }
            if (predicate(node)) {
                return node
            }
            for (i in 0 until node.childCount) find(node.getChild(i))?.let {
                return it
            }
            return null
        }
        val end = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < end) {
            val node = find(ui.rootInActiveWindow)
            if (node != null) {
                var target: AccessibilityNodeInfo = node
                while (!target.isClickable && target.parent != null) target =
                    requireNotNull(target.parent)
                assertTrue(target.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                return
            }
            SystemClock.sleep(100)
        }
        fun describe(node: AccessibilityNodeInfo?): String {
            if (node == null) {
                return ""
            }
            return "${node.viewIdResourceName}: ${node.text}\n" +
                (0 until node.childCount).joinToString("") { describe(node.getChild(it)) }
        }
        fail("System control was not found: ${describe(ui.rootInActiveWindow)}")
    }

    @Test
    fun denyThenGrantNotificationPermission() {
        showOptions()
        compose.onNodeWithContentDescription("Enable assignment reminder").performClick()
        systemClick {
            it.viewIdResourceName?.substringAfterLast('/') in
                setOf("permission_deny_button", "permission_deny_and_dont_ask_again_button")
        }
        compose.onNodeWithText("Notifications are blocked.", substring = true).assertExists()
        compose
            .onNodeWithContentDescription("Enable assignment reminder")
            .assertIsOff()
            .performClick()
        systemClick { it.viewIdResourceName?.endsWith("/permission_allow_button") == true }
        compose.onNodeWithContentDescription("Enable assignment reminder").assertIsOn()
        compose.onNodeWithText("Notifications are blocked.", substring = true).assertDoesNotExist()
    }

    @Test
    fun permanentDenialOffersAndroidSettings() {
        showOptions()
        repeat(2) {
            compose.onNodeWithContentDescription("Enable assignment reminder").performClick()
            systemClick {
                it.viewIdResourceName?.substringAfterLast('/') in
                    setOf("permission_deny_button", "permission_deny_and_dont_ask_again_button")
            }
            compose.onNodeWithContentDescription("Enable assignment reminder").assertIsOff()
        }
        compose.onNodeWithContentDescription("Enable assignment reminder").performClick()
        compose.onNodeWithText("Open notification settings").performClick()
        val end = SystemClock.uptimeMillis() + 10_000
        while (
            ui.rootInActiveWindow?.packageName?.toString() != "com.android.settings" &&
                SystemClock.uptimeMillis() < end
        ) SystemClock.sleep(100)
        assertEquals("com.android.settings", ui.rootInActiveWindow?.packageName?.toString())
    }

    @Test
    fun allowPreciseRemindersInSystemSettings() {
        showOptions(true)
        val alarms = instrumentation.targetContext.getSystemService(AlarmManager::class.java)
        assertFalse(alarms.canScheduleExactAlarms())
        compose.onNodeWithText("Allow precise reminders").performClick()
        systemClick { it.text?.toString() == "Allow setting alarms and reminders" }
        val end = SystemClock.uptimeMillis() + 10_000
        while (!alarms.canScheduleExactAlarms() && SystemClock.uptimeMillis() < end) SystemClock
            .sleep(100)
        assertTrue(alarms.canScheduleExactAlarms())
        assertTrue(ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        compose.onNodeWithText("Allow precise reminders").assertDoesNotExist()
    }
}
