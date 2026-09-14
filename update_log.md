# Vehiwallet Update Log

This file records committed and pushed changes. Update it before every commit or push with the date, commit scope, verification performed, and any known limitations. Entries must describe what actually happened; do not mark a check as passed unless it was run successfully.

APK binaries are kept in the ignored `apk_release/` workspace using the versioned filename format `vehiwallet_apk_<version>.apk`. Every APK version change must be documented here and in `apk_release/README.md`.

## 2026-09-14 — Fuel interval fixes, record receipts and APK 1.3.0

### Changes and root causes

- Centralized fuel-only distance, estimated consumption and cost/km in `FuelAnalytics`; Home and Analytics use the same Last 6 Months filter. Daily summaries and selected-record intervals delegate to the same implementation.
- Removed service odometers and missing-odometer zero defaults from fuel distance. Old cost/km used total vehicle spend and included the newest refill; the replacement uses applicable prior fuel purchases only. The actual user dataset behind 50,685 km was not inspected, so the exact originating record is not asserted.
- Added newest-fill exclusion, reliable full-tank replenishment handling, identical-record deduplication, conflicting-record rejection, and safeguards for missing/invalid prices, quantities, dates, decreasing/zero distance and arithmetic overflow.
- Normal history taps now open read-only details. Pencil/Edit is explicit; cancel/header Back returns to detail/history, system Back/close returns to History, and edit save restores updated details.
- Added designed PNG/PDF fuel receipts, Android file-picker download and native image sharing. Shared formatting cleans station/location placeholders and includes existing area/city/pincode where available. Untouched legacy location text is retained when editing.
- Added circular home branding and centered gradient wordmark. Profile is the identity/account hub with Profile Settings, General Settings, Security Settings/password reset, Help, Feedback & Suggestions and confirmed Sign Out. Child settings/support routes retain Profile as their Back context; logout clears primary saved stacks.
- Updated root/release READMEs and added `mobile_android_app/TEST_REPORT_1.3.0.md`. Version is `1.3.0` / `130`; web code and finalized older APKs are unchanged.

### Verification and delivery

- JVM: 87 passed, zero failures/errors. Native debug app/test builds pass. Lint: zero errors, 40 warnings, two hints.
- Emulator: all 15 tests passed in light/default-text coverage (suite plus final targeted journey rerun); complete dark/1.3×-text suite passed all 15 in 106.62 seconds. Screenshots of Home, details, profile, receipt and native sharing were visually reviewed. Document-picker image save, read-only/edit Back, edit-save refresh, matched Home/Analytics metrics, and Profile → Settings → Back were verified with local fixtures.
- Final APK: `apk_release/vehiwallet_apk_1.3.0.apk`, version `1.3.0` / `130`, 32,320,336 bytes, SHA-256 `68dbc77697fade804c0a5a2e1b15a9546a29aebad4956081f8b514f6d2337d84`. Existing Android Debug signature verified. Installation and cold launch reached Login after location permission was declined. Older APKs were not overwritten; 1.2.0's checksum is unchanged. Emulator text/night settings were restored.
- Tests isolate remote persistence/authentication with local fixtures; no production Firebase records, actual password-reset emails or external share recipients were modified. Physical-device/GPS accuracy, staging security-rule acceptance, predictive-back OEM behavior and production signing remain unverified.
- This entry accompanies `fix(mobile): unify fuel analytics and release 1.3.0`. The containing commit identifies the source; push success is verified against the remote after publication, not assumed in advance.

## 2026-09-14 — Native mobile history, analytics and APK 1.2.0

### Changes and fixes

- Native-only screen redesign: circular insight stories, compact home metrics, fuel/service tabs, paired form fields, grouped profile/settings, and restored single-top primary navigation.
- Fuel/service search, local-calendar inclusive date and station filtering, and deterministic newest/oldest/odometer/cost/station sorting. Filter selections remain drafts until Apply.
- Filtered/all fuel PDF, CSV and XLSX export; period-based analytics and separate chart PNG sharing through scoped FileProvider URIs.
- Real observed-distance, cost/km, monthly/prior-period and daily-coverage calculations. Missing or inconsistent readings return unavailable values, not invented distances.
- Fixed the outstanding delayed-location callback race not fully covered in 1.1.0. Manual edits, mode changes and in-flight form saves invalidate old requests.
- Preserved legacy after-level/mileage settings and unknown Firestore fields. Atomic fuel batch includes the changed entry and only affected mileage patches. Duplicate fuel/service saves are guarded synchronously.
- Updated Android instrumentation dependencies for Android 16 compatibility. Added 63 JVM tests (66 total) and 10 emulator integration tests with local fixtures.
- Added `mobile_android_app/TEST_REPORT_1.2.0.md`; updated the root README and release README. Web files are unchanged.

### Verification and artifact

