# VehiWallet 1.4.0 — Location accuracy, full station address and fill-to-fill stats

Date: 2026-10-25. Scope: native Android `:nativeapp` (version name `1.4.0`, code `140`) plus small `web_app/fuel.{html,js}` data-integrity fixes. Firestore changes are additive only; no existing records were rewritten, and no production records or finalized older APKs were changed.

## Background

The 1.4.0 source changes were drafted in an earlier session that could not compile or run anything. This session reviewed the full diff, fixed the defects listed below, and ran every check recorded here. Checks that were not run are listed under limitations.

## Root causes addressed

- **Station name only.** The form and repository stored a single `station_name`/`location` string. New records now also store `station_address`, `station_area`, `station_city`, `station_state`, `station_pincode`, `station_lat`, `station_lon`, `location_accuracy_m` and `station_osm_id`. `location` is still written as the composite "Name, Area, City, State – PIN" so the web app keeps working.
- **Low location accuracy.** 1.3.0 took a single `getCurrentLocation(PRIORITY_BALANCED_POWER_ACCURACY)` fix (typically block-level accuracy) and searched 10 km. `preciseFix()` now requests `PRIORITY_HIGH_ACCURACY` updates for up to 12 s and keeps the best reading, stopping at ≤25 m. Auto-selection requires accuracy ≤50 m, the nearest pump ≤150 m away, and the second pump ≥40 m farther.
- **Distance, cost/km and consumed fuel wrong or empty.** 1.3.0 measured only between readings inside the period. Any single decreasing, zero or out-of-order odometer invalidated the whole period, so consumed fuel and cost/km were usually unavailable. 1.4.0 measures fill to fill (below) and leaves bad readings out instead of failing.

## Calculation contract (`FuelAnalytics.forWindow`)

1. Dated fuel records are deduplicated. Conflicting values for the same record ID still make the result unavailable.
2. Valid readings are finite and greater than 0. Readings sharing one instant with different odometers are dropped. The longest chronological non-decreasing sequence is kept. Readings outside it are **skipped**, and their purchases still count in the interval they fall in. A second record at the same instant and odometer as an accepted one (a split payment) is not counted as a skipped reading.
3. A period's intervals are the fill-to-fill intervals that **end** inside it. The anchor is the last accepted reading before the period, so the drive into the period is included.
4. Litres used per interval: the closing refill (replenishment) when the interval lies between full-tank boundaries using the full-tank method. Otherwise, the fuel bought at the opening fill plus any skipped purchases before the closing fill.
5. Cost per interval: purchases from the opening fill up to (not including) the closing fill. Cost/km = that cost ÷ the distance of intervals with complete price data.
6. Outputs `skippedReadings`, `intervals` and `intervalsWithFuelData`. Home/Analytics show a red note when readings were skipped. `calculate()` and record details (`throughRecord`) use the same function.

Test expectations that encoded the **old** semantics were updated to the documented new behaviour, not weakened:
- `MobileInsightsTest`: a pre-period fill now anchors the first interval (100 km instead of unavailable). A mid-period decrease is skipped (600 km observed, 1 skipped) instead of `INVALID_READINGS`. Conflicting readings at one instant now give `INSUFFICIENT` (both dropped) instead of `INVALID_READINGS`. The monthly test now includes the 29 Feb → 1 Mar drive in March.
- `FuelAnalyticsTest`: missing interior odometer and out-of-sequence readings now keep the purchase and report one skipped reading.

## Defects found and fixed in this session

| Area | Defect | Fix |
|---|---|---|
| Fuel form | The auto-lookup effect was re-keyed on tab, edit and record count, so **every save or tab switch re-launched the system location-permission dialog**. Found by the connected journey test, where the dialog took the later Back/share steps. | Automatic lookups may prompt only the first time the blank form is shown. After that they run only if permission is already granted. The 📍 button can always prompt. |
| Fuel form | Add and History share one `LazyColumn`. After an edit the taller 1.4.0 form left History scrolled past its header. | `ScreenList` accepts a list state; Fuel scrolls to the top when the tab changes. |
| Station lookup | An Overpass failure (all three endpoints) was reported as "No fuel station found within 3 km". | `StationLookup.Found.searchFailed`; the UI says the map service could not be reached. |
| Station lookup | A permission revoked between the check and `requestLocationUpdates` surfaced as a network error. | `SecurityException` → "no fix"; `removeLocationUpdates` still runs in `finally`. |
| Fuel form | "Your current area was added" was shown even when the area was not applied (typed name or edit mode). | The message reflects whether `setPlaceFromDevice` accepted it. |
| ViewModel | Typing in the address field did not invalidate an in-flight GPS request, so a late result could overwrite it. | `onStationAddressChanged` calls `onManualEdit()`. |
| ViewModel | Editing a coordinate-only legacy record and touching its address saved the display label "Unmapped location" as the station name. | The stored name is kept; structured records with coordinate names also display as "Unmapped location". |
| Analytics | A split payment (same instant, same odometer) was flagged red as a skipped reading. | Not counted as skipped; both purchases still count. |
| Service history | The station filter list became trimmed/case-insensitive, but the service filter still matched exactly. | Trimmed, case-insensitive match. |
| Web | `Number(null)` is 0, so editing a record without levels showed "0" and saved 0 over `null`. This defeated "keep the original after-level when blank". | Missing levels render blank. |

