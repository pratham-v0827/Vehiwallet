# VehiWallet 1.5.0 — Station search, map picker and app-wide redesign

Date: 2026-10-26. Scope: native Android `:nativeapp` (version name `1.5.0`, code `150`) plus a one-field change in `web_app/fuel.js`. Firestore changes are additive only (`station_street`). No production records or finalized older APKs were changed.

## Problems reported and root causes

| Report | Root cause | Change |
|---|---|---|
| "Couldn't reach the station map service" on the phone | Station search used only the public Overpass API. On 2026-10-25/26 `overpass-api.de` and `overpass.kumi.systems` timed out from both the test host and the emulator; the other mirrors failed TLS validation. Photon and Nominatim (OpenStreetMap) answered in about 0.6 s. | A `StationDirectory` interface. `OsmStationDirectory` uses Photon `/reverse` (nearby, filtered to `amenity=fuel`) and `/api` (type-ahead), with a bounded Nominatim search as the nearby fallback. Overpass was removed. |
| Wants Google Maps integration, type-ahead with nearest stations, and a map to tap stations | No type-ahead and no map. | Type-ahead (nearby matches, provider search and past stations), nearby chips, and `StationPickerDialog` with tappable pins, a nearest-first list, "Search this area" and search by name. `GooglePlacesDirectory` (Places API (New): searchNearby, autocomplete with session tokens, place details) and a Google map are selected automatically when `MAPS_API_KEY` is configured. |
| Area, city and PIN should fill automatically | One free-text address field; map data often carries a city-wide PIN. | Separate Area / City / PIN code / State fields filled from the chosen station. `AddressLookup` prefers the device geocoder's PIN code and fills only blank parts from Nominatim. PIN codes are validated (6 digits, first digit 1–9). |
| App "looks vibe coded" | Six bottom tabs, back arrows on top-level tabs, every field the same outlined box, captions under everything, per-screen styling, toasts. | Design system (`core/designsystem`): colour roles for light and dark plus status colours, a type scale with tabular figures, a spacing scale, and components (`AppCard`, `StatTile`, `ListRow`, `GroupedList`, `Banner`, `EmptyState`, `AppTextField` with prefix/suffix, `ChoiceChips`, `FuelGaugeSelector`, `PrimaryButton`, `AppScaffold` with snackbar host). Every screen was rebuilt on it; see "UI" below. |

## Defects found during this work and fixed

- Station suggestions were hidden behind the keyboard: the footer, bottom bar and list each reserved space. Now the navigation bar hides while typing, the Save footer rides above the keyboard, and window insets are consumed once. Found from dark/1.3× screenshots.
- The location lookup state lived in a lazy-list item, so switching tabs would have dropped nearby results and re-armed the permission prompt (the 1.4.0 bug again). It was hoisted into a screen-level `StationController`, and automatic lookups run only on the Add tab.
- `stationStreet` was not copied into the save input for new entries (caught by `gpsPlaceFillsNameAndFullAddressAndIsSavedStructured`).
- Case tidying turned brand acronyms into "Hp" (caught by `nominatimSearchAndAddressMapping`). Names are now fixed only when all-lowercase; place names are fixed for all-lowercase or all-uppercase text.
- The legacy address split broke hyphenated cities ("Pimpri-Chinchwad"); it now splits only on commas and the PIN en dash.
- Other charges: no double-tap guard, and zero or negative amounts were accepted. Added `isSavingOther` and a positive-amount check.
- The chart showed the selected value twice; the map overlapped its list header (now clipped); the dialog attribution sat under the gesture bar (edge-to-edge inset); inverted dark tiles had wrong hues (now inverted with a 180° hue rotation); "Download Image" truncated at 1.3× text (now "Download", with content description "Download receipt image").
- Admin profile deletion now requires confirmation. Help showed a hard-coded "Vehiwallet 0.8.3"; it now uses `BuildConfig.VERSION_NAME`.
- Web: station edits also clear `station_street`, so Android never shows a stale street.

## UI