- JVM: 66 passed, no failures. Emulator: all 10 tests passed on API 36.1 in both final light/default-text and dark/1.3×-text runs. Final versioned APK installed successfully; cold startup reached the normal login screen after location permission was declined.
- Native debug app/test APK builds pass. Lint: zero errors, 37 warnings, two hints (including existing dependency/lint-plugin and asset issues).
- PDF rendered through Android PdfRenderer; XLSX structure, CSV contents, PNG decoding, empty reports and sharing grants checked on-device. Screenshots visually reviewed; oversized search label corrected and PDF page background made explicit.
- APK: `apk_release/vehiwallet_apk_1.2.0.apk`, version `1.2.0` / `120`, 32,238,667 bytes, SHA-256 `5619c85b6ae3ad20d7d830449e2fa2686b3a2c62838c3a6df5f5a93cfee05d11`. Existing debug signature verified. Binary remains Git-ignored; older releases were not overwritten.
- No production Firebase records were modified. Live persistence/security-rule acceptance, physical-device/GPS accuracy, cross-device serialization and production signing remain outside the verified checks.

### Git delivery

This entry accompanies `feat(mobile): deliver native history analytics and 1.2.0 APK`. The containing commit records the exact source revision; push success is verified against `origin/main` after publication rather than guessed in advance. Do not amend solely to embed this commit's own hash. Every future source change must update this log; every finalized APK also requires the release README.

## 2026-09-14 — Mobile UI/UX surgery and APK 1.1.0

### Change

- Redesigned native mobile surfaces toward a compact neutral production UI.
- Removed the oversized dashboard banner and beige/gradient page backgrounds.
- Removed Auto Locate and Pin / Search Map buttons from the active fuel form.
- Removed Fuel Level After Refuelling from the active form while retaining the legacy model field for compatibility.
- Replaced free-text fuel level input with a discrete 0–8 selector.
- Converted fuel history controls to compact Search, Filter, and Sort interactions.
- Removed the arbitrary latest-10 service history restriction.
- Fixed edit-mode station behavior so automatic location initialization only runs for new entries.
- Bumped Android version to `1.1.0` with version code `110`.

### Fixes

- Editing an old fuel entry no longer risks replacing its stored station with the current nearest station.
- Fuel-level validation now matches the supported 0–8 range.
- Legacy after-level data remains readable without requiring the field during new entry/edit flows.

### Verification

- Native fuel engine tests passed.
- Native Android debug build passed after the UI changes.
- APK filename and embedded metadata verified: package `com.pratha.vehiwallet`, version name `1.1.0`, version code `110`, size `31,873,832` bytes.
- Device/emulator launch was not performed because no emulator/device was available.

### Commit

- Commit: `7acf456` — `feat(mobile): modernize fuel and dashboard UX`
- Push status: included in `origin/main`; ancestry verified during the 1.3.0 release review.

## 2026-09-14 — APK release workspace and version 1.0.0

### Change

- Created the local `apk_release/` workspace for versioned APK artifacts.
- Added `apk_release/README.md` with semantic versioning, Android version-code, build, verification, and commit/push rules.
- Set the native Android app to version `1.0.0` with version code `100`.
- Built and stored `vehiwallet_apk_1.0.0.apk` in the ignored release workspace.

### Fixes and included product work

- Fuel history now supports search, station/date filtering, editing, deletion, and dependent mileage recalculation.
- Fuel volume, price per litre, and total cost synchronize deterministically while editing.
- Required fuel fields validate safely, including fuel levels and legacy records.
- Mobile and web screens use the shared professional visual direction from the previous overhaul.

### Verification

- Native fuel engine tests passed.
- Android debug APK build passed.
- APK file existence and non-zero size verified.
- Device/emulator launch was not performed because no emulator/device was available.

### Commit

- Commit: `2deef10` — `release: version APK workspace at 1.0.0`
- Push status: pushed to `origin/main`.

## 2026-09-14 — Documentation and repository workflow

### Change

- Replaced the short project README with a detailed guide covering product capabilities, architecture, data persistence, setup, Android builds, testing, security, and Git workflow.
- Added this update log and a repeatable requirement to update it before each commit or push.
- Documented the active GitHub repository and default branch.

### Verification

- Reviewed the current repository structure and build commands.
- Confirmed the working tree and branch status before this documentation change.

### Commit

- `7d68d15` — `docs: add project guide and update log`
- Push status: pushed to `origin/main`.

## 2026-09-13 — Fuel logs and application UI overhaul

### Change

- Added searchable, station-filterable, and date-range-filterable fuel history on Web and Mobile.
- Added fuel entry editing and deletion with dependent mileage recalculation.
- Added required-field validation, safe handling for legacy records, and real-time volume/price/total synchronization.
- Added a centralized native fuel calculation engine and unit tests.
- Applied a professional responsive design system across the web and native application surfaces.
- Added administration, analytics, navigation, diagnostics, and supporting QA artifacts already present in the working tree.

### Verification

- JavaScript syntax checks passed for the touched web modules.
- `git diff --check` passed.
- Native fuel engine tests passed: 3 tests, 0 failures.
- Android debug build passed.
- APK generated at `mobile_android_app/android/nativeapp/build/outputs/apk/debug/nativeapp-debug.apk`.
- Emulator/device launch was not performed because no emulator/device was available.

### Commit

- `e39316d` — `feat: overhaul fuel logs and modernize mobile web UI`
- Pushed to `https://github.com/pratham-v0827/Vehiwallet` on `main`.

## Entry template

Copy this template for every future change and complete it before committing:

```markdown
## YYYY-MM-DD — Short change title

### Change

- Describe the user-visible and engineering changes.

### Verification

- List commands and manual checks actually performed, with pass/fail status.

### Commit

- `<commit hash>` — `<commit message>`
- Push status: `<pushed / blocked with exact reason>`
```
