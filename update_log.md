# Vehiwallet Update Log

This file records committed and pushed changes. Update it before every commit or push with the date, commit scope, verification performed, and any known limitations. Entries must describe what actually happened; do not mark a check as passed unless it was run successfully.

From 1.6.0 on, APKs are built and signed by CI and published on GitHub Releases (see `RELEASING.md`); earlier APKs were kept in the ignored `apk_release/` workspace as `vehiwallet_apk_<version>.apk`. Every APK version change must be documented here and in `apk_release/README.md`.

## 2026-12-07 — CI: CodeQL Kotlin coverage guard (M4)

- **Settings (approved by the maintainer):** CodeQL **default setup was switched off**, so the advanced `codeql.yml` from #21 can upload. #21 merged as `cd8ec29`, and its first run on `main` passed for all four languages with 0 alerts.
- **`codeql.yml`:** the `java-kotlin` job now fails if the CodeQL database contains no Kotlin code. It reads the SARIF metrics `lines-of-code-kotlin` and `lines-of-code-java`, writes both to the job summary, and fails when the Kotlin count is 0. A build that compiled nothing, or a Kotlin version the extractor can't read, can no longer pass silently with 0 findings.
- **Verified:** on this PR the guard step passed: CodeQL extracted 6,502 lines of Kotlin and 1,722 lines of Java. All four CodeQL jobs passed. The failure path (0 lines of Kotlin) was not exercised.

## 2026-12-06 — CI: CodeQL advanced setup with Kotlin coverage (M4)

### Changes

- **New `codeql.yml`** (advanced setup) analyses GitHub Actions, JavaScript/TypeScript, Python and **Java/Kotlin** on pull requests to `main`, pushes to `main` and weekly.
  - Kotlin uses `build-mode: manual`: Temurin 17 and `./gradlew clean :nativeapp:assembleDebug` in `mobile_android_app/android`, traced by CodeQL. The build skips the Gradle build cache and incremental Kotlin, and compiles Kotlin in-process, so every source is compiled while CodeQL watches.
  - The other three languages use `build-mode: none`, as default setup did.
  - Actions are pinned by SHA (`github/codeql-action` v4.39.5); the job has `actions: read`, `contents: read`, `security-events: write`, a 45-minute timeout, and checkout doesn't persist credentials.
- **Needs the maintainer (not done):** CodeQL **default setup** must be switched off in the repository settings before this workflow can upload. While default setup is on, GitHub rejects analyses from an advanced workflow.

### Verification

- Pending: the first run on the pull request.

## 2026-12-06 — Web deploy; CI, release and dependency hardening (M4)

### Deploy

