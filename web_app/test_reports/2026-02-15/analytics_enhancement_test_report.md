# Analytics Enhancement Test Report

Date (UTC): 2026-02-15
Module: `web_app/analytics.html` + `web_app/analytics.js`

## 1. Implementation Summary

### Phase 1: Real Data Wiring
- Analytics now pulls live records from:
- `fuel_logs`
- `service_logs`
- `other_charges`
- Removed static placeholder logic and switched to dynamic calculations for KPIs and trends.
- Added resilient fetch behavior so a denied/missing collection returns `[]` instead of breaking page render.

### Phase 2: Industry Analytics Features Added
- Date range filter: `From` + `To`, with quick presets: 30d / 90d / 1y / all time.
- Category filters: Fuel / Service / Other (combined or isolated).
- Core metrics:
- total expense
- fuel/service/other expense
- average monthly expense
- average mileage
- cost per km
- total distance
- fuel fill count
- service count
- Trend analysis:
- monthly expense trend
- yearly expense trend
- mileage trend
- cost per km trend
- category comparison chart
- Comparative insights:
- this month vs last month
- this year vs last year
- fuel vs service ratio
- high-spend alerts
- CSV export from analytics UI.

## 2. Dedicated Analytics Test User
- Email: `vehiwallet.qa.analytics.20260215105007@example.com`
- Password: `Dummy@12345`
- UID: `kf5641tWUCQDdlwaGpqJYCuFDan1`

Stored in registry:
- `web_app/test_reports/test_users_registry.json`

## 3. Data Generation Summary (3 Years)
- Total records: `340`
- Fuel logs: `250`
- Service logs: `35`
- Other charges: `55`
- Time span: `2023-02-23` to `2026-02-12`
- Pattern realism included:
- weekly/biweekly fuel rhythm
- service every 3-6 months + extra maintenance
- occasional other expenses
- seasonal fuel price variation
- strict increasing odometer
- fluctuating mileage within realistic range

Artifacts:
- Raw validation JSON: `web_app/test_reports/2026-02-15/analytics_validation_result.json`
- Sample export CSV (generated for validation): `web_app/test_reports/2026-02-15/analytics_validation_export_sample.csv`

## 4. Validation Results

### Core numeric checks
- Full-range totals:
- Fuel: `533,944.94`
- Service: `125,570.33`
- Other: `92,945.66`
- Total: `752,460.93`
- Sample range (last 180 days) total: `135,169.42`
- Odometer strictly increasing: `PASS`
- Mileage valid range check: `PASS`

### Filter and math checks
- Category isolation/combined mode tested through analytics engine with generated dataset.
- Date range stress tested with full range + bounded sample ranges.
- Cost-per-km and distance computed from filtered fuel odometer sequence.
- Monthly/yearly trend bucketing validated for mixed-category records.

### Existing test users reuse check
Smoke check on earlier QA users from registry:
- `uiux_settings_user`: `WARN` (profile exists, no fuel data by design)
- `mileage_full_tank_user`: `PASS`
- `mileage_gauge_user`: `PASS`
- `history_limit_50_user`: `PASS`
- `history_limit_10_user`: `PASS`

## 5. Screenshots
Captured via Playwright authenticated session:
- `web_app/test_reports/2026-02-15/screenshots/analytics_default.png`
- `web_app/test_reports/2026-02-15/screenshots/analytics_90d_fuel_only.png`
- `web_app/test_reports/2026-02-15/screenshots/analytics_custom_range_2025.png`

CSV from UI export flow:
- `web_app/test_reports/2026-02-15/screenshots/analytics_export_from_ui.csv`

## 6. Edge Cases Tested
- Empty/denied collection fallback (no crash, safe empty arrays).
- All categories unchecked prevention (auto-enables Fuel to keep view meaningful).
- Open-ended date behavior using all-time preset with min/max dataset dates.
- No mileage rows case -> mileage KPI shows `NA`.
- No valid odometer span case -> cost per km shows `NA`.

## 7. Limitations Observed
- Firestore security rules can still affect category visibility per environment; if `service_logs` / `other_charges` rules are not deployed, analytics degrades to available categories.
- Browser CSV export contents depend on active filter state at export moment.

## 8. Files Changed
- `web_app/analytics.html`
- `web_app/analytics.js`
- `web_app/test_reports/test_users_registry.json`
- `web_app/test_reports/2026-02-15/analytics_validation_result.json`
- `web_app/test_reports/2026-02-15/analytics_validation_export_sample.csv`
- `web_app/test_reports/2026-02-15/feature_test_users_batch_5_report.md`
- `web_app/test_reports/2026-02-15/screenshots/analytics_default.png`
- `web_app/test_reports/2026-02-15/screenshots/analytics_90d_fuel_only.png`
- `web_app/test_reports/2026-02-15/screenshots/analytics_custom_range_2025.png`
- `web_app/test_reports/2026-02-15/screenshots/analytics_export_from_ui.csv`
