# Detailed QA Check 04 - Mileage Formula - Full Tank

## Test Case
- Source report: `web_app/test_reports/2026-02-15/qa_suite_round3/04_mileage_full_tank_formula.md`

## Expected vs Got
| Parameter | Expected | Got | Result |
|---|---|---|---|
| Primary assertion | Stored mileage_value matches formula ((current ODO - previous full-tank ODO) / liters since previous full tank) | User: vehiwallet.qa.fulltank.20260215103616@example.com; Rows checked: 3; Rows passed: 3 | PASS |
| Observation 1 | Captured in source run | User: vehiwallet.qa.fulltank.20260215103616@example.com | PASS |
| Observation 2 | Captured in source run | Rows checked: 3 | PASS |
| Observation 3 | Captured in source run | Rows passed: 3 | PASS |
| Observation 4 | Captured in source run | No mismatches | PASS |

## Timeline (from executed run)
- 2026-02-15 11:57:05 UTC | Resolved full tank user UID
- 2026-02-15 11:57:05 UTC | Fetched fuel logs: 10
- 2026-02-15 11:57:05 UTC | Validated full-tank mileage rows=3

## Verdict
- Result: `PASS`
