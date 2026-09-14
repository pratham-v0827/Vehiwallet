# Vehiwallet

Vehiwallet is a vehicle expense tracker for recording fuel, service, and other vehicle costs. It provides a Firebase-backed web application and an Android application built from the same web surface with an additional native Jetpack Compose experience.

## Repository

- GitHub: https://github.com/pratham-v0827/Vehiwallet
- Default branch: `main`
- Change history: [`update_log.md`](update_log.md)
- APK release workspace: `apk_release/` (APK binaries ignored; release README tracked)

## Product capabilities

### Native Android 1.3.0

The native Compose app has compact fuel/service entry and history, monthly insight stories, shared fuel analytics, read-only record receipts, and an account/settings hub. Version 1.3.0 corrects interval calculations and refines navigation and branding; it does not rewrite the application. The Capacitor web bundle and `web_app/` are unchanged.

- Fuel history combines text search, inclusive local-date and station filters, and seven deterministic sort orders. The filter sheet uses draft selections until Apply is pressed.
- Export either the current filtered/sorted rows or all fuel records as a real PDF, UTF-8 CSV, or XLSX workbook. Files are generated offline in app cache and shared through Android content URIs. Exports contain user details and notes: review the destination before sharing.
- Home and Analytics default to the same **Last 6 Months** calendar window. Analytics also supports 7D, 30D, 3M, 1Y and All. Tap bars for details, swipe to browse, and share charts as PNG (at most 200 observations; shorten the period when needed).
- Distance uses the latest minus earliest valid **fuel** odometer in the period, never service readings, odometer sums or a fabricated zero for missing readings. Fewer than two valid events, decreasing chronology and conflicting duplicates fail gracefully. Daily distance needs two distinct-time fuel events on that day; overnight gaps are not interpolated.
- Estimated consumed litres exclude the newest fill by default. When both interval boundaries are explicitly full-tank records using the full-tank method, the existing replenishment convention is used instead: opening fill excluded, closing refill measures prior use. This does not mean the newly purchased fuel was consumed immediately.
- Fuel cost/km uses prior applicable fuel purchases divided by observed distance. It excludes the newest purchase, service and other costs, and is unavailable for zero distance or incomplete/invalid interval prices and quantities. This is an estimate, not exact tank-inventory valuation. Purchase/spend charts still show actual purchases, including the latest fill.
- A normal history tap opens read-only **Fuel Record Details**. Only the pencil/Edit action opens the form. Back/cancel returns to the record/history context. Details and receipts reuse the shared interval calculation for the previous fueling event through the selected record.
- Download an intentionally rendered receipt PNG with Android's file picker, share its image through the native share sheet, or export a PDF. Station and available address components are displayed separately; missing area/pincode is never invented.
- The home header uses a circular app icon and centered gradient wordmark. Profile holds account identity, Profile Settings, General Settings, Security Settings, Help, Feedback & Suggestions and confirmed Sign Out. Password management sends the existing secure reset link to the signed-in email.
- A blank new fuel form can suggest nearby named stations using the existing Overpass provider. Suggestions match nearby results and recorded stations locally after a debounce. Manual entry works without permissions/network. Edits retain the saved station, including when an earlier location callback arrives late.
- Fuel updates preserve unknown Firestore fields and hidden legacy after-level/mileage settings. The changed entry and affected mileage fields commit in one batch. Saves require a fresh server read; offline writes and cross-device serialization are not provided by this client-only change.
- Service history is complete and searchable/filterable/sortable. Service entry retains its existing save-time date behavior. Native service edit/delete and native fuel deletion UI were not added; existing repository/web operations remain available.

Release details: [`apk_release/README.md`](apk_release/README.md). Verification and limitations: [`mobile_android_app/TEST_REPORT_1.3.0.md`](mobile_android_app/TEST_REPORT_1.3.0.md). Earlier release evidence remains in [`mobile_android_app/TEST_REPORT_1.2.0.md`](mobile_android_app/TEST_REPORT_1.2.0.md).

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

The native app uses Kotlin, Jetpack Compose, Navigation Compose, Hilt, Kotlin coroutines, Firebase Auth/Firestore, and DataStore. `FuelLogEngine.kt` owns pricing synchronization and saved mileage recalculation. `FuelAnalytics.kt` owns fuel-only distance, estimated consumption and cost/km; `MobileInsights.kt` centralizes period filtering. `FuelRecordPresentation.kt` supplies shared receipt/detail rows and sanitized station addresses. No new Firestore schema or cached aggregate collection is required.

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

Manual regression should cover authentication, dashboard navigation, fuel add/edit/delete, search and filters, pricing calculations, mileage recalculation, legacy records, settings, analytics, service, other charges, and responsive layouts. Native release reports belong in `mobile_android_app/TEST_REPORT_<version>.md`; local screenshots/exports stay in the ignored APK workspace. Web QA reports belong under `web_app/test_reports/`.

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
