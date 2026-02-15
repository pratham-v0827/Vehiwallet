# Detailed QA Check 08 - Admin Ops User Presence

## Test Case
- Source report: `web_app/test_reports/2026-02-15/qa_suite_round3/08_admin_ops_user_presence.md`

## Expected vs Got
| Parameter | Expected | Got | Result |
|---|---|---|---|
| Primary assertion | Minimum counts fuel>=0, service>=0, other>=0 | User: vehiwallet.qa.adminops@example.com; fuel_logs=60; service_logs=20 | PASS |
| Observation 1 | Captured in source run | User: vehiwallet.qa.adminops@example.com | PASS |
| Observation 2 | Captured in source run | fuel_logs=60 | PASS |
| Observation 3 | Captured in source run | service_logs=20 | PASS |
| Observation 4 | Captured in source run | other_charges=25 | PASS |

## Timeline (from executed run)
- 2026-02-15 11:57:06 UTC | Loaded UID for qa_admin_ops_user
- 2026-02-15 11:57:06 UTC | Fetched fuel_logs=60
- 2026-02-15 11:57:06 UTC | Fetched service_logs=20
- 2026-02-15 11:57:06 UTC | Fetched other_charges=25

## Verdict
- Result: `PASS`