Five tabs: Home, Fuel, Expenses (Service | Other), Insights, Profile. Top-level screens have no back arrow; sub-pages and edit mode do. Home has a greeting, a "Spent this month" card (fuel/service/other breakdown, last month, Monthly recap), quick actions, six-month tiles, a calculation note and recent activity. Fuel has Station / Fill details / Tank cards, a date-and-time row, unit prefixes and suffixes, a "Calculated" marker, fuel-type chips, an E–F gauge, a sticky Save, and history grouped by month. Details has a receipt-style header, a key/value card, Edit as the primary action, and Share / Download / PDF. Insights has range chips, a human date range, stat tiles and redesigned charts. Profile has an identity card with initials and vehicle, grouped Account/Support lists and a separated Sign Out. Settings uses method cards with explanations and the gauge control. Sign-in has icons, a password visibility toggle, grouped registration fields and inline banners.

## Verification

### Commands (from `mobile_android_app/android`)

```powershell
.\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:assembleDebug :nativeapp:lintDebug :nativeapp:connectedDebugAndroidTest --console=plain
```

`node --check web_app/fuel.js` from the repository root.

### Results (final tree)

- JVM: **109 tests, 0 failures/errors** (9 suites). Added: `StationParsersTest` (8 tests built from real Photon, Nominatim and Places response shapes; PIN rules, splitting, tidying, nearest-first sorting) and 3 `DashboardFuelFormTest` cases (invalid PIN blocks save; legacy address split into fields; structured edit keeps street and coordinates). Existing tests were updated only for the structured address API; no assertion was removed.
- Lint: **0 errors**, 42 warnings, 1 hint. The two warnings beyond 1.4.0's 40 are "newer version available" for `maps-compose` 4.4.1 and `osmdroid` 6.1.20, pinned deliberately for Kotlin 1.9.24 compatibility. All other warnings predate this work.
- Instrumented, on `Medium_Phone_API_36.1` (Android 16 emulator): **16/16 passed in 126.4 s** (light theme, default text). That is the 15 existing tests plus `ScreenTourTest`. Journey-test changes: new entry points and labels, lazy-list `performScrollToNode`, bottom-tab selection by selectable semantics (Home's card also shows "Fuel"), and receipt actions by content description.
- `ScreenTourTest` (local station fixtures, real emulator GPS at 18.5265726, 73.8508144) asserts GPS auto-fill (Bharat Petroleum / Shivajinagar / 411005), type-ahead selection (PIN 411011), and picking Shell on the map (area Mangalwar Peth). Its 12 screenshots were reviewed in light/1.0× and in dark/1.3× text; issues found are listed above.
- Real-provider probe (temporary, not committed), at the same emulator position: ±5 m fix; lookup 5.5 s; Photon returned 8 real pumps within 1.1 km, nearest first; auto-select picked Bharat Petroleum; Photon's PIN 411001 was refined by the device geocoder to **411005**; "indian oil" type-ahead returned 5 pumps by distance in 182 ms; the form filled name, street, area, city, state and PIN.
- The finalized APK installed and cold-launched to the redesigned sign-in screen (screenshot reviewed).

### Release artifact

`apk_release/vehiwallet_apk_1.5.0.apk` and `G:\VehiWallet-Releases\1.5.0\vehiwallet_apk_1.5.0.apk`: **33,052,584 bytes**, SHA-256 `fbc014bb10192eb3e103f4717e52ad2a8b9df22550a793317919ef008fe54330`. `aapt`: `com.pratha.vehiwallet`, 150, 1.5.0, min 24, target 36. `apksigner`: Android Debug certificate, v2 verified. The 1.4.0 APK checksum is unchanged.

## Limits

- **The Google path is untested.** No Maps Platform key was available, so `GooglePlacesDirectory` and the Google map were only compiled. To enable them: add `MAPS_API_KEY=...` to `mobile_android_app/android/local.properties`; enable Maps SDK for Android and Places API (New) on a billing-enabled project; restrict the key to package `com.pratha.vehiwallet` and the signing certificate SHA-1. Google bills per request beyond its free allowance.
- GPS was verified only on an emulator with simulated fixes; real-phone accuracy, indoor behaviour and coarse-only permission (waits the full 12 s) are untested.
- Photon and Nominatim are free community services with fair-use limits; the app debounces type-ahead (350 ms) and never polls. OSM station coverage and names vary by area.
- OpenStreetMap tiles in the picker come from `tile.openstreetmap.org`, which is meant for light use; a production rollout with many users should use a commercial tile provider or the Google map.
- No live Firebase writes (the new `station_street` field included); tests use local fixtures.
- Debug-signed build.
