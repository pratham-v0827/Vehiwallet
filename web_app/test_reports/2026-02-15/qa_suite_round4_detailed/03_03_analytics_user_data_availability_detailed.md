# Detailed QA Check 03 - Analytics User Data Availability

## Test Case
- Source report: `web_app/test_reports/2026-02-15/qa_suite_round3/03_analytics_user_data_availability.md`

## Expected vs Got
| Parameter | Expected | Got | Result |
|---|---|---|---|
| Primary assertion | Minimum counts fuel>=200, service>=20, other>=30 | User: vehiwallet.qa.analytics.20260215105007@example.com; fuel_logs=250; service_logs=35 | PASS |
| Observation 1 | Captured in source run | User: vehiwallet.qa.analytics.20260215105007@example.com | PASS |
| Observation 2 | Captured in source run | fuel_logs=250 | PASS |
| Observation 3 | Captured in source run | service_logs=35 | PASS |
| Observation 4 | Captured in source run | other_charges=55 | PASS |

## Timeline (from executed run)
- 2026-02-15 11:57:05 UTC | Loaded UID for analytics_validation_user
- 2026-02-15 11:57:05 UTC | Fetched fuel_logs=250
- 2026-02-15 11:57:05 UTC | Fetched service_logs=35
- 2026-02-15 11:57:05 UTC | Fetched other_charges=55

## Verdict
- Result: `PASS`
