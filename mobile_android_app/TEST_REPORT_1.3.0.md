# VehiWallet 1.3.0 — Fuel interval and account refinement

Date: 2026-09-14. Scope: native Android `:nativeapp`; version name `1.3.0`, code `130`. No web files, database schema, production records or finalized older APKs were changed.

## Investigation and root causes

The reviewed path was Firestore mapping → FuelLog / FuelLogEngine → DashboardViewModel → MobileInsights → Compose screens/navigation. Existing persistence is Firebase Auth/Firestore; state is coroutine-backed StateFlow; screens use Jetpack Compose and Navigation Compose. Existing full-tank and gauge mileage calculations and atomic fuel-save batches were retained.

- The old observed-distance calculation combined fuel and service odometers. A missing fuel odometer was also decoded as `0.0`, creating a fabricated interval endpoint. Either could distort a fueling interval. There was no odometer-sum formula in this native path. The actual account dataset behind the reported **50,685 km** was not accessed, so its precise source record is not claimed as reproduced.
- Home used month-to-date while Analytics initially used 30 days; their metric periods did not match the requested six months.
- Old cost/km divided combined vehicle spend by the mixed-record distance and charged the newest refill. It was not a fuel-only driven-interval estimate.
- History row taps called the edit initializer directly. Fuel used the outer route Back callback without retaining detail/edit context.
- Account subpages used the primary-tab pop/restore policy, which could remove Profile from their Back context. The former header duplicated account identity and exposed direct logout.

## Calculation contract

`MobileInsights` owns calendar filtering. Last 6 Months runs from local `today minus six calendar months plus one day` through today, inclusive. Home and Analytics share this utility and include date/timezone in memoization keys. Monthly story cards remain explicitly monthly; other user-selected Analytics periods remain available.

`FuelAnalytics` is the single interval implementation used for summaries, daily observations, record details and receipts:

1. Keep dated fuel records; deduplicate identical records. Conflicting values for the same record ID invalidate the interval.
2. Sort valid finite, nonnegative fuel odometers chronologically. Missing odometers are no longer decoded as zero. Service odometers are excluded.
3. Distance is the latest minus earliest valid reading. Fewer than two distinct-time valid events, a decrease anywhere in the chronology, or conflicting readings at one instant returns unavailable. Equal readings give zero distance, never a division by zero.
4. Default estimated consumed fuel sums applicable quantities except the newest fill. Missing/invalid interior interval data suppresses uncertain consumption and cost attribution.
5. If both boundaries are explicit full-tank records using the full-tank method, consumption follows existing replenishment accounting: sum fills after the opening fill through the closing refill. The closing refill replaces fuel already used; it is not an assertion that the newly purchased tank was consumed.
6. Applicable purchase cost always excludes the newest purchase, service and other charges. Cost/km is this numerator divided by positive observed distance. Missing/invalid applicable prices, litres or totals give an unavailable result. This is an estimate, not a tank-inventory cost valuation.
7. Details cover the previous valid fuel event through the selected event, preserving any incomplete records between them. They use the same rules, but intentionally a different interval from a six-month summary.

The supplied fixture produces **4,750 km**, **38 L**, **₹3,800** applicable cost and **₹0.80/km**. With explicit full-tank boundaries, that same fixture measures **42 L** replenishment instead; the method is explained in the UI. No example values are embedded in production screens.

## UI, navigation and exports

- History tap → read-only Fuel Record Details. Explicit pencil/Edit → existing form. Header Back/cancel returns to detail/history; modal close and Android Back dismiss details into History. Saving an edit restores its updated details.
- Details show timestamp, odometer, previous interval distance, litres, unit price, amount, station/address, mileage, estimated cost/km and existing notes.
- Station formatting omits placeholder strings and redundant commas. Existing location text and available provider area/city/postcode fields are reused. Missing addresses are not geocoded or invented; no payment-method field exists in this model.
- PNG and PDF receipts are purpose-built Canvas/PdfDocument layouts, not screenshots of app chrome. Download Image uses Android CreateDocument; sharing uses FileProvider content URIs and temporary read grants. No new broad storage permission is required. Oversized text/image output is rejected with an error rather than silently clipped; PDF supports pagination.
- Home branding is a small circular icon plus centered subtle gradient wordmark. Account identity lives in Profile, alongside Profile Settings, General Settings, Security Settings/password reset, Help, Feedback & Suggestions, and confirmed Sign Out.
- Settings/Help/Feedback use normal child navigation. Primary tabs retain state. Sign-out clears saved primary-route stacks before showing Auth.
- Shared formatting returns safe placeholders for missing/non-finite/negative metrics and normalizes negative zero. Pricing overflow cannot populate a calculated form field with Infinity.

