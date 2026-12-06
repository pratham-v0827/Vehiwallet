# AGENTS.md: rules for AI agents and automated testers

This file is for AI coding agents (Claude Code, Codex, Copilot and similar) and automated QA agents working in this repository. Humans should read [CONTRIBUTING.md](CONTRIBUTING.md) first; everything here applies to them too. **The repository is public: treat everything you commit, print or post as published.**

## 1. Project map

| Path | What it is |
|---|---|
| `web_app/` | Web client: plain HTML and ES modules, no build step. Firebase settings live **only** in `web_app/firebase_config.js`. |
| `mobile_android_app/android/nativeapp/` | Android client: native Kotlin + Jetpack Compose, one Gradle module. No Capacitor, WebView or Node.js. |
| `firestore.rules` | **The security boundary** for all user data. |
| `firestore_tests/` | Emulator tests for the rules (`npm test`). |
| `.github/workflows/` | CI, the tag-driven APK release, and the Firebase deploy. |
| `mobile_android_app/android/signing/` | The signing-key rotation lineage. It holds public certificates only. |
| `system_app/` | Local admin scripts. They read the admin key path from `GOOGLE_APPLICATION_CREDENTIALS`. |
| `qa_tools/` | **Git-ignored**, local only. QA scripts and private QA credentials. |
| `apk_release/`, `update_log.md` | Release history and the dated change log. |

The web app and the Android app are separate clients on one Firebase backend. Keep them separate: don't embed one in the other.

## 2. Security rules (never break these)

1. **No secrets in git, logs, PRs, issues or chat output.** Secrets include:
   - service-account JSON keys, keystores (`*.jks`, `*.keystore`) and their passwords;
   - `local.properties`, `.env*` files, tokens;
   - QA account passwords.

   Firebase **web config** values (API key, project ID) are public identifiers and may stay in `firebase_config.js` and `nativeapp/build.gradle`.
2. **Where secrets live (outside git):**
   - the release keystore and its password: the maintainer's private folder, and the GitHub Actions `release` environment secrets (`RELEASE_KEYSTORE_*`, `ROTATION_OLD_KEYSTORE_BASE64`);
   - the Firebase admin key: a path in `GOOGLE_APPLICATION_CREDENTIALS`;
   - QA credentials: `qa_tools/credentials_local/` (git-ignored).

   Never copy them into the repo, and never print their contents. If a check needs one, use it through code without echoing it.
3. **QA tester accounts are private and belong to the maintainer.**
   - Never delete, disable or edit them, and never change their passwords or data, unless the maintainer explicitly asks.
   - Their shared password is read at runtime from `qa_tools/credentials_local/qa_password.txt`. Never hard-code it in a script, and never write it into tracked files, reports or screenshots.
   - Redact passwords in any QA report under `web_app/test_reports/`.
4. **The Preview Mode account is public by design.** Its password ships in both apps. `firestore.rules` keeps it read-only apart from login-activity fields. Never use the preview password for any other account.
5. **Never weaken `firestore.rules`.**
   - Every rules change needs allow and deny scenarios in `firestore_tests/rules.test.mjs`, and `npm test` must pass.
   - Client-side checks (preview mode, admin pages, "restricted" status) are UX only, not security.
6. **If you find an exposed secret:** stop, report only its location (file and commit) to the maintainer, and don't print the value. The fix is to rotate it first, then remove it from history with the maintainer's approval.
7. **Never put unescaped data into HTML in the web app.**
   - Every Firestore, user or third-party value placed inside an `innerHTML` template must go through `escapeHtml` from `web_app/html_utils.js`. Prefer `textContent` when no markup is needed.
   - Don't add inline `<script>` blocks, inline event handlers (`onclick=…`) or `eval`: the Hosting CSP in `firebase.json` blocks them.
   - A new third-party origin must be added to the CSP. A new CDN script needs a `sha384` `integrity` hash and `crossorigin="anonymous"`.

## 3. Actions that need the maintainer's explicit approval

