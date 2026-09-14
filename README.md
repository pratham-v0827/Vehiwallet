# Vehiwallet

Vehiwallet is a vehicle expense tracker for recording fuel, service, and other vehicle costs. It provides a Firebase-backed web application and an Android application built from the same web surface with an additional native Jetpack Compose experience.

## Repository

- GitHub: https://github.com/pratham-v0827/Vehiwallet
- Default branch: `main`
- Change history: [`update_log.md`](update_log.md)
- APK release workspace: `apk_release/` (APK binaries ignored; release README tracked)

## Product capabilities

### Native Android 1.2.0

The native Compose app now has compact fuel and service entry/history tabs, circular monthly insight stories, period-based analytics, and grouped profile/settings screens. This release changes the native app only; the Capacitor web bundle and `web_app/` are unchanged.

- Fuel history combines text search, inclusive local-date and station filters, and seven deterministic sort orders. The filter sheet uses draft selections until Apply is pressed.
- Export either the current filtered/sorted rows or all fuel records as a real PDF, UTF-8 CSV, or XLSX workbook. Files are generated offline in app cache and shared through Android content URIs. Exports contain user details and notes: review the destination before sharing.
- Analytics supports 7D, 30D, 3M, 6M, 1Y and All windows. Tap bars for details, swipe to browse, and share individual chart images as PNG. Chart-image export supports at most 200 observations; select a shorter period when needed.
- Distance is observed between consistent logged odometer readings inside the selected period, not GPS trip distance. Incomplete coverage is labelled; unavailable distance/cost-per-km is not fabricated. Daily distance needs at least two readings on the same day. Litres represent fuel purchased, not necessarily consumed.
- A blank new fuel form can suggest nearby named stations using the existing Overpass provider. Suggestions match nearby results and recorded stations locally after a debounce. Manual entry works without permissions/network. Edits retain the saved station, including when an earlier location callback arrives late.
- Fuel updates preserve unknown Firestore fields and hidden legacy after-level/mileage settings. The changed entry and affected mileage fields commit in one batch. Saves require a fresh server read; offline writes and cross-device serialization are not provided by this client-only change.
- Service history is complete and searchable/filterable/sortable. Service entry retains its existing save-time date behavior. Native service edit/delete and native fuel deletion UI were not added; existing repository/web operations remain available.

Release details: [`apk_release/README.md`](apk_release/README.md). Verification and limitations: [`mobile_android_app/TEST_REPORT_1.2.0.md`](mobile_android_app/TEST_REPORT_1.2.0.md).

### Existing cross-platform capabilities

- Email/password authentication and role-aware admin access
- Fuel entry and history management
- Searchable and filterable fuel history
- Fuel entry editing and deletion with dependent mileage recalculation
- Linked fuel volume, price-per-litre, and total-cost calculations
- Full-tank and fuel-gauge mileage modes
- Service and other-charge tracking
- Dashboard summaries and analytics
- Profile, settings, help, and issue-reporting flows
- Responsive web layouts and Android navigation
- Location-assisted fuel-station lookup

## Architecture

### Web application

The production web app is a framework-free ES-module application in `web_app/`. HTML pages provide route-level screens, JavaScript modules provide screen behavior, and Firebase Auth/Firestore provide authentication and persistence.

Important entry points:

- `web_app/index.html` — application landing/auth entry
- `web_app/user_auth.html` — login and registration
- `web_app/web_page.html` — dashboard
- `web_app/fuel.html` and `web_app/fuel.js` — fuel entry and history
- `web_app/service.html` and `web_app/service.js` — service tracking
- `web_app/other_charges.html` and `web_app/other_charges.js` — other costs
- `web_app/analytics.html` and `web_app/analytics.js` — analytics
- `web_app/settings.html` and `web_app/settings.js` — preferences
- `web_app/admin.html` and `web_app/admin*.{html,js}` — administration
- `web_app/firebase_client.js` — Firebase client configuration
- `web_app/session_utils.js` — shared session, shell, formatting, and feedback helpers
- `web_app/styles.css` — shared visual system and responsive styling

### Android

`mobile_android_app/` contains the Capacitor wrapper and the native Android application.

