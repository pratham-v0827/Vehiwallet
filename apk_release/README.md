# Vehiwallet APK Releases

This folder is the local release workspace for versioned Vehiwallet APKs.

## Current release

- Version: `1.6.0`, version code `10600`. Download it from [GitHub Releases](https://github.com/pratham-v0827/Vehiwallet/releases/tag/v1.6.0).
- File: `vehiwallet_apk_1.6.0.apk`, 20,092,032 bytes, SHA-256 `a43e67e7c3f69041aed28844aa7a263fb7672e467a8010714a8b22c8dbeaabed` (also in the release's `SHA256SUMS.txt`).
- Built and signed by CI (`release-android.yml`) from tag `v1.6.0`, with a GitHub build provenance attestation (`gh attestation verify vehiwallet_apk_1.6.0.apk --repo pratham-v0827/Vehiwallet`).
- Variant: native release build (not debuggable), without `MAPS_API_KEY` (OpenStreetMap). Package `com.pratha.vehiwallet`; minimum API 24, target API 36.
- Signing: release key `CN=Vehiwallet` (certificate SHA-256 `91fc80f9…1b5d`) with a rotation lineage from the Android Debug key used for 1.0.0–1.5.0. Android 9+ verify the release key; Android 7–8 verify the original signer.
- Checks: 109 JVM tests in CI. On an API 36.1 emulator, the released 1.5.0 was installed and then upgraded in place to the published 1.6.0 APK; the app launched with 0 crashes.

From 1.6.0 on, APKs are no longer copied into this folder: GitHub Releases is the distribution channel (see [`RELEASING.md`](../RELEASING.md)).
APK binaries in this folder are ignored by Git so the repository does not grow with generated build artifacts. This README remains tracked so the release convention and current version are visible to every contributor.

## Versioning rules

1. Start at `1.0.0`.
2. Use semantic versions: increment the patch number for fixes, the minor number for backward-compatible features, and the major number for breaking product changes.
3. Use the exact version in the APK filename: `vehiwallet_apk_<version>.apk`.
4. Increment Android `versionCode` for every finalized release artifact. Local verification builds may reuse the candidate version; never overwrite a finalized versioned APK.
5. Update this file and the root `update_log.md` before committing and pushing.
6. Record the build variant, APK size, tests, and any device/emulator verification honestly.

## Release checklist

From 1.6.0 on, follow [`RELEASING.md`](../RELEASING.md): the version comes from the `vX.Y.Z` tag, and CI builds, signs, verifies and publishes the APK. Afterwards:

- [ ] Download the release APK and check it against `SHA256SUMS.txt`, `apksigner verify --print-certs` and `gh attestation verify`.
- [ ] Install it over the previous release on an emulator or device, and check that the app launches.
- [ ] Add the release to "Release history" below and to the root `update_log.md`, with the size, checksum and the checks actually run.

Up to 1.5.0, releases were built locally and copied into this folder by hand.

## Release history

### 1.6.0 — 2026-12-06

Backward-compatible release, version code `10600`. The first open-source release, and the first one built and signed by CI.

- Android is now the native app only: the Capacitor wrapper was removed. The release APK is about 20 MB (1.5.0: about 33 MB) after dropping unused audio and switching from a debug build to a release build.
- Firebase settings are configurable for self-hosting. The Firestore rules were hardened (the preview account is read-only; users can't change their own status) and deployed on 2026-12-06.
- Signed with the new release key plus a rotation lineage, so it installs over 1.0.0–1.5.0 without uninstalling.
- Not claimed: physical-device testing, instrumented tests in CI, the Google Maps path.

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
