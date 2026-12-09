# Asclepius

Asclepius is an Android health companion prototype built with Kotlin and Jetpack Compose. The debug build lets you explore a health dashboard, wellness logging, reminder flows, and a simulated wearable connection with a demo account.

## Run the demo

1. Open the repository root in Android Studio with Android SDK 36 installed. Use a Gradle JDK compatible with the project wrapper and an emulator or device running Android 8.0 (API 26) or later.
2. Register an Android app with package name `com.health.companion` in your own Firebase project and download its `google-services.json` into `app/`. The Google Services Gradle plugin reads this file at build time.
3. Sync Gradle, select the `debug` build variant, and run `app`. On the sign-in screen, choose **Continue as Alex Carter** to open the demo account.

To build from the terminal on Windows, run `gradlew.bat :app:assembleDebug`.

## Optional integrations

- **NVIDIA NIM** powers assistant chat, insights, and report analysis. For local development, add `nvidia.api.key` to the root `local.properties` and rebuild. The current implementation embeds this key in the APK for local development. Use synthetic demo records with the service and keep builds containing a key private.
- **Google Sign-In** is selected in release builds. Configure Google as a Firebase Authentication provider and register the SHA-1 fingerprint of your release signing key.
- **Wearables** use a demo pairing and syncing flow. The Android integration classes provide starting points for connecting physical devices.

This is a portfolio prototype for technical demonstration. The AI features are intended for experimenting with synthetic data and have no clinical validation.

## Project layout

| Directory | Role |
| --- | --- |
| `app/` | Android entry point, navigation, settings, and reminder receivers |
| `feature/` | Compose screens and view models for the dashboard, assistant, reports, wellness log, and sign-in |
| `core/` | Shared models, use cases, Room storage, repositories, Hilt bindings, AI, device integration, and design components |
| `gradle/` | Gradle wrapper and dependency version catalog |