- **Hosting deployed** from `main` @ `b4b98fd` (PRs #17 and #18): version `0d226ab7595ddf81`, 43 files. The rollback target is the previous version `8143949f6f1b4cb8`.
  - Deployed through the Hosting REST API with the `firebase.json` headers, because the admin service account can't run `firebase deploy`.
  - `firestore.rules` was unchanged, so the rules were not redeployed.
- **Checked live:**
  - `curl -I` shows the CSP, `X-Frame-Options`, `nosniff`, `Referrer-Policy`, `Permissions-Policy` and `Cache-Control: no-cache` on pages and modules, and a one-day cache on images; `/test_reports/` returns 404.
  - Preview Mode in the browser: the dashboard shows 42.64/41.64 km/L, analytics renders 5 charts with Chart.js under SRI, and fuel history shows 20 entries, with no console errors or CSP violations.
  - The admin pages were not checked.

### Repository settings (approved by the maintainer)

- **`release` environment:** the maintainer is a required reviewer, and only `v*.*.*` tags may deploy. `release-android.yml` now runs in it (`environment: release`). The three signing secrets still have to be re-entered there by the maintainer; the repository-level copies stay until then, so releases keep working.
- **Tag rulesets:** "Release tags: only admins create" (creation, admin bypass) and "Release tags: never move or delete" (update, deletion, force push; no bypass), both on `refs/tags/v*`.
- **CodeQL default setup** is on for GitHub Actions, JavaScript and Python. The first run passed and found no alerts.
  - Kotlin is not covered. Default setup's autobuild can't find the Gradle project under `mobile_android_app/android`, so Kotlin needs an advanced-setup workflow with an explicit build.
- **Immutable releases** are on. The pinned `action-gh-release` uploads assets before it publishes, so the release workflow is compatible.
- **Not changed:** secret-scanning alert #3 stays open. The admin account can't list service-account keys (IAM returns 403), so the deletion of the leaked key couldn't be checked from here; the leaked key is not the key the admin tooling uses now.

### Changes

- **CI (`ci.yml`):**
  - `cancel-in-progress` now applies only to pull requests, so every commit on `main` gets a complete CI result (two `main` runs had been cancelled);
  - checkouts use `persist-credentials: false`;
  - the change-detection job has a 5-minute timeout;
  - path filters now cover `release-android.yml` (Android), and `.firebaserc` and `deploy-firebase.yml` (rules).
- **Dependency review:** the new `dependency-review.yml` runs `actions/dependency-review-action` v5.0.1 (pinned by SHA) on every pull request. It fails on high or critical vulnerabilities in runtime dependencies; dev-only tooling is reported but doesn't block.
- **Release workflow (`release-android.yml`):**
  - the signers are verified by **fingerprint**: exactly one signer per platform range, the release certificate `91fc…1b5d` for Android 9+ and the legacy `f6c1…4d41` for Android 7–8, plus the lineage. Before, a grep for `CN=Vehiwallet` would have accepted any key with that name;
  - the tagged commit must be on `main`;
  - the Gradle cache is disabled, so a signed build never consumes cache entries written by other runs;
  - checkout doesn't persist credentials.
- **npm (`firestore_tests`):** `overrides` pin `tar` ^8.1.3 and `@grpc/grpc-js` ^1.14.7. `npm audit` went from 20 findings (6 high) to 14 moderate (0 high). The remaining moderate ones (glob, minimatch, uuid, OpenTelemetry under firebase-tools) need breaking major upgrades; they're dev-only and run against the local emulator only.
  - The lock was regenerated with npm 11.21.3: npm 11.6.2 had dropped `picomatch` (needed by `tinyglobby`), so `npm ci` on the CI runner's newer npm failed. A clean `npm ci` and `npm test` (27/27) pass with the fixed lock.
- **`.gitignore`:** adds `*.p12`, `*.pfx`, `*.pass`, service-account JSON anywhere (`*firebase-adminsdk*.json`, `*service-account*.json`), and the local agent files `.claude/settings.local.json`, `.claude/launch.json` and `.claude/worktrees/`. No tracked file matches the new rules.
- **Docs:**
  - README: current-release pointer, "Native Android app" heading, and the web entry points now list `firebase_config.js`, `html_utils.js` and `number_utils.js`;
  - CONTRIBUTING: release notes come from pull request titles; Dependabot's real cadence;
  - `rules.test.mjs` needs Java 21;
  - `apk_release/README.md`: the manual checklist is replaced by the post-release checks;
  - `update_log.md`: corrected the history-rewrite claim (`refs/pull/1`–`10` on GitHub still serve the pre-rewrite commits) and the APK-location note.

### Verification

- **Fingerprint check:** run locally (Git Bash, build-tools 36.1.0) against the published v1.6.0 APK. Both signer ranges and the lineage pass, and swapping the expected fingerprints fails with an error, as intended.
- **`firestore_tests`:** `npm test` passes 27/27 with the overrides, and `npm ci --dry-run` is consistent with the lock.
- **Workflows:** the YAML parses. The release workflow can only run on a tag, so its new steps have not run in CI yet. They'll first run on the 1.7.0 tag.

## 2026-12-06 — Web and Android: P0 parity fixes (M4)

### Changes and root causes

- **Web: missing mileage no longer shows as 0 km/L.**
  - `Number(null)` is 0, so fill-ups without a computed mileage showed "0.00 km/L" and dragged the dashboard average down: the Preview data showed latest 0.00 and average 10.02 km/L, where it should be 42.64 and 41.64.
  - A new pure `web_app/number_utils.js` (`finiteOrNull`, `averageOf`) is used by the dashboard summary, the recent-activity rows, the monthly trend and the fuel-history mileage, odometer and volume. A missing value now shows "NA" or "—", and a real level 0 is no longer hidden.
- **Web: editing a fuel log keeps its own `mileage_method`.** An edit used to overwrite it with the current setting. That matches Android (`FuelLogFormPolicy`). New entries still take the setting.
- **Web: Preview Mode guards.**
  - Settings and profile now detect Preview by its flag **or** email, the same rule as `session_utils.isPreviewProfile` and `firestore.rules`, and refuse to save with a message. Before, the writes failed silently against the rules.
  - Fuel-log delete is also blocked in Preview.
- **Android: password reset no longer pre-checks the account.**
  - `fetchSignInMethodsForEmail` is disabled when Firebase email-enumeration protection is on, which would make every reset say "Account not found". The check and `AuthRepository.isRegisteredEmail` are removed.
  - Both clients now show the same neutral confirmation ("If an account exists for this email…"), and the web no longer reveals whether an email is registered.
- **Android: Preview detection** uses the flag **or** the preview email (`isPreviewAccount`), matching the web and the rules.
- **Android: one legacy document can't break Home any more.**
  - Service and other-charge parsing used `getDouble`/`getTimestamp`, which throw on a string amount or a text date and failed the whole load.
  - The tolerant readers from the fuel repository moved into a shared `FirestoreValues.kt` (`firestoreDouble`, `firestoreInt`, `firestoreString`, `firestoreMillis`), and expenses now use them, falling back to `createdAt` when `date` is unreadable.
- **Not in this change (needs a decision, audit §10):**
  - the gauge-level range (web 0–12, Android 0–8);
  - the canonical mileage and cost-per-km definitions (milestone M5).

### Verification

- **Web:**
  - `node --test tests/web/*.test.mjs`: 10/10 pass, including the new `number_utils` tests with audit vector G4. `node --check` passes for every module.
  - Browser (Preview Mode, local server with the Hosting headers): the dashboard shows latest 42.64 and average 41.64 km/L, and rows without mileage show "NA" (0 rows show "0.00 km/L"). Fuel delete, settings save and profile save each show the preview message, and the delete never reached the confirm dialog.
  - The web password-reset message was not exercised: it would send a real email.
- **Android:**
  - `testDebugUnitTest`: 115/115 pass (10 classes; was 109). The new `FirestoreValuesTest` covers legacy types, the `createdAt` fallback, ownerless documents and preview matching.
  - `lintDebug`: 0 errors, 36 warnings (unchanged).
  - Not done: instrumented tests, and running the reset flow on a device.

## 2026-12-06 — Web: fix stored XSS and add Hosting security headers (M4)

### Changes and root causes

- **Stored XSS fixed.** Several web pages built HTML with `innerHTML` and inserted Firestore values without escaping. Those values include station names, notes, categories, names, emails, device labels and feedback text. A user could save a value such as `<img onerror=…>` that ran in their own browser and, through the feedback and device tables, in the admin's browser.
  - A new `web_app/html_utils.js` exports `escapeHtml`. Every interpolated data value now goes through it in `service.js`, `other_charges.js`, `dashboard.js`, `analytics.js`, `fuel.js` (its local `safe()` now wraps `escapeHtml`) and the admin pages: `admin_app_analytics.js`, `admin_data.js`, `admin_server.js`, `admin_users.js` and `admin_user_analytics.js`.
  - Broken "�" placeholders in the admin tables were replaced with "—".
- **Hosting security headers** in `firebase.json`:
  - a Content-Security-Policy with no inline or eval scripts, allowing only the app's own origin, gstatic (Firebase SDK), jsDelivr (Chart.js), Google Fonts, the Firebase APIs and the OpenStreetMap/Overpass lookups;
  - `frame-ancestors 'none'`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, and a `Permissions-Policy` that allows only geolocation;
  - `Cache-Control: no-cache` for pages and modules, so a deploy never mixes old and new modules (images are cached for a day).
- **Chart.js** now loads the published `dist/chart.umd.js` with an SRI `integrity` hash (sha384, checked against jsDelivr's published sha256). The previous `.min.js` URL was minified on the fly by jsDelivr, so it had no stable hash.
- **CI (web job):** runs the new `tests/web` unit tests, and fails if the CSP or core headers are missing, if `script-src` allows `unsafe-inline`/`unsafe-eval`, or if a CDN script lacks an integrity hash. The web path filter now includes `tests/web/**` and `firebase.json`. `firebase.json` also gains a Hosting emulator port (5050).
- **Android:** not affected. It renders with Compose, not HTML, so no matching change is needed there.

### Verification

- `node --test tests/web/*.test.mjs`: 6/6 pass. `node --check` passes for every `web_app/*.js`. The new CI header and SRI checks pass locally (Git Bash).
- `firestore_tests` `npm test`: 27/27 pass (`firebase.json` changed).
- Browser check against a local server that applies the `firebase.json` headers:
  - Preview Mode sign-in, the dashboard, fuel history (20 entries, 7 station options), service, other charges, settings, profile and analytics (5 charts, `Chart` loaded under SRI) all render with **no CSP violations**;
  - injecting an inline `<script>` and an `onerror` handler was blocked by the CSP.
- Not verified:
  - **Hosting emulator:** on Windows, the firebase-tools 15.38.1 emulator does not apply custom headers, because `glob-slasher` turns `/` into `\` before matching. The headers were therefore exercised with the local stand-in server, and should be checked with `curl -I` after the next deploy.
  - **Admin pages:** these need the admin account, which wasn't used.
  - **Station lookup:** needs browser geolocation, so it was not exercised.

## 2026-12-06 — Firebase BoM 35, Play services location 21.4, maps-compose 8.2

### Changes and root causes

- **Replaces Dependabot PR #15**, which failed CI for two reasons:
  - Firebase BoM 34+ no longer publishes `firebase-auth-ktx` and `firebase-firestore-ktx`. The app now uses `firebase-auth` and `firebase-firestore`, which include the Kotlin extensions. No code imported the `ktx` packages, so no source changes were needed.
  - maps-compose 8.3+ (and 9.x) requires compileSdk 37 / AGP 9. The project uses 8.2.2, the newest compatible release, and Dependabot now holds maps-compose ≥ 8.3.
- play-services-location 21.3.0 → 21.4.0.
- The release APK grows from 20.1 MB to 22.4 MB with the newer Firebase and Maps libraries.

### Verification

- Clean build: 109 JVM tests pass; `lintDebug` 0 errors, 36 warnings (was 38); `assembleDebug` and `assembleRelease` succeed.
- Instrumented tests (API 36.1, GPS set): this branch and `main` both passed 13/16 in the same emulator session, with the same three timing/focus failures. The emulator was in a slow state (33 s boot versus 18 s earlier, when `main` passed 16/16), so the update shows no regression against `main`. A full 16/16 run on a freshly cold-booted emulator was not done.
- Not verified: physical devices; the Google Maps path (no API key; the default is OpenStreetMap).
- Dependabot PR #14 (androidx group) is not included: Compose BOM 2026.12, navigation 2.10 and hilt-navigation-compose 1.4 require compileSdk 37 and AGP 9.1. That needs the AGP 9 migration first.

## 2026-12-06 — Kotlin 2.3 toolchain, coroutines 1.11, Hilt 2.58

### Changes and root causes

- **One combined upgrade replaces Dependabot PRs #7–#10**, which could not work on their own:
  - coroutines 1.11 is compiled for Kotlin 2.2+; on Kotlin 1.9.24 the build fails with "metadata is 2.2.0, expected 1.9.0";
  - Hilt 2.59+ requires Android Gradle Plugin 9;
  - Kotlin 2.5 metadata can't be read by the current kapt processors ("maximum supported version is 2.3.0").
- **New toolchain:** Kotlin 2.3.21 with the Compose compiler Gradle plugin (replacing `composeOptions`), `compilerOptions.jvmTarget` (replacing `kotlinOptions`), coroutines 1.11.0 (android and test), and Hilt 2.58 for runtime, compiler and Gradle plugin.
- **Dependabot** groups Kotlin and Hilt updates and ignores Hilt ≥ 2.59 and Kotlin ≥ 2.4 until the project moves to AGP 9.
- **Local builds** now default to the latest release (1.6.0 / 10600) instead of 1.5.0 / 150, so a debug build can be installed over a released APK.
- **Test fix:** `receiptDownloadUsesAndroidDocumentPicker` polled for the "Image downloaded." message while the system picker was closing. At that moment there is no Compose hierarchy, `fetchSemanticsNodes()` throws, and the test aborted intermittently. It now treats that as "not yet".

### Verification

- 109 JVM tests pass. `lintDebug`: 0 errors, 38 warnings (was 40). `assembleDebug` and `assembleRelease` succeed.
- Emulator (API 36.1, GPS fixed at the test pump): 16/16 instrumented tests pass.
- The receipt test without the fix: main 3/3 passes, the upgraded build 3/5. With the fix on the upgraded build: 5/5.
- Not verified: physical devices.

## 2026-12-06 — Public repository, history clean-up, live deploy and APK 1.6.0

### Changes

- **History rewritten** with git-filter-repo to remove the deleted admin key file, the five `v0.0.x` APKs and the two unused audio files from every commit of the rewritten branches and tags. (Correction, 2026-12-06 audit: GitHub still serves the pre-rewrite commits through the read-only pull request refs `refs/pull/1`–`10`. The key in them was already deleted in Google Cloud.) The current files are unchanged. Repository pack size went from 11.3 MB to 1.9 MB. `main` and the tags `v1.0.0`–`v1.5.0` were force-pushed (each tag checked to still mark its version), and `chore/repo-cleanup` was deleted. Old clones must re-clone or reset. Commits referenced by the closed PR #1 can still be fetched from GitHub; they contain only the dead key.
- **Repository is public** under MIT. Private vulnerability reporting, Dependabot alerts and security updates, secret scanning and push protection are on. `main` is protected: pull request required, the four CI checks required, no force-push or deletion; admins can bypass.
- **Signing secrets** `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD` and `ROTATION_OLD_KEYSTORE_BASE64` were added to GitHub Actions.
- **Firestore rules deployed:** ruleset `c91f0748-f3f5-4c55-ba5b-08eb1d472b9d` replaced `67c9bc85-b25b-497e-bfa3-577499fc72ba`, which is kept for rollback.
- **Web app deployed** to https://fueltrackerapp-39888.web.app for the first time: Hosting version `8143949f6f1b4cb8`, 41 files, `test_reports/` excluded. The admin key lacks `firebase.projects.get`, so the Firebase CLI could not run; both deploys used the Rules and Hosting REST APIs. The CI deploy workflow stays inactive until a `FIREBASE_DEPLOY_SERVICE_ACCOUNT` secret is added.
- **QA tester accounts made private.** The 16 QA accounts were briefly disabled, then re-enabled on request. They had shared the public Preview Mode password (or a variant), so they were given a new random private password; their data is unchanged. The password lives only in the git-ignored `qa_tools/credentials_local/qa_password.txt`. The QA scripts read it from there, and the local registries were updated. The Preview account keeps its public password.
- **Agent guidelines:** `AGENTS.md` sets the security, approval, testing and audit rules for AI agents and automated testers; `CLAUDE.md` loads it for Claude Code.
- **APK 1.6.0 released** from tag `v1.6.0` by `release-android.yml` (see `apk_release/README.md`).

### Verification and delivery

- CI on PR #1 and on the rewritten `main` (`209987f`): all four checks passed. A scan of all 54 commits reachable from `main` and the tags found no private keys, service-account JSON, tokens or APK/keystore files.
- Live rules: the deployed ruleset source equals `firestore.rules` byte for byte; the emulator suite passed 27/27 before deploying.
- Live site: the sign-in page loads with no console errors; Preview Mode signs in and the dashboard loads its data under the new rules; `/test_reports/…` returns 404.
- Release: the checksum matches `SHA256SUMS.txt`; `gh attestation verify` confirms the APK was built by `release-android.yml` at `v1.6.0` (`209987f`); signers are the Android Debug key for API 24–27 and `CN=Vehiwallet` for API 28+; not debuggable; 1.6.0 / 10600. On an API 36.1 emulator, the released 1.5.0 upgraded in place to the published APK and launched with 0 crashes.
- QA password change: Firebase Auth recorded a password change (session reset) for all 16 QA accounts, and all are enabled. The 4 updated QA scripts parse or compile, no file in `qa_tools/` keeps the old value except the Preview account's entries, and `qa_password.txt` is git-ignored.
- Not verified: a QA-account sign-in with the new password on the live backend (an agent may not read that password; the maintainer checks it), physical devices, and the CI deploy workflow.

## 2026-12-06 — Open-source readiness: native-only Android, CI, release signing

### Changes and root causes

- **Capacitor wrapper removed.** The Android project is now the native Compose app only (`:nativeapp`). The wrapper module (`:app`, `com.pratha.fueltracker`, last shipped as v0.7.1) and its Node.js files are gone. Its git-ignored generated modules had meant a fresh clone could not configure the Gradle build. `web_app/` is unchanged and stays a separate client.
- **Bring-your-own Firebase.** The web app reads Firebase settings, the admin UID and the preview account from `web_app/firebase_config.js` (previously copied into five modules). Android reads them from `local.properties` or environment variables, defaulting to the Vehiwallet project.
- **Release builds.** `vehiwallet_logo.png` was a JPEG, which broke release builds; it is now `.jpg`. Two unused audio files (about 6 MB) were removed. `-PversionName=X.Y.Z` sets `versionCode = X*10000 + Y*100 + Z`.
- **Release signing with key rotation.** There is a new release key (kept outside the repo) and a committed lineage from the old debug key. CI signs releases with both, so Android 9+ trusts the new key and Android 7–8 keep verifying the old one.
- **CI and docs.** `ci.yml` runs path-filtered Android, web and rules checks. `release-android.yml` builds and publishes signed APKs from tags. `deploy-firebase.yml` deploys rules and Hosting from `main`. Also added Dependabot, an MIT `LICENSE`, CONTRIBUTING, SECURITY, RELEASING, and README sections on self-hosting and quick start.

### Verification and delivery

- Fresh clone with no `node_modules`: `:nativeapp:assembleRelease` succeeds. Working tree: 109 JVM tests pass, `lintDebug` 0 errors (40 warnings), debug APK 27,158,123 bytes, release APK 19,989,369 bytes (not debuggable, 1.6.0 / 10600).
- Emulator (API 36.1): the released 1.5.0 APK installed, then a 1.6.0 APK signed with the new key and lineage installed over it ("Success"). The package lists the release key with the debug key as a past signature; the app launched with no crashes.
- Web (served from localhost): sign-in, Preview Mode sign-in, dashboard, settings and profile load with no console errors after the config refactor.
- Not verified here: the release and deploy workflows (they need the signing secrets and a public repo or a deploy key), instrumented tests in CI, and physical devices.

## 2026-12-06 — Security cleanup: admin key rotation, Firestore rules, release tags

### Changes and root causes

- **Leaked admin key replaced.** The Firebase Admin service-account key had been committed in the first commits (2026-02-09/10, still in history). A new key was created and stored outside the repo; the old key was disabled, then deleted in Google Cloud, so the copy in history no longer works. `system_app/*.py` and the local `qa_tools/` scripts now read the key path from `GOOGLE_APPLICATION_CREDENTIALS`.
- **Firestore rules are now in git** (`firestore.rules`, `firebase.json`, `.firebaserc`): first the deployed ruleset as released on 2026-02-15, then a hardened version. The shared preview account (its password ships in both apps by design) becomes read-only apart from login-activity fields. Users can no longer change their own `status` or `preview_mode`, and updates must keep the record's `uid`.
- **Test-account passwords redacted** from the committed QA registries and result files. Originals are kept in the ignored `qa_tools/credentials_local/`. Earlier commits still contain them.
- **Repository hygiene:** the five `v0.0.x` APKs are no longer tracked (moved to the ignored `apk_release/archive_legacy/`). `.gitignore` now covers keystores, `keystore.properties`, `google-services.json`, `.env.*`, `*.aab`, Android build output and emulator logs.
- **Release tags** `v1.0.0`–`v1.5.0` were pushed, each on the commit that set that version.

### Verification and delivery

- `firestore_tests/` (`npm test`, local emulator): the hardened rules pass 27/27 access scenarios. The deployed rules pass 17/27; the 10 failures are the holes listed above.
- The new key was accepted by Google's token endpoint. After disabling, the old key was refused ("Invalid JWT Signature"), and it was then deleted. The Keys page lists only the new key.
- All 7 updated Python scripts compile (`py_compile`).
- Not done: **the hardened rules are not deployed** (`firebase deploy --only firestore:rules`), and git history has not been rewritten. No Android or web app code changed in this entry.

## 2026-10-26 — Working station search, map picker, app-wide redesign and APK 1.5.0

### Changes and root causes

- **Station search failed on devices.** 1.4.0 relied only on the public Overpass API, whose servers timed out or failed TLS from both the test host and the emulator. Stations now come from a `StationDirectory`: OpenStreetMap via Photon (nearby and type-ahead) with a Nominatim fallback, or Google Places (New) automatically when `MAPS_API_KEY` is set in `local.properties` (never committed). Overpass was removed.
- **Type-ahead, nearby chips and a map picker** (osmdroid without a key, Google Maps with one): tappable pins, a nearest-first list, "Search this area", search by name, and dark tiles in dark mode.
- **Address auto-fill as separate Area / City / PIN code / State fields.** The device geocoder's PIN is preferred over map data's city-wide PIN. PIN codes are validated. Firestore gains one additive field, `station_street`; the web clears it on station edits.
- **App-wide redesign on a new design system** (colour roles for both themes, type scale with tabular figures, spacing scale, shared components, snackbars). Five tabs: Home, Fuel, Expenses (Service + Other), Insights, Profile. Every screen was rebuilt, including sign-in, settings, help, feedback and admin.
- **Fixes found while verifying:** suggestions hidden by the keyboard (the footer now rides above the keyboard and the nav bar hides); lookup state that would have reset on tab switches (hoisted to a screen-level controller); street not saved on new entries; "HP" tidied to "Hp"; hyphenated cities split; Other charges double save and non-positive amounts; duplicate chart value; map overlap and inset; dark-tile hues; truncated receipt labels; admin delete without confirmation; Help showing version 0.8.3.

### Verification and delivery

- JVM: 109 passed (+8 parser tests, +3 form tests). Lint: 0 errors, 42 warnings (2 new: "newer version" notes for deliberately pinned map libraries), 1 hint. `node --check web_app/fuel.js` passed.
- Emulator (API 36.1): 16/16 instrumented tests passed in 126.4 s, including the new `ScreenTourTest`, which drives real emulator GPS at a Pune pump against local station fixtures and checks auto-fill, type-ahead and map selection. Screenshots were reviewed in light/1.0× and dark/1.3× text.
- A temporary real-provider probe (not committed) at the same emulator position returned 8 real pumps within 1.1 km, auto-selected Bharat Petroleum, refined the PIN from 411001 to 411005 via the geocoder, and answered type-ahead in 182 ms.
- APK: `apk_release/vehiwallet_apk_1.5.0.apk` and `G:\VehiWallet-Releases\1.5.0\` (with release notes and `SHA256SUMS.txt`): 33,052,584 bytes, SHA-256 `fbc014bb10192eb3e103f4717e52ad2a8b9df22550a793317919ef008fe54330`. `aapt` confirms 150 / 1.5.0; `apksigner` verifies the Android Debug v2 signature. 1.4.0 is unchanged.
- Not verified: the Google Maps/Places path (no API key available; compiled only), physical-device GPS, live Firebase writes, production signing. Details: `mobile_android_app/TEST_REPORT_1.5.0.md`.

## 2026-10-25 — Location accuracy, full station address, fill-to-fill stats and APK 1.4.0

### Changes and root causes

- **High-accuracy location.** 1.3.0 took one balanced-power fix and searched 10 km. `preciseFix()` now waits up to 12 s for `PRIORITY_HIGH_ACCURACY` updates and keeps the best reading (stopping at ≤25 m). Overpass search uses 3 km and 3 fallback endpoints. A station is auto-selected only at ≤50 m accuracy, ≤150 m distance and a ≥40 m gap to the next pump; otherwise the user picks from a nearby list with distances.
- **Full station address.** Only the pump name was stored. New entries also save `station_address`, `station_area`, `station_city`, `station_state`, `station_pincode`, `station_lat`, `station_lon`, `location_accuracy_m` and `station_osm_id`. Missing parts come from OSM tags, Android `Geocoder`, then Nominatim, and stay blank if no provider returns them. These Firestore fields are additive; `location` is still written as the composite string for the web app. Reads are type-tolerant, so one malformed legacy document no longer breaks the history load.
- **Distance, consumed fuel and cost/km.** 1.3.0 measured only between readings inside the period and failed completely on any single decreasing or zero odometer, so consumed fuel and cost/km were usually empty. `FuelAnalytics.forWindow` now measures fill to fill: a period's intervals are those that end in it, anchored on the last fill before it. Out-of-sequence or missing readings are skipped using the longest non-decreasing sequence, their purchases still count, and Home/Analytics flag skipped fills in red.
- **Fuel form UX.** Station name with find-nearby button; editable "Area, city, pincode" with GPS accuracy; status line for no fix, coarse location, permission off (Settings shortcut) and network failure; a date **and time** chip ("Now" stamps at save time); a previous-fill odometer hint and a "Save anyway" confirmation for out-of-sequence odometers; clearer labels. History shows time and address, and search matches address and fuel type.
- **Privacy.** The launch-time location prompt was removed (now asked from the fuel form). The silent upload of the device location to `users/{uid}.app_last_location_label` was removed.
- **Web.** Number inputs use `step="any"`, so prices like ₹94.72 save. The after-level is optional, and editing keeps the stored level. Station edits write `station_name` and clear the structured station fields so Android shows them. A stray history-filter check that blocked saving was removed.
- **Defects found and fixed while verifying the drafted changes:** the auto-lookup re-opened the system permission dialog after every save/tab switch; History opened scrolled past its header after an edit; an Overpass outage was shown as "no stations within 3 km"; a revoked permission was reported as a network error; an in-flight GPS result could overwrite a typed address; "Unmapped location" could be saved as a station name; a split payment was flagged as a skipped reading; the service station filter no longer matched trimmed names; and the web edit form turned a missing gauge level into 0. Details are in `mobile_android_app/TEST_REPORT_1.4.0.md`.
- Version `1.4.0` / `140`. Updated README, release README and the new test report.

### Verification and delivery

- JVM: 98 passed, 0 failures/errors/skips (95 from the drafted changes and 3 added for the fixes above). Old-semantics expectations in `MobileInsightsTest`/`FuelAnalyticsTest` were updated to the documented fill-to-fill behaviour; none were deleted. `:nativeapp:assembleDebug` passed. Lint: 0 errors, 40 warnings, 2 hints (unchanged from 1.3.0; none in 1.4.0 code). `node --check web_app/fuel.js` passed.
- Emulator (`Medium_Phone_API_36.1`, Android 16): all 15 connected tests passed in 77.4 s (light theme, default text). Dark/1.3× text was not rerun.
- On the emulator, the versioned APK installed fresh and cold-launched to Login without a location prompt. A temporary, uncommitted probe confirmed a ±5 m high-accuracy fix and reverse geocoding to "Kasba Peth, Pune, Maharashtra – 411011". All three Overpass endpoints timed out from both the emulator and the host, so the **nearby-station list and auto-selection were not observed**; the form showed the new "couldn't reach the station map service" message.
- No CSV export was available, so the stats were not checked against real user data.
- APK: `apk_release/vehiwallet_apk_1.4.0.apk` and `G:\VehiWallet-Releases\1.4.0\` (with release notes and `SHA256SUMS.txt`): 32,397,228 bytes, SHA-256 `c6deff7f68182b2ca0e7d868f28da89ddaaebece78781355b3e65a6821e1a026`. `aapt` confirms `com.pratha.vehiwallet`, 140, 1.4.0. `apksigner` verifies the Android Debug v2 signature. Older APKs were not overwritten; the 1.3.0 checksum is unchanged. `G:\VehiWallet-Releases` also holds older `v0.6.0`–`v0.9.0` folders in a different layout; they were left untouched.
- Not verified: physical-device GPS accuracy, Overpass station lookup on a device, live Firebase writes of the new fields and security rules, browser testing of the web changes, production signing.
- Delivered as five staged commits (analytics, location, fuel-form UX, web, release) ending with `release: version 1.4.0`. Push success is verified against `origin/main` after publication.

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
