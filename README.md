# AppBot

AppBot is a local-first Android automation project inspired by Tasker and MacroDroid.

## Current MVP

- Native Android app using Kotlin and Jetpack Compose.
- No INTERNET permission and no network SDK/dependency.
- Macros are stored locally in app-private SharedPreferences as JSON.
- User-enabled Android AccessibilityService can launch installed apps, click visible UI text, type into the focused field, tap/swipe coordinates, wait, and press Back.
- Compose UI can create macros and add the supported action types to each macro.
- Accessibility access is explicitly enabled by the user in Android Settings.

## Build

Requirements: Android Studio, JDK 17, Android SDK 35.

1. Open this repository in Android Studio.
2. Let Gradle sync resolve the Android build plugins and AndroidX dependencies.
3. Build and install the `app` configuration.
4. Open AppBot and enable **AppBot Automatisierung** under Android Settings → Accessibility.
5. Create a macro, add actions, and run it from the dashboard.

## Important limitations

This is an initial MVP, not feature parity with Tasker or MacroDroid yet. The current editor supports app launch by package name, click by visible text, text entry, coordinate tap, swipe, wait, and Back. Triggers, conditions, variables, loops, schedules, reliable background execution, import/export, and automated tests remain to be implemented.

Accessibility services can only interact with UI elements exposed by the target app and Android. Secure windows, protected content, custom-rendered controls, OEM restrictions, and Android background-start limits can prevent automation. The service must be explicitly enabled by the device owner.

## Privacy

The app requests no Internet permission. Macro data is stored in the app's private local preferences. Accessibility access is powerful: use it only for automations you create and trust.