Ask first, and say exactly what will happen, before you:

- merge PRs, push to `main`, push or move tags, or create or edit GitHub Releases;
- rewrite git history or force-push;
- change repository settings, branch protection, Actions secrets or visibility;
- deploy Firestore rules or Hosting, or change anything in the live Firebase project (Auth users, Firestore data, IAM, keys);
- delete files outside build output, or delete any user data;
- download and run third-party tools that aren't already part of the project's tooling.

## 4. Workflow

- `main` is protected. Work on a branch (`feat/…`, `fix/…`, `docs/…`, `chore/…`) and open a pull request. The CI checks must pass.
- Make small commits with [Conventional Commits](https://www.conventionalcommits.org/) messages. Add a dated entry to `update_log.md`, and only claim checks you actually ran.
- Firestore schema changes must be additive and backward compatible. Legacy and missing fields must render safely; never fabricate data.
- A user-facing change to one client should say whether the other client needs the same change.
- Pin new GitHub Actions to a full commit SHA, and keep `permissions:` minimal.

## 5. How to test

Run the checks for every area you touched (CI runs the same ones):

```powershell
# Android (from mobile_android_app/android)
.\gradlew.bat :nativeapp:testDebugUnitTest :nativeapp:lintDebug :nativeapp:assembleDebug
# Web: every module must parse
Get-ChildItem web_app\*.js | ForEach-Object { node --check $_.FullName }
# Firestore rules (Java 21 + Node 24)
cd firestore_tests; npm install; npm test
```

**QA testing works the same way as before:** run the web app on `http://localhost:5500` (`python -m http.server 5500 --directory web_app`) and sign in with the QA accounts through the `qa_tools/` scripts. They read the password from `credentials_local/qa_password.txt`. QA accounts hit the live backend, so only create clearly labelled test data, and clean up anything you create.

Instrumented Android tests need an emulator. **Never start an emulator with `-wipe-data`** without asking.

## 6. Release and deploy (maintainer-triggered)

- Android: push a `vX.Y.Z` tag, and `release-android.yml` builds, signs, verifies, attests and publishes the APK. See [RELEASING.md](RELEASING.md). `versionCode = X*10000 + Y*100 + Z`, and a release is never re-tagged.
- Web and rules: merging to `main` triggers `deploy-firebase.yml` once a deploy key secret exists. Otherwise the maintainer deploys by hand.
- Official APKs are signed by the release certificate with SHA-256 `91:FC:80:F9:64:0E:46:1F:BB:61:6D:A7:CE:ED:A4:2F:4E:1A:B8:A8:28:F0:44:64:1C:8E:D0:01:48:B2:1B:5D`.

## 7. Clean audit checklist

Use this list for periodic security and hygiene audits. Report each item as pass or fail, with evidence (command output, file and line):

1. **Secrets:**
   - scan the working tree and full history for private keys, service-account JSON, tokens and passwords (report locations only);
   - check that `.gitignore` covers keystores, `local.properties`, `.env*`, `google-services.json` and `qa_tools/`.
2. **Rules:** `firestore_tests` passes, and the deployed ruleset matches `firestore.rules`.
3. **Accounts:** only the Preview account uses the public preview password, and QA accounts are enabled and private. (Check through the admin tooling, without printing passwords.)
4. **Dependencies:** review open Dependabot alerts and PRs; check `gradle` and `npm` versions against the latest stable releases.
5. **CI/CD:** all workflows pin actions to SHAs and use least-privilege `permissions`; recent runs are green; branch protection still requires the CI checks.
6. **Release:** the latest GitHub Release APK checks out:
   - its checksum matches `SHA256SUMS.txt`;
   - `apksigner` shows the release certificate above;
   - `gh attestation verify` passes;
   - it is not debuggable.
7. **Code quality:** Android Lint shows 0 errors, and unit tests pass. Flag new warnings.
8. **Docs:** README, RELEASING, SECURITY and this file match the code; `update_log.md` has an entry for every change.
