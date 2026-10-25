# Vehiwallet

Vehiwallet is a vehicle expense tracker for recording fuel, service, and other vehicle costs. It provides a Firebase-backed web application and an Android application built from the same web surface with an additional native Jetpack Compose experience.

## Repository

- GitHub: https://github.com/pratham-v0827/Vehiwallet
- Default branch: `main`
- Change history: [`update_log.md`](update_log.md)
- APK release workspace: `apk_release/` (APK binaries ignored; release README tracked)

## Product capabilities

### Native Android 1.5.0

The native Compose app covers fuel, service and other-expense tracking with insights, receipts and an account hub, built on a shared design system (`core/designsystem`). Version 1.5.0 makes station lookup reliable, adds type-ahead and a map picker, fills the station address into separate fields, and redesigns every screen. Navigation has five tabs: Home, Fuel, Expenses (Service and Other), Insights and Profile.

- **Station lookup.** The fuel form asks for location from the form only (never at launch, and at most once per visit automatically). It takes a high-accuracy fix (up to 12 s, stops at ±25 m; a precise fix under 30 s old is reused) and lists mapped fuel stations within 3 km, nearest first. A station is filled in automatically only at ±50 m accuracy or better, within 150 m, and with no other pump within 40 m of it. Otherwise the user picks from the nearby chips, the type-ahead (nearby matches, provider search and past stations) or the map picker (tappable pins, nearest-first list, "Search this area", search by name). Typing a station always works.
- **Station providers** (`data/places`). Without configuration: OpenStreetMap via Photon (nearby and type-ahead) with Nominatim as fallback, and osmdroid map tiles. With `MAPS_API_KEY=<key>` in the git-ignored `mobile_android_app/android/local.properties` (or the `MAPS_API_KEY` environment variable), the app switches automatically to Google Places API (New) and a Google map. Enable Maps SDK for Android and Places API (New) on a billing-enabled project, and restrict the key to package `com.pratha.vehiwallet` and the signing-certificate SHA-1; the app sends both with each request. Never commit the key.
- **Address.** Area, City, PIN code and State are separate fields, filled from the chosen station. The device geocoder's PIN code is preferred over map data, which often carries a city-wide PIN. PIN codes must be 6 digits starting 1–9. Missing parts stay blank.
- **Stats semantics (`FuelAnalytics.forWindow`).** Distance is measured **fill to fill**. A period counts the intervals that end inside it, anchored on the last fill **before** the period, so the drive into the period is included. Readings that are missing, zero or out of sequence are **skipped** using the longest non-decreasing odometer sequence; their purchases still count, and Home/Analytics show a red "fix it in Fuel → History" note. Litres used per interval: the closing refill between full-tank boundaries (full-tank method), otherwise the fuel bought at the opening fill. Cost/km divides purchases before each closing fill by the distance of intervals with complete price data. Service and other costs are excluded. Home and Analytics share the **Last 6 Months** window; Analytics also offers 7D/30D/3M/1Y/All. Record details and receipts use the same function.
- **Fuel form.** Date **and time** chip ("Now" = stamped at save time), previous-fill odometer hint, and a "Save anyway" confirmation when the odometer is lower than the previous fill or higher than the next. Litres / ₹ per litre / Total paid with automatic third value, and a 0–8 gauge with explanation.
- Fuel history combines text search (station, address, notes, fuel type, dates), inclusive local-date and station filters, and seven sort orders, and shows date/time and address per row. A history tap opens read-only **Fuel Record Details** with an explicit Edit action; receipts can be saved as PNG/PDF or shared. Records that only stored GPS coordinates show as "Unmapped location".
- Export the filtered or all fuel records as PDF, UTF-8 CSV or XLSX through Android's share sheet. Exports contain user details and notes: review the destination before sharing.
- Fuel updates preserve unknown Firestore fields and hidden legacy after-level/mileage settings. An edit that does not touch the station keeps every stored station field exactly. The changed entry and affected mileage fields commit in one batch. Saves require a fresh server read; offline writes and cross-device serialization are not provided by this client-only change.
- The home header uses a circular app icon and centered gradient wordmark. Profile holds account identity, Profile Settings, General Settings, Security Settings (password reset link), Help, Feedback & Suggestions and confirmed Sign Out.
- Service history is complete and searchable/filterable/sortable; service entry keeps its save-time date. Native service edit/delete and native fuel deletion UI are not provided; existing repository/web operations remain available.

Release details: [`apk_release/README.md`](apk_release/README.md). Verification and limitations: [`mobile_android_app/TEST_REPORT_1.5.0.md`](mobile_android_app/TEST_REPORT_1.5.0.md). Earlier release evidence remains in [`TEST_REPORT_1.4.0.md`](mobile_android_app/TEST_REPORT_1.4.0.md), [`TEST_REPORT_1.3.0.md`](mobile_android_app/TEST_REPORT_1.3.0.md) and [`TEST_REPORT_1.2.0.md`](mobile_android_app/TEST_REPORT_1.2.0.md).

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

The native app uses Kotlin, Jetpack Compose, Navigation Compose, Hilt, Kotlin coroutines, Firebase Auth/Firestore, and DataStore. `FuelLogEngine.kt` owns pricing synchronization and saved mileage recalculation. `FuelAnalytics.kt` owns fuel-only distance, estimated consumption and cost/km; `MobileInsights.kt` centralizes period filtering. `FuelRecordPresentation.kt` supplies shared receipt/detail rows and sanitized station addresses. `StationPlace.kt` formats station addresses; `data/places/` holds the station providers (OpenStreetMap/Photon and Google Places); `navigation/NearbyStations.kt` takes the GPS fix and `navigation/StationPicker.kt` is the map picker. Shared UI components live in `core/designsystem/component/`. No cached aggregate collection is required.

## Data model and persistence

Firestore collections currently used by the application:

- `users`
- `fuel_logs`
- `service_logs`
- `other_charges`

Fuel records written by Android 1.4.0+ also carry optional structured station fields: `station_address`, `station_street` (1.5.0+), `station_area`, `station_city`, `station_state`, `station_pincode`, `station_lat`, `station_lon`, `location_accuracy_m` and `station_osm_id` (a provider-prefixed place ID: `node/123` for OpenStreetMap, `google:ChIJ…` for Google). They are additive. Older records and web entries without them still work: `location` keeps the composite "Name, Area, City, State – PIN" text, and the web app clears the structured fields when it changes the station text.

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
