# AppBot

AppBot is a local-first Android automation project inspired by Tasker and MacroDroid.

## Current MVP

- Native Android app using Kotlin and Jetpack Compose.
- No `INTERNET` permission and no network SDK/dependency.
- Macros are stored locally in app-private SharedPreferences as JSON.
- User-enabled Android AccessibilityService can launch installed apps, click visible UI text, type into the focused field, tap/swipe coordinates, wait, and press Back.
- Compose UI can create macros and add the supported action types to each macro.
- Click recording starts by sending the device to the Android home screen. It stores ordered accessibility click events with the app package, view ID, visible label, normalized screen position, and time gap.
- Playback always returns to the Android home screen first, then replays recorded clicks in sequence. It prefers view ID/text selectors and falls back to the recorded relative screen position.
- Accessibility access is explicitly enabled by the user in Android Settings.

## Record a click sequence

1. Enable **AppBot Automatisierung** in Android Settings → Accessibility.
2. Create a macro in AppBot.
3. Tap **Aufzeichnen** on that macro. AppBot sends the device to the home screen and begins recording.
4. Perform the desired clicks, launching apps from the home screen as needed.
5. Open AppBot again and tap **Aufzeichnung speichern** on the same macro. The AppBot icon tap used to return to the editor is excluded automatically.
6. Tap **Start** to replay the sequence. Playback always begins at the home screen.

The recorder records accessibility `TYPE_VIEW_CLICKED` events. It works best with ordinary buttons, list items, and app-launcher icons that expose accessibility nodes. It does not record arbitrary raw touch input, swipes, typing, or gestures on custom-drawn surfaces that do not emit accessibility click events. A selector may become invalid if an app changes its UI. Coordinate fallback can be sensitive to screen layout, orientation, display scaling, popups, and different device sizes.

## APK builds and releases

The GitHub Actions workflow at `.github/workflows/android-apk.yml` builds an APK on every push to `main`, every pull request to `main`, and on manual workflow dispatch.

- Pull requests build the APK for validation but do not publish it.
- Every successful push to `main` publishes the APK directly as a GitHub prerelease named `build-<commit-sha>`.
- Push a tag such as `v0.2.0` to publish a versioned GitHub Release with the APK attached.
- No GitHub Actions artifact is used as the distribution channel; the APK is attached to the GitHub Release itself.
- The generated APK is currently a debug build suitable for testing. A separate production signing key and signed release build still need to be configured before distributing a production release.

## Build locally

Requirements: Android Studio, JDK 17, Android SDK 35, Gradle 8.9.

1. Open this repository in Android Studio.
2. Let Gradle sync resolve the Android build plugins and AndroidX dependencies.
3. Build the `app` configuration.
4. Install the generated debug APK from `app/build/outputs/apk/debug/app-debug.apk`.

## Important limitations

This is an initial MVP, not feature parity with Tasker or MacroDroid yet. Triggers, conditions, variables, loops, schedules, reliable background execution, import/export, and automated tests remain to be implemented.

Accessibility services can only interact with UI elements exposed by the target app and Android. Secure windows, protected content, custom-rendered controls, OEM restrictions, and Android background-start limits can prevent automation. The service must be explicitly enabled by the device owner.

## Privacy

The app requests no Internet permission. Macro data and recorded click sequences are stored in the app's private local preferences. Accessibility access is powerful and can expose visible UI information to the automation service: record only when you intend to capture a sequence, then stop and save the recording.