New tests: `splitPaymentAtOneInstantCountsBothPurchasesWithoutFlaggingASkip`, `editingACoordinateOnlyRecordNeverSavesTheUnmappedLabelAsItsName`, `typingTheAddressDiscardsAGpsResultStillInFlight`. The permission and scroll fixes are covered by the existing connected journey test, which failed before them.

## Verification

### Commands

From `mobile_android_app/android`:

```powershell
.\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:assembleDebug :nativeapp:lintDebug --console=plain
.\gradlew.bat :nativeapp:connectedDebugAndroidTest --console=plain
```

From the repository root: `node --check web_app/fuel.js` and `git diff --check`.

### Results

- JVM: **98 tests, 0 failures, 0 errors, 0 skipped** (8 suites). That is the 87 from 1.3.0, 8 added with the drafted changes, and 3 added in this session. Before this session's fixes the drafted tree compiled and passed 95/95.
- Build: `:nativeapp:assembleDebug` succeeded.
- Lint: **0 errors, 40 warnings, 2 hints**, the same counts as 1.3.0. None of the warnings are in code changed for 1.4.0; the two `AutoboxingStateCreation` hints are the unchanged `tab` state lines.
- Instrumentation: **15/15 passed** on `Medium_Phone_API_36.1` (Android 16 emulator) in 77.4 s, light theme and default text. The first two full runs failed in `savedFuelFlowsThroughHomeAnalyticsHistoryEditAndAccountSettings` because of the permission and scroll defects above. One isolated rerun during diagnosis also timed out at the first save and passed on the next attempt; it did not recur in the final full run. Dark/1.3× text was not rerun for 1.4.0.
- Web: `node --check web_app/fuel.js` passed. The web pages were not exercised in a browser.

### Manual / device checks (emulator)

- The finalized `apk_release/vehiwallet_apk_1.4.0.apk` installed fresh. A cold launch reached Login with **no location-permission prompt**, and `ACCESS_FINE_LOCATION` remained ungranted.
- A temporary instrumented probe (not committed) granted location, set the emulator GPS to Pune (18.5204, 73.8567) and rendered the real fuel form with local fixtures:
  - The high-accuracy fix returned ±5 m (emulator-simulated).
  - Reverse geocoding filled "Kasba Peth, Pune, Maharashtra – 411011" into the address field, with "GPS ±5 m" shown.
  - **All three Overpass endpoints timed out**, from the emulator and also from the host machine (Python `urllib`, 25 s each), while Nominatim answered normally. The form correctly showed "Couldn't reach the station map service … your current area was added." The **nearby-station list, its distances and GPS auto-selection were therefore not observed** on a device.
- Home distance, consumed fuel and cost/km with fill-to-fill data are covered by JVM tests and by the connected journey test (500 km, ₹5.00/km on Home and Analytics; 550 km after the edit).

### Real-data check

No CSV export was present in the repository root or `qa_tools/`, so the stats were not checked against the user's real records.

### Release artifact

`apk_release/vehiwallet_apk_1.4.0.apk` and `G:\VehiWallet-Releases\1.4.0\vehiwallet_apk_1.4.0.apk`: **32,397,228 bytes**, SHA-256 `c6deff7f68182b2ca0e7d868f28da89ddaaebece78781355b3e65a6821e1a026`. `aapt`: `com.pratha.vehiwallet`, code `140`, name `1.4.0`, min API 24, target 36. `apksigner`: verifies with v2 and the Android Debug certificate (SHA-256 `f6c148be…cde54d41`). The 1.3.0 APK checksum was rechecked and is unchanged.

## Limits and remaining acceptance

- Nearby-station search (Overpass), GPS auto-selection and distances in the station list have not been verified on any device, because the services were unreachable from the test network.
- Real GPS accuracy on a physical phone, and indoor/coarse-only behaviour, have not been verified. With coarse-only permission the lookup waits the full 12 s.
- Live Firebase writes of the new `station_*` fields and security-rule acceptance have not been verified. Tests use local fixtures.
- Geocoding the three nearest stations runs sequentially. On slow networks the spinner can last much longer than the GPS wait.
- A finite but wrong odometer on the **latest** fill (for example a too-high typo) cannot be detected by the sequence rule until a later fill exists. The entry-time warning covers only readings below the previous fill or above the next one.
- Debug-signed build; not production signing.
