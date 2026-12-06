# Vehiwallet

[![CI](https://github.com/pratham-v0827/Vehiwallet/actions/workflows/ci.yml/badge.svg)](https://github.com/pratham-v0827/Vehiwallet/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Vehiwallet is an open-source vehicle expense tracker for recording fuel, service and other vehicle costs. It has two separate clients on one Firebase backend:

- **Web app** (`web_app/`): plain HTML and JavaScript modules, no build step.
- **Android app** (`mobile_android_app/android/nativeapp/`): native Kotlin + Jetpack Compose.

Both talk to Firebase Auth and Cloud Firestore directly; `firestore.rules` is what keeps each user's data private.

## Repository

- GitHub: https://github.com/pratham-v0827/Vehiwallet
- Default branch: `main` (changes land through pull requests)
- Downloads: [GitHub Releases](https://github.com/pratham-v0827/Vehiwallet/releases) (signed APKs with SHA-256 checksums)
- Change history: [`update_log.md`](update_log.md); release process: [`RELEASING.md`](RELEASING.md)
- Contributing: [`CONTRIBUTING.md`](CONTRIBUTING.md); security reports: [`SECURITY.md`](SECURITY.md)
- Current release and APK history: `apk_release/README.md` (binaries are on GitHub Releases, not in git)

## Product capabilities

### Native Android app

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
- `web_app/firebase_config.js` — Firebase project settings, admin UID and the public Preview account (the only place they live)
- `web_app/firebase_client.js` — Firebase app, Auth and Firestore instances
- `web_app/html_utils.js` — `escapeHtml` for any data placed in HTML
- `web_app/number_utils.js` — treats missing numbers as missing, not 0
- `web_app/session_utils.js` — shared session, shell, formatting, and feedback helpers
- `web_app/styles.css` — shared visual system and responsive styling

### Android

`mobile_android_app/android/` is a Gradle project with a single module, the native app (no Capacitor, WebView or Node.js).

- Native application: `mobile_android_app/android/nativeapp/`
- Build settings and Firebase configuration: `mobile_android_app/android/nativeapp/build.gradle`
- Release signing lineage (public certificates only): `mobile_android_app/android/signing/`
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

## Quick start

Requirements: Git; Python 3 or any static file server (web); JDK 17+ and the Android SDK (Android); Node.js 24 and Java 21 (only for the Firestore rules tests).

```powershell
git clone https://github.com/pratham-v0827/Vehiwallet.git
cd Vehiwallet
```

**Web app.** It is static, with no build step. Serve `web_app/` over HTTP from `localhost` (Firebase Auth only accepts sign-ins from authorized domains, and `file://` URLs don't work):

```powershell
python -m http.server 5500 --directory web_app
```

Then open http://localhost:5500/. The **Preview Mode** button signs in to a shared, read-only demo account.

**Android app.** From `mobile_android_app/android/` (see its [README](mobile_android_app/android/README.md)):

```powershell
.\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:assembleDebug
```

The debug APK is written to `mobile_android_app/android/nativeapp/build/outputs/apk/debug/nativeapp-debug.apk`.

## Self-hosting with your own Firebase project

Out of the box both apps use the Vehiwallet Firebase project. To run your own backend:

1. Create a Firebase project (the free Spark plan is enough). Enable **Authentication → Email/Password** and **Cloud Firestore**.
2. Add a **Web app** in Project settings and copy its config.
3. **Web:** put that config in [`web_app/firebase_config.js`](web_app/firebase_config.js), and set `ADMIN_UID` to the UID of the account that should see the admin pages.
4. **Android:** add the same values to `mobile_android_app/android/local.properties` (git-ignored): `FIREBASE_API_KEY`, `FIREBASE_APP_ID`, `FIREBASE_PROJECT_ID`, `FIREBASE_GCM_SENDER_ID`, `FIREBASE_STORAGE_BUCKET`, `VEHIWALLET_ADMIN_UID`. The web app ID works for Android too. The Android README lists every key.
5. **Rules:** put the admin UID and your preview account's email into [`firestore.rules`](firestore.rules), run the tests (`cd firestore_tests; npm install; npm test`), then deploy with `npx firebase-tools deploy --only firestore:rules --project <your-project-id>`.
6. **Preview Mode (optional):** create a demo account, then set `PREVIEW_EMAIL`/`PREVIEW_PASSWORD` (web) and `VEHIWALLET_PREVIEW_EMAIL`/`VEHIWALLET_PREVIEW_PASSWORD` (Android). The rules keep it read-only.
7. **Hosting (optional):** set your project ID in `.firebaserc` and run `npx firebase-tools deploy --only hosting`. `firebase.json` serves `web_app/` without the QA reports.

Firebase web config values are public identifiers, not secrets. Never commit service-account keys, keystores or `local.properties`; `.gitignore` already excludes them.

## Releases

Android releases are built, signed and published by GitHub Actions when a `vX.Y.Z` tag is pushed. The web app and the Firestore rules deploy from `main`. Both are described in [`RELEASING.md`](RELEASING.md). `versionCode` is derived from the tag (`major*10000 + minor*100 + patch`), so it always increases.

## Testing and quality checks

CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs on every pull request, only for the areas a change touches:

| Area | Checks |
|---|---|
| Android | JVM unit tests, Android Lint, debug APK |
| Web | every module parses; Firebase settings only in `firebase_config.js` |
| Firestore rules | 27 allow/deny scenarios on the local emulator (`firestore_tests/`) |

Run the same checks locally before opening a pull request:

```powershell
cd mobile_android_app/android; .\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:lintDebug :nativeapp:assembleDebug; cd ../..
Get-ChildItem web_app\*.js | ForEach-Object { node --check $_.FullName }
cd firestore_tests; npm install; npm test; cd ..
```

Instrumented UI tests (`:nativeapp:connectedDebugAndroidTest`) need an emulator and are run locally. Manual regression should cover authentication, dashboard navigation, fuel add/edit/delete, search and filters, pricing calculations, mileage recalculation, legacy records, settings, analytics, service, other charges and responsive layouts. Native release reports belong in `mobile_android_app/TEST_REPORT_<version>.md`; web QA reports belong under `web_app/test_reports/`.

## Contributing

See [`CONTRIBUTING.md`](CONTRIBUTING.md). In short: branch from `main`, keep commits small using the [Conventional Commits](https://www.conventionalcommits.org/) format, add a dated entry to [`update_log.md`](update_log.md), and open a pull request. CI must pass before merging.
## Security and data safety

- Do not commit API secrets, Firebase service-account files, keystores, passwords, or tokens.
- Preserve existing Firestore data and support nullable legacy fields.
- Keep authorization enforced by Firebase rules; client-side role checks are not a security boundary.
- Review generated APKs and build outputs before staging them.
- Report vulnerabilities privately; see [`SECURITY.md`](SECURITY.md).

## Project status

The latest completed overhaul is documented in [`update_log.md`](update_log.md). Known limitations and unverified checks must be recorded there instead of being implied as complete.

## License

[MIT](LICENSE)
