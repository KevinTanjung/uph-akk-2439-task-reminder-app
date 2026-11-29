# Proposal and UI implementation review

Reviewed on 30 November 2026 against `Proposal - Task Reminder App (Chapter I-III).pdf`, the supplied screen flow, and UI designs 01–04.

## Requirement coverage

| Proposal requirement | Implementation |
| --- | --- |
| FR-01–04: register, sign in, sign out, retain session | Firebase Email/Password Authentication; authentication listener protects routes and restores the Firebase session. |
| FR-05–06: create assignments and enter details | Assignment form stores title, course, notes, deadline and optional reminder; validation preserves entered values. |
| FR-07–10: view, edit, delete, complete | Dashboard/calendar open details; edits persist locally; deletion requires confirmation; completion can be reversed. |
| FR-11: order by deadline | Room queries and dashboard/calendar lists order tasks by deadline. |
| FR-12–13: calendar and selected date | Monday-first month grid, month navigation, deadline markers, saved selection and selected-date task list. |
| FR-14: deadline status | Dashboard, calendar and details share upcoming, today, tomorrow, overdue and completed status handling; visible screens refresh the clock every minute. |
| FR-15–16: reminder configuration | Per-assignment reminder toggle and six intervals; account-specific defaults apply to new assignments. Elapsed reminder times are rejected. |
| FR-17: notifications | AlarmManager schedules on-device notifications; notification opens the assignment. A five-minute Snooze action is available when enough time remains before the deadline. |
| FR-18: update/cancel reminders | Updates replace alarms; completion, deletion and sign-out cancel relevant reminders. Snoozes are tied to the assignment revision and persist across app recreation. |
| FR-19–21: persistence, ownership, offline access | Room stores assignments first; WorkManager uploads pending changes; Firestore listener merges remote updates. Queries and rules isolate users. |

## Gaps completed in this review

- Corrected the weekly summary to count the current Monday–Sunday week, with matching filters and completion progress.
- Added the design's See all action and made the whole dashboard scroll on smaller screens.
- Completed the assignment detail and reminder settings layouts using the supplied palette and existing components.
- Added consistent status badges to assignment details and shared date logic across screens.
- Implemented persistent, local notification snoozing with stale-action and duplicate-tap checks.
- Labelled form inputs and date/time controls for accessibility; password fields use the password keyboard type.
- Disabled authentication submission buttons while requests are running, retained email through restoration and preserved coroutine cancellation.
- Made Retry reattach the Firestore listener as well as retry queued uploads. Firebase documents that a listener stops receiving events after a terminal listen error: https://firebase.google.com/docs/firestore/query-data/listen#handle_listen_errors
- Applied the supplied light colour palette consistently rather than inheriting Android dynamic or dark text colours over fixed light backgrounds.

## Verification

- 19 JVM unit tests passed, including local-date statuses, calendar boundaries, weekly filters, validation, sync conflict policy and reminder/snooze eligibility.
- 16 local Android tests passed on the API 37 emulator. Coverage includes migration, account isolation in Room, calendar selection/restoration, small-screen dashboard navigation, detail actions, reminder intervals, accessible form validation and snooze persistence/cancellation.
- The opt-in live test passed against `taskreminder-4755e`: offline save, reconnect/upload, listener restart through Retry, another client's edits, denial of another account's reads/writes, notification Open/Snooze actions, completion and deletion. Temporary accounts were deleted afterward.
- Debug APK and Android test APK built successfully. Lint reported no errors; non-blocking style, resource and dependency-update warnings remain.
- Rendered calendar and assignment-detail screenshots were inspected. Preview fixtures contain sample assignment data.

Local checks: `sh gradlew :app:testDebugUnitTest :app:assembleDebug :app:connectedDebugAndroidTest :app:lintDebug` with the configured Android SDK and JDK. The normal Android suite excludes the live test. Run `AssignmentLiveSyncTest` only with its explicit `liveSync=true` argument on a signed-out emulator; it creates temporary users in the real project and changes emulator connectivity.

Additional opt-in emulator verification now covers real permission dialogs, process death, deep Doze and reboot recovery. See [the device testing record](reminder-device-testing.md) for the cold-start snooze fix, test commands and observed boot delay.

## Practical limits

Physical devices, manufacturer battery restrictions and delivery through a real email inbox were not tested. Android can delay alarms when precise-alarm access is unavailable; the app explains the setting. Reminder defaults and snoozes are local to a device; assignments and their original reminder settings sync through Firestore. Recurring tasks and university-portal imports are outside the supplied requirements.
