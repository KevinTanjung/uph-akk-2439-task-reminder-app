# Emulator permission and background-reminder tests

Verified on 30 November 2026 using the English-language `Medium_Phone_API_37.0` Android 17 emulator.

## Results

| Scenario | Result |
| --- | --- |
| Deny notification permission, retry and allow in the real system dialog | Passed; reminders stay off on denial and turn on after permission is granted. |
| Deny twice, retry, then open notification settings | Passed; permanent denial offers the Android Settings route. |
| Grant precise-alarm access in the real Alarms & reminders Settings screen | Passed; access becomes available and the app removes its timing warning on return. |
| Kill the process, then reopen with a saved snooze | Passed after the startup fix; the original snooze timestamp remains intact. |
| Kill the app process and wait for a scheduled alarm | Passed; AlarmManager starts the receiver and a system notification is posted. |
| Force deep Doze with the screen off and app process absent | Passed; notification delivery is observed while the device remains in `IDLE`. The app has no permanent Doze exemption. |
| Reboot the emulator and wait without reopening the app | Passed; the restore receiver rescheduled the saved alarm and the notification appeared without opening the app. Android deferred the boot broadcast, so this was a late catch-up delivery. |

These delivery scenarios use actual scheduled AlarmManager alarms. They do not manually broadcast to the reminder receiver. The host verifies both the receiver's delivery marker and the notification's presence in Android's notification service. The reboot scenario performs an actual `adb reboot` and leaves time for the saved alarm to become due after boot.

The reboot notification was observed about 59 seconds after its original trigger while Android's boot broadcast remained pending. This verifies recovery after reboot, not a guarantee of punctual delivery during system startup. The Doze and closed-process runs posted the expected notifications shortly after their triggers.

The normal-power closed-app case was also repeated independently after explicitly clearing forced Doze and checking `ACTIVE` state. Ordinary regression checks passed afterward: 19 JVM tests, 16 Android tests, and lint with no errors.

## Bug fixed

`TaskReminderApplication` previously called `cancelAll()` for the first restored authentication callback after every process start. That erased persistent snoozes. Startup now preserves reminder state for a restored signed-in session; logout and account changes still cancel reminders. A failing real process-restart probe reproduced the issue before the fix, and the same scenario passed afterward.

## Reproduce

Use a signed-out, disposable emulator with API 33 or later and English system UI. The suite changes permission and power settings, reboots the device, and creates one temporary Email/Password user in `taskreminder-4755e`. It refuses to replace an existing account. Assignment fixtures stay in Room and are not uploaded to Firestore. Cleanup deletes its temporary user and local fixture rows and restores permission settings and normal power state.

From the repository root, with the Android SDK and JDK configured:

```sh
sh gradlew :app:assembleDebug :app:assembleDebugAndroidTest
"$ANDROID_HOME/platform-tools/adb" -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
"$ANDROID_HOME/platform-tools/adb" -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
python3 scripts/test-background-reminders.py --serial emulator-5554 --output app/build/reports/reminder-device
```

The serial is explicit so the script cannot accidentally operate on a physical phone. `--phase permissions`, `snooze`, `closed`, `reboot` or `doze` can run a single group. Full execution takes several minutes because it waits for real alarm delivery and device boot.

The two new test classes are excluded from ordinary Gradle connected tests. The host runner opts into each phase with `deviceScenarios=true`. Runtime system-dialog tests use Android's existing accessibility automation APIs; no new library dependency is needed.

Logs and delivery observations are written beneath the chosen output directory. Build outputs and account-specific fixture identifiers are not committed to Git.

## Limits

The closed-app test kills the process after sending the app to the background. Android's explicit **Force stop** action intentionally cancels pending intents until user interaction removes the app from the stopped state; it is not a supported way to keep reminders running. See [Android's stopped-state documentation](https://developer.android.com/about/versions/15/behavior-changes-all#stopped-state).

Exact-alarm access is granted for the timed delivery scenarios. Without that access, the app uses Android's inexact fallback and explains that reminders may be delayed. See [alarm scheduling](https://developer.android.com/develop/background-work/services/alarms) and [testing Doze](https://developer.android.com/training/monitoring-device-state/doze-standby#testing_doze).

Physical-device behavior, manufacturer battery restrictions, and exact timing across other Android versions remain unverified.
