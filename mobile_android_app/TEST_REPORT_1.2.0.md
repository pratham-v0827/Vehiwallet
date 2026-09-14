# Native mobile 1.2.0 verification

## Scope and architecture

Repository: `G:\Vehiwallet`. Native module: `mobile_android_app/android/nativeapp`. Existing Kotlin/Compose, Hilt view models, Firebase repositories, and `FuelLogEngine` retained. Web code is outside this release. The supplied brief was reviewed before changes; no current mobile screenshots were attached in this continuation, so emulator renders of the actual implemented UI are the visual evidence.

## Changes under test

- Compact home and circular, swipeable monthly insight stories; observed distance and coverage-aware cost/km.
- Fuel create/edit validation, paired numeric inputs, 0–8 gauge control, retained legacy after-level values and delayed-location request guards.
- Fuel and service history with stable sort, search, inclusive calendar-date filters, station filters, explicit empty states, and complete record access.
- Native PDF/CSV/XLSX filtered/all fuel exports and separate PNG chart sharing using FileProvider read grants.
- Time-window analytics, grouped profile/settings, and single-top/restored primary navigation.
- Fresh server read and atomic batch for changed fuel entry plus downstream mileage patches; unknown/hidden fields excluded from edit patches.

## Automated checks

Final results (2026-09-14): build successful; all 66 JVM tests passed. Direct Android instrumentation returned `OK (10 tests)` in light mode at font scale 1.0 (36.634 s), then `OK (10 tests)` in dark mode at font scale 1.3 (33.561 s). Device: Medium Phone API 36.1, Android 16. Original emulator appearance settings were restored afterward. Lint: 0 errors, 37 warnings, 2 hints.

The finalized APK was installed successfully from `apk_release/vehiwallet_apk_1.2.0.apk`; cold startup reached the Android permission prompt, and declining location opened the normal login screen (Email, Password, Remember me, Forgot password, Preview App and Sign in). The emulator's Pixel Launcher briefly displayed its own ANR dialog; closing that launcher dialog allowed startup verification to continue. No Vehiwallet crash was observed. Package/version verified with `aapt`: `com.pratha.vehiwallet`, `1.2.0`, code `120`, min API 24, target API 36. `apksigner verify --verbose --print-certs` passed with the existing Android Debug certificate and v2 signature. SHA-256: `5619c85b6ae3ad20d7d830449e2fa2686b3a2c62838c3a6df5f5a93cfee05d11`.

JVM suite: 66 tests across pricing/mileage, form request guards, duplicate saves, legacy edit preservation, history queries, calendar boundaries, analytic coverage, workbook/CSV serialization and export layout. Final build results are recorded in the release README.

Emulator suite: `MobileExperienceTest`, with local in-memory fixtures (never production Firebase writes). Covers fuel edit/history/export sheet, full service history, profile navigation, story paging, analytics period selection, chart details, search/sort/filter, native PDF rendering, XLSX ZIP structure, CSV contents, PNG decoding, empty exports, and FileProvider sharing grants.

Initial emulator run was blocked by Espresso 3.6.1 calling a removed InputManager API on Android 16. Updated only Android test dependencies to Espresso 3.7.0 / AndroidX JUnit 1.3.0 using the [official fix notes](https://developer.android.com/jetpack/androidx/releases/test). Subsequent test-selector failures (duplicate labels and multiple dialog roots) were corrected without changing product behavior to satisfy tests.

## Reproduction

From `mobile_android_app/android`:

```powershell
.\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:assembleDebug :nativeapp:assembleDebugAndroidTest :nativeapp:lintDebug
# With an Android emulator connected:
.\gradlew.bat :nativeapp:connectedDebugAndroidTest
```

JVM XML results: `nativeapp/build/test-results/testDebugUnitTest/`. Lint report: `nativeapp/build/reports/lint-results-debug.html`. Local QA screenshots and sample exports are held under ignored `apk_release/qa_1.2.0/`; they use clearly identified synthetic local fixtures.

For retained local screenshots, the final runs installed the app/test APKs with `adb install -r`, then ran `adb shell am instrument -w com.pratha.vehiwallet.test/androidx.test.runner.AndroidJUnitRunner`. This avoids Gradle's post-test app uninstall clearing external app files. Pull ` /sdcard/Android/data/com.pratha.vehiwallet/files/` after the run. Visually reviewed home, edit/history, analytics, profile, dark large-text history, and rendered PDF output. The PDF now paints an explicit white page background; long Unicode text wraps and paginates without crossing the footer.

## Boundaries / release caveats

- No real-account Firebase create/edit/delete operations were performed. The repository batch and security-rule behavior still need staging/live-account acceptance testing with dedicated test data. No production data was modified.
- GPS permission, network loss and stale callbacks are guarded in code; callback policy is unit tested. A real outdoor GPS/station-provider accuracy test is not claimed.
- No physical phone, Play Store delivery, production signing-key validation, or multi-device concurrent-write test is claimed. Cross-device atomic read/modify/write serialization requires backend coordination.
- Existing framework/lint-plugin version and asset warnings are recorded rather than hidden. This is not an all-dependency upgrade.
- Preserves existing service save-time dates, other-charge behavior, authentication and repository deletion APIs. Native service editing/deletion and fuel deletion UI are not introduced.
- Delivered APK uses the established debug variant/signing identity, suitable for installation/testing, not a production-signed Play Store artifact.
