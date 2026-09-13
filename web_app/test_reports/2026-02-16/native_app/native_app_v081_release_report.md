# VehiWallet Native v0.8.1 Release Report

Date: 2026-02-16  
Scope: Kotlin native app only

## UX Upgrade Delivered

- Mobile-first persistent bottom navigation across user flows.
- Redesigned dashboard/fuel/service/other/profile/analytics surfaces with cleaner card hierarchy.
- Added lightweight in-app analytics view with trend bars and KPI snapshot.
- Added explicit guidance in app to use web for full analytics depth.

## QA Users (In-App Test Accounts)

Generated and stored in:
- `web_app/test_reports/2026-02-16/native_app/native_qa_users_round2_v081.json`

All generated users include seeded records:
- Fuel logs: 5
- Service logs: 1
- Other logs: 1

## Validation Executed

| Check | Command | Result |
|---|---|---|
| Build | `:nativeapp:assembleDebug` | PASS |
| Unit test task | `:nativeapp:testDebugUnitTest` | PASS |
| Lint | `:nativeapp:lintDebug` | PASS |
| QA seed + data consistency | `node qa_tools/native_app_qa_round1.js` | PASS |

## Artifact

- `G:\VehiWallet-Releases\v0.8.1\VehiWallet_native_v0.8.1.apk`

## Version

- `versionName`: `0.8.1`
- `versionCode`: `3`