- Capacitor wrapper: `mobile_android_app/android/app/`
- Native application: `mobile_android_app/android/nativeapp/`
- Native navigation/screens: `mobile_android_app/android/nativeapp/src/main/java/com/pratha/vehiwallet/navigation/`
- Native state and operations: `mobile_android_app/android/nativeapp/src/main/java/com/pratha/vehiwallet/feature/`
- Domain models and fuel rules: `mobile_android_app/android/nativeapp/src/main/java/com/pratha/vehiwallet/domain/`
- Firebase repositories: `mobile_android_app/android/nativeapp/src/main/java/com/pratha/vehiwallet/data/repository/`
- Shared Compose design system: `mobile_android_app/android/nativeapp/src/main/java/com/pratha/vehiwallet/core/designsystem/`

The native app uses Kotlin, Jetpack Compose, Navigation Compose, Hilt, Kotlin coroutines, Firebase Auth/Firestore, and DataStore. The fuel domain engine is centralized in `FuelLogEngine.kt` so pricing synchronization and mileage recalculation do not depend on a particular screen.

## Data model and persistence

Firestore collections currently used by the application:

- `users`
- `fuel_logs`
- `service_logs`
- `other_charges`

Fuel records may contain legacy or nullable values. New code must render missing historical values safely with a placeholder and must not fabricate data. Schema changes should be additive and backward compatible.

Mileage is derived from ordered fuel history according to the user’s configured method. When a fuel record is added, edited, or deleted, dependent mileage values are recalculated and persisted where supported.

## Local setup

### Requirements

- Git
- Node.js LTS and npm
- JDK 17
- Android SDK/Android Studio for Android builds
- A configured Firebase project for authenticated data access

Clone the repository and enter it:

```powershell
git clone https://github.com/pratham-v0827/Vehiwallet.git
cd Vehiwallet
```

The web app is static. Serve `web_app/` with a local web server; do not open Firebase module pages directly from `file://` URLs. For example, use VS Code Live Server or another static server.

Install Capacitor dependencies:

```powershell
cd mobile_android_app
npm install
```

Firebase client settings and Firestore rules must be configured for the target environment. Never commit private service-account credentials, signing keys, or local configuration files.

## Android build

From `mobile_android_app/`:

```powershell
npx cap copy android
cd android
.\gradlew.bat :nativeapp:testDebugUnitTest
.\gradlew.bat :nativeapp:assembleDebug
```

The native debug APK is produced at:

```text
mobile_android_app/android/nativeapp/build/outputs/apk/debug/nativeapp-debug.apk
```

Versioned release copies are kept locally in `apk_release/` using the format `vehiwallet_apk_<version>.apk`, for example `vehiwallet_apk_1.0.0.apk`. APK binaries are intentionally ignored by Git; the release notes and version history remain tracked in `apk_release/README.md` and `update_log.md`.

For the next release, increment both `versionName` and `versionCode` in `mobile_android_app/android/nativeapp/build.gradle`, build the APK, copy it to `apk_release/vehiwallet_apk_<new-version>.apk`, and update both release logs before committing.

The Capacitor wrapper APK, when built, is produced at:

```text
mobile_android_app/android/app/build/outputs/apk/debug/app-debug.apk
```

Release signing is intentionally not assumed. Use only approved repository or CI signing configuration for release builds.

## Testing and quality checks

Before committing a change, run the checks that apply to the touched area:

```powershell
node --check web_app/fuel.js
git diff --check
cd mobile_android_app/android
.\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:assembleDebug
```

Manual regression should cover authentication, dashboard navigation, fuel add/edit/delete, search and filters, pricing calculations, mileage recalculation, legacy records, settings, analytics, service, other charges, and responsive layouts. QA evidence belongs under `web_app/test_reports/`.

## Git workflow

Keep commits focused and descriptive. Before committing:

1. Inspect `git status` and preserve unrelated user changes.
2. Run relevant tests, syntax checks, and builds.
3. Review the complete diff for secrets, debug code, generated artifacts, and accidental deletions.
4. Add a dated entry to [`update_log.md`](update_log.md) describing the actual change and verification.
5. Commit with a meaningful message.
6. Push the current branch and confirm its upstream status.

Example:

```powershell
git status
git add README.md update_log.md <changed-files>
git commit -m "feat(fuel): improve historical entry management"
git push origin main
git status --short --branch
```

Do not force-push or discard changes that were not created for the current task.

## Security and data safety

- Do not commit API secrets, Firebase service-account files, keystores, passwords, or tokens.
- Preserve existing Firestore data and support nullable legacy fields.
- Keep authorization enforced by Firebase rules; client-side role checks are not a security boundary.
- Review generated APKs and build outputs before staging them.

## Project status

The latest completed overhaul is documented in [`update_log.md`](update_log.md). Known limitations and unverified checks must be recorded there instead of being implied as complete.
