# Detailed QA Check 10 - Performance Stress User Volume

## Test Case
- Source report: `web_app/test_reports/2026-02-15/qa_suite_round3/10_perf_stress_user_volume.md`

## Expected vs Got
| Parameter | Expected | Got | Result |
|---|---|---|---|
| Primary assertion | Minimum counts fuel>=300, service>=30, other>=60 | User: vehiwallet.qa.perfstress@example.com; fuel_logs=1200; service_logs=260 | PASS |
| Observation 1 | Captured in source run | User: vehiwallet.qa.perfstress@example.com | PASS |
| Observation 2 | Captured in source run | fuel_logs=1200 | PASS |
| Observation 3 | Captured in source run | service_logs=260 | PASS |
| Observation 4 | Captured in source run | other_charges=300 | PASS |

## Timeline (from executed run)
- 2026-02-15 11:57:06 UTC | Loaded UID for qa_perf_stress_user
- 2026-02-15 11:57:07 UTC | Fetched fuel_logs=1200
- 2026-02-15 11:57:07 UTC | Fetched service_logs=260
- 2026-02-15 11:57:07 UTC | Fetched other_charges=300

## Verdict
- Result: `PASS`
