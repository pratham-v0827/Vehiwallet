# Detailed QA Check 02 - Master User Data Availability

## Test Case
- Source report: `web_app/test_reports/2026-02-15/qa_suite_round3/02_master_user_data_availability.md`

## Expected vs Got
| Parameter | Expected | Got | Result |
|---|---|---|---|
| Primary assertion | Minimum counts fuel>=100, service>=10, other>=10 | User: vehiwallet.qa.master@example.com; fuel_logs=141; service_logs=20 | PASS |
| Observation 1 | Captured in source run | User: vehiwallet.qa.master@example.com | PASS |
| Observation 2 | Captured in source run | fuel_logs=141 | PASS |
| Observation 3 | Captured in source run | service_logs=20 | PASS |
| Observation 4 | Captured in source run | other_charges=35 | PASS |

## Timeline (from executed run)
- 2026-02-15 11:57:04 UTC | Loaded UID for master_qa_user
- 2026-02-15 11:57:05 UTC | Fetched fuel_logs=141
- 2026-02-15 11:57:05 UTC | Fetched service_logs=20
- 2026-02-15 11:57:05 UTC | Fetched other_charges=35

## Verdict
- Result: `PASS`
