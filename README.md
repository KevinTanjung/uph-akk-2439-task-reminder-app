# Task Reminder

Task Reminder is an Android app for university coursework. Students can create assignments, see deadlines on a calendar, and receive notifications with an option to open the assignment or snooze it. Room keeps assignments available offline. Firebase Authentication manages sign-in, and Cloud Firestore synchronizes each user's assignments.

## Run locally

1. Open the repository in Android Studio and install Android SDK Platform 37. Use JDK 25 for Gradle, or let the checked-in Gradle toolchain provision it.
2. Sync the Gradle project and run the `app` configuration on an emulator or a phone with Android 8.0 or later.
3. Register or sign in with an email and password. Allow notifications when prompted. On supported Android versions, enable **Alarms & reminders** for more precise timing.

The checked-in Firebase Android configuration targets `taskreminder-4755e`. To use your own Firebase project, register Android package `edu.uph.learn.taskreminder`, replace `app/google-services.json`, enable Email/Password Authentication, and configure Firestore using the repository's rules.

## Build and test

```sh
sh gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
sh gradlew :app:connectedDebugAndroidTest
```

Start an emulator before running the connected tests. Live Firebase and background reminder scenarios are opt-in because they use temporary accounts and can change emulator settings.

## Install the signed APK

Open the signed release APK shared with the group on your Android phone. If Android asks, allow installation from the app you used to open the file. If a debug build with the same package is installed, export or sync any work you need before uninstalling it, since uninstalling removes local app data.

The signed APK can be shared directly. Distribution through Play Store Internal Testing requires a Play Console developer account and an uploaded Android App Bundle.