## Verification

### Commands

From `mobile_android_app/android`:

```powershell
.\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:assembleDebug :nativeapp:assembleDebugAndroidTest :nativeapp:lintDebug --console=plain
adb install -r nativeapp/build/outputs/apk/debug/nativeapp-debug.apk
adb install -r nativeapp/build/outputs/apk/androidTest/debug/nativeapp-debug-androidTest.apk
adb shell am instrument -w com.pratha.vehiwallet.test/androidx.test.runner.AndroidJUnitRunner
```

Use the installed SDK's `adb`, `aapt` and `apksigner` when they are not on PATH.

### Automated coverage

- JVM cases: supplied formula; empty/single/two events; missing first/interior readings; exact and conflicting duplicates; same-day ordering; zero/decreasing odometers; missing litres/prices; latest-price exclusion; full-tank boundary accounting; six-month exclusion of old records and service odometers; edit/delete recalculation; details consistency; large finite odometers; numeric overflow and negative zero; partial/missing addresses. Existing period/DST/history/pricing/export/state tests are retained.
- Emulator cases: history search/sort/filter, service history beyond ten records, story and chart interactions, explicit details/edit Back behavior, account navigation, reset invocation, sign-out confirmation/cancel, real receipt PNG/PDF decoding, native document-picker download, and content-URI sharing.
- Connected-flow test uses actual form, DashboardViewModel, Compose screens and shared Navigation Compose policy with a local in-memory repository. It adds a fuel entry, checks identical Home/Analytics results, views/shares a receipt, edits/saves the entry, returns through History and Profile → Settings → Back, and checks the revised Home distance. Remote authentication/persistence is deliberately isolated from this test.

JVM: **87 passed, zero failures/errors**. App and instrumentation APK builds pass. Lint: **0 errors, 40 warnings, 2 hints**.

Light/default-text emulator coverage: all 15 tests passed across the suite and the final targeted connected-flow rerun (36.924 seconds). Earlier journey attempts exposed test-harness issues around retained scrolling, external share-sheet Back and keyboard focus. The final test explicitly scrolls retained views, uses Android's global Back for the system share sheet, dismisses the keyboard before saving, and uses an atomic write counter. Assertions were retained; no production example data was added to make the test pass.

Final dark/1.3×-text run: **OK (15 tests)** on Medium_Phone_API_36.1, Android 16 emulator; **106.62 seconds**. Home, record details, Profile and native share/receipt screenshots were reviewed in the ignored QA workspace. Scrolling makes the lower actions reachable with enlarged text. Font scale `1.0` and night mode `no` were restored afterward.

The finalized `apk_release/vehiwallet_apk_1.3.0.apk` is **32,320,336 bytes**, SHA-256 `68dbc77697fade804c0a5a2e1b15a9546a29aebad4956081f8b514f6d2337d84`. `aapt` confirms `com.pratha.vehiwallet`, code `130`, name `1.3.0`, minimum API `24`, target `36`. `apksigner` verifies the existing Android Debug certificate and v2 signature. Installing this exact versioned file succeeded; a cold launch reached the normal Login screen after the existing startup location request was declined. No finalized older APK was overwritten; the 1.2.0 checksum was rechecked unchanged.

## Limits and remaining release acceptance

- No live Firebase mutations, real password-reset emails or third-party share delivery were performed. Repository/security rules, concurrent cross-device writes, physical devices and real GPS/postcode accuracy require staging acceptance. Tests use explicitly local fixture accounts, never production sample data.
- Android system Back and app Back/close are tested. Predictive gesture behavior across OEM devices and process-death recovery while an external file picker is open are not certified.
- A valid finite but erroneous user-entered odometer cannot be rejected merely because it is large; no arbitrary mileage cap was introduced. Missing/invalid interval evidence produces placeholders rather than invented values.
- Existing native fuel/service deletion UI and service edit UI were not added. Domain edit/delete recomputation and pre-existing repository/web operations remain intact.
- The package is signed with the existing Android Debug key for local testing, not production/Play Store signing. Existing lint warnings are disclosed; zero errors does not mean warning-free.
