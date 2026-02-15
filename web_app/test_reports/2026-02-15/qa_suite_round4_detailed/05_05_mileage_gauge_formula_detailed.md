# Detailed QA Check 05 - Mileage Formula - Gauge Trigger

## Test Case
- Source report: `web_app/test_reports/2026-02-15/qa_suite_round3/05_mileage_gauge_formula.md`

## Expected vs Got
| Parameter | Expected | Got | Result |
|---|---|---|---|
| Primary assertion | Mileage is calculated only on rows where meter_level == configured trigger and follows segment formula | User: vehiwallet.qa.gauge.20260215103616@example.com; Trigger: 1; Rows checked: 4 | PASS |
| Observation 1 | Captured in source run | User: vehiwallet.qa.gauge.20260215103616@example.com | PASS |
| Observation 2 | Captured in source run | Trigger: 1 | PASS |
| Observation 3 | Captured in source run | Rows checked: 4 | PASS |
| Observation 4 | Captured in source run | Rows passed: 4 | PASS |
| Observation 5 | Captured in source run | No mismatches | PASS |

## Timeline (from executed run)
- 2026-02-15 11:57:05 UTC | Resolved gauge user UID
- 2026-02-15 11:57:05 UTC | Fetched fuel logs: 10
- 2026-02-15 11:57:05 UTC | Loaded trigger=1
- 2026-02-15 11:57:05 UTC | Validated gauge mileage rows=4

## Verdict
- Result: `PASS`
