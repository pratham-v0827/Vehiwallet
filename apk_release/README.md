# Vehiwallet APK Releases

This folder is the local release workspace for versioned Vehiwallet APKs.

## Current release

- Version: `1.5.0`
- Version code: `150`
- File: `vehiwallet_apk_1.5.0.apk` (also published to `G:\VehiWallet-Releases\1.5.0\` with `RELEASE_NOTES_1.5.0.md` and `SHA256SUMS.txt`)
- Variant: native Android debug APK, built without `MAPS_API_KEY` (OpenStreetMap station data and map)
- Source build module: `mobile_android_app/android/nativeapp`
- Package: `com.pratha.vehiwallet`
- Build command: `:nativeapp:assembleDebug`
- Verified size: `33,052,584` bytes (built 2026-10-26)
- SHA-256: `fbc014bb10192eb3e103f4717e52ad2a8b9df22550a793317919ef008fe54330`
- Signing: existing Android Debug certificate; APK Signature Scheme v2 verified with `apksigner`. Not a production-signed Play Store package.
- Minimum Android API: `24`; target API: `36`.
- Checks: 109 JVM tests passed. 16/16 emulator tests passed (API 36.1, 126.4 s), including a screen tour with real emulator GPS. Screenshots reviewed in light and dark/1.3× text. Debug build success; lint 0 errors / 42 warnings / 1 hint. The APK installed and cold-launched to the sign-in screen. The Google Maps path is untested (no key). See the [test report](../mobile_android_app/TEST_REPORT_1.5.0.md).

APK binaries in this folder are ignored by Git so the repository does not grow with generated build artifacts. This README remains tracked so the release convention and current version are visible to every contributor.

## Versioning rules

1. Start at `1.0.0`.
2. Use semantic versions: increment the patch number for fixes, the minor number for backward-compatible features, and the major number for breaking product changes.
3. Use the exact version in the APK filename: `vehiwallet_apk_<version>.apk`.
4. Increment Android `versionCode` for every finalized release artifact. Local verification builds may reuse the candidate version; never overwrite a finalized versioned APK.
5. Update this file and the root `update_log.md` before committing and pushing.
6. Record the build variant, APK size, tests, and any device/emulator verification honestly.

## Release checklist

- [ ] Update `versionName` and `versionCode`.
- [ ] Run the applicable tests.
- [ ] From 1.6.0 on, release APKs are built and signed by CI from a `vX.Y.Z` tag; see [`RELEASING.md`](../RELEASING.md). The steps below are the manual history up to 1.5.0.
- [ ] Build `:nativeapp:assembleDebug` or the approved release variant.
- [ ] Copy the output to `apk_release/vehiwallet_apk_<version>.apk`.
- [ ] Verify the APK exists and has non-zero size.
- [ ] Update this README and root `update_log.md`.
- [ ] Review the diff and push the commit without force-pushing.

## Release history

### 1.5.0 — 2026-10-26

Backward-compatible feature release, version code `150`.

- Fixed "couldn't reach the station map service": replaced the failing Overpass API with Photon/Nominatim (OpenStreetMap), with optional Google Places when a Maps Platform key is configured.
- Added station type-ahead, nearby chips and a map picker with tappable pumps; area, city, PIN code and state are filled into separate fields. Additive Firestore field `station_street`.
- Redesigned every screen on a new design system: five-tab navigation with Expenses (Service + Other), Home summary card, sectioned fuel form with a gauge control, month-grouped history, receipt-style details, snackbars, and dark mode and large text checked.
- Fixed Other-charge double saves and non-positive amounts, and added a confirmation for admin deletes.
- Finalized artifact: `vehiwallet_apk_1.5.0.apk`, 33,052,584 bytes, SHA-256 above. Source revision is the commit containing this entry.
- Not claimed: the Google Maps/Places path (no key), physical-device GPS, live Firebase writes, production signing.

### 1.4.0 — 2026-10-25

Backward-compatible feature/fix release, version code `140`.

- High-accuracy GPS for fuel entries (best fix within 12 s, ±25 m target), 3 km OpenStreetMap search with fallback endpoints, and cautious auto-selection (≤50 m accuracy, ≤150 m, clear nearest pump). Otherwise the user picks from a nearby list with distances.
- New entries save the full station address (area, city, state, pincode), coordinates, accuracy and OSM id in additive Firestore fields; `location` keeps the composite text for the web app. No existing record is rewritten.
- Home/Analytics distance, estimated consumed fuel and cost/km are measured fill to fill, anchored on the last fill before the period. Bad odometer readings are skipped and flagged instead of blanking every figure.
- Fuel form: date/time chip stamped at save time, previous-fill hint, odometer confirmation, clearer labels; location permission is asked from the form instead of at launch, and the device location is no longer copied to the profile.
- Web: paise prices accepted, optional after-level preserved on edit, station edits keep Android fields in sync.
- Finalized artifact: `vehiwallet_apk_1.4.0.apk`, 32,397,228 bytes, SHA-256 above. Source revision is the commit containing this entry: `git log -1 --format=%H -- apk_release/README.md`.
- Not claimed: physical-device GPS accuracy, Overpass station lookup on a device, live Firebase writes of the new fields, production signing.

### 1.3.0 — 2026-09-14

Backward-compatible feature/fix release, version code `130`.

- Unified Home/Analytics under **Last 6 Months** and one fuel-only interval calculator. Distance excludes service odometers and missing-value zero defaults; estimated consumed fuel excludes the newest fill except when reliable full-tank replenishment accounting applies.
- Fixed fuel cost/km to exclude the newest purchase and non-fuel costs. Added duplicate/conflict, missing-value, zero-distance, non-finite and overflow protections.
- Added read-only Fuel Record Details, explicit edit controls and history-aware Back/cancel/save behavior.
- Added designed record PNG/PDF receipts, native image sharing and file-picker downloads. Reused available station area/city/pincode data without inventing missing fields.
- Refined circular-icon/gradient-wordmark header; moved identity to Profile and added grouped account/settings/security/support actions with confirmed Sign Out.
- Kept web code and finalized 1.0.0/1.1.0/1.2.0 APKs unchanged. Tests use local fixtures; live Firebase mutations, real email delivery, physical-device/GPS verification and production signing are not claimed.
- Source revision is the commit containing this release entry: `git log -1 --format=%H -- apk_release/README.md`.
- Finalized artifact: `vehiwallet_apk_1.3.0.apk`, 32,320,336 bytes, SHA-256 above. Binary and QA screenshots remain Git-ignored; the release notes remain tracked.

### 1.2.0 — 2026-09-14

Backward-compatible feature release, version code `120`.

- Added circular monthly insight stories, observed-distance coverage, period cost/km and monthly recap.
- Rebuilt native fuel entry/history with paired fields, reachable 0–8 controls, search, seven sort orders, draft date/station filter sheets and filtered/all exports.
- Added real paginated PDF, formula-safe CSV, typed XLSX and shareable PNG charts. Android's share sheet handles destination selection; no broad storage permission is used.
- Added complete service history browsing and grouped profile/settings surfaces; preserved service save-time dates.
- Added 7D/30D/3M/6M/1Y/All analytics, chart details and horizontal browsing.
- Fixed delayed location callbacks overwriting historical/manual stations. The 1.1.0 initializer guard alone did not cover this race; this release guards the callback using a form-generation token.
- Fixed duplicate fuel/service submissions and rejected non-finite numeric inputs. Fuel save batches now patch only the edited fields and affected mileage values, preserving unknown and hidden legacy fields.
- Preserved existing web code and finalized 1.0.0 / 1.1.0 APKs.
- Finalized artifact: `vehiwallet_apk_1.2.0.apk`, 32,238,667 bytes; SHA-256 `5619c85b6ae3ad20d7d830449e2fa2686b3a2c62838c3a6df5f5a93cfee05d11`. Source: `b30d0dd7de345a0dc0e2ecd3eec24128cd711e40`. Its original mixed-record distance/cost semantics are superseded by 1.3.0.
- Remaining acceptance: staging/live Firebase writes, real GPS station accuracy, physical-device verification, and production signing. These are not claimed as tested.

### 1.1.0

- Mobile UI/UX surgery: neutral backgrounds, compact dashboard, discrete 0–8 fuel-level selector, compact history controls, and edit-mode station preservation.
- Removed active Fuel Level After and redundant location action buttons while preserving legacy data fields.

### 1.0.0

- First versioned release in this workspace.
- Includes the fuel-history management upgrade, live fuel pricing calculations, historical mileage recalculation, required-field validation, and the professional mobile/web visual refresh.
