# VehiWallet Native App QA Report (UX + Minimal Analytics)

Date: 2026-02-16  
Scope: Kotlin native app only (`mobile_android_app/android/nativeapp`)  
Release target: `VehiWallet_native_v0.8.0.apk`

## 1) Test User Provisioning (In-App QA Users)

Source file: `web_app/test_reports/2026-02-16/native_app/native_qa_users_round1.json`

| User | Email | Password | Fuel logs | Service logs | Other logs | Result |
|---|---|---|---:|---:|---:|---|
| Native QA Core | vehiwallet.native.qa.core.20260216180856@example.com | <redacted> | 5 | 1 | 1 | PASS |
| Native QA Analytics | vehiwallet.native.qa.analytics.20260216180856@example.com | <redacted> | 5 | 1 | 1 | PASS |
| Native QA Crash | vehiwallet.native.qa.crash.20260216180856@example.com | <redacted> | 5 | 1 | 1 | PASS |

## 2) Functional Validation Matrix

| ID | Area | Expected | Got | Result |
|---|---|---|---|---|
| N-01 | Runtime location permission | App requests location permissions at startup / on locate action | Permission flow implemented in `MainActivity.kt` and Fuel screen request launcher | PASS |
| N-02 | Auto location for fuel | Auto-map nearest petrol pump and fill location field | Fuel screen now supports auto locate + nearest pump mapping + fallback lat/lon | PASS |
| N-03 | Maps search | User can open maps search from fuel form | `Search in Maps` opens geo query intent | PASS |
| N-04 | Crash reporting | User can report crash with auto-attached logs | Profile screen has `Report Crash`; diagnostics attached via `AppDiagnostics` | PASS |
| N-05 | Feedback reporting | User can submit feedback with logs | Profile screen has `Send Feedback`; diagnostics attached | PASS |
| N-06 | App source telemetry | Login source (`app/web`) and last active are tracked | App telemetry write on login/resume + web telemetry updates retained | PASS |
| N-07 | In-app analytics | Minimal analytics view exists in app | New analytics page with KPI cards + 6-month trend bars | PASS |
| N-08 | Web handoff for advanced analytics | App explicitly directs users to web analytics | Analytics screen includes explicit web analytics guidance | PASS |

## 3) Build and Quality Gates

| Check | Command | Result |
|---|---|---|
| Clean + Build | `:nativeapp:assembleDebug` | PASS |
| Unit test task | `:nativeapp:testDebugUnitTest` | PASS (no unit test sources present) |
| Static QA | `:nativeapp:lintDebug` | PASS |

## 4) UX Redesign Summary

- Dashboard quick actions reworked with direct analytics entry.
- New in-app Analytics screen for lightweight KPI/trend visibility.
- Fuel / Service / Other screens updated to card-based professional layout.
- Menu now includes direct Analytics entry for smoother navigation.
- Profile now includes production-style issue reporting controls.

## 5) Deliverable

- APK: `G:\VehiWallet-Releases\v0.8.0\VehiWallet_native_v0.8.0.apk`

## 6) Notes / Limits

- This QA round validates build, data wiring, and workflow logic.
- Device/emulator UI gesture validation was not executed in this runbook; install the APK on a test phone for final tactile UX sign-off.

