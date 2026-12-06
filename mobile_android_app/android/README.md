# Vehiwallet Android app

A native Kotlin + Jetpack Compose app (module `:nativeapp`, package `com.pratha.vehiwallet`).
It talks to Firebase directly and does not embed the web app. No Node.js is needed.

## Prerequisites

- JDK 17 or newer
- Android SDK (Android Studio, or the command-line tools) with platform 37.2 (Android Gradle Plugin 9.5 downloads it if the SDK licences are accepted)

If Gradle can't find the SDK, create `local.properties` here (it is git-ignored):

```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```

## Build and test (from this folder)

```powershell
.\gradlew.bat :nativeapp:testDebugUnitTest   # JVM unit tests
.\gradlew.bat :nativeapp:lintDebug           # Android Lint
.\gradlew.bat :nativeapp:assembleDebug       # debug APK
```

The debug APK is written to `nativeapp/build/outputs/apk/debug/nativeapp-debug.apk`.
Instrumented tests (`:nativeapp:connectedDebugAndroidTest`) need a running emulator or device.

## Configuration (optional)

Put these in `local.properties` or set them as environment variables:

| Key | Purpose | Default |
|---|---|---|
| `FIREBASE_API_KEY`, `FIREBASE_APP_ID`, `FIREBASE_PROJECT_ID`, `FIREBASE_GCM_SENDER_ID`, `FIREBASE_STORAGE_BUCKET` | Use your own Firebase project | the Vehiwallet project |
| `VEHIWALLET_ADMIN_UID` | UID of the admin account | Vehiwallet's admin |
| `VEHIWALLET_PREVIEW_EMAIL`, `VEHIWALLET_PREVIEW_PASSWORD` | Shared read-only demo account behind "Preview Mode" | Vehiwallet's demo account |
| `MAPS_API_KEY` | Google Maps / Places instead of OpenStreetMap | none (OpenStreetMap) |

See the root README's **Self-hosting** section for setting up your own Firebase project.

## Releases

Release APKs are built and signed by CI from a version tag. See [`RELEASING.md`](../../RELEASING.md).
