# QA Check 05 - Mileage Formula - Gauge Trigger

## Check Metadata
- Started: `2026-02-15 11:57:05 UTC`
- Completed: `2026-02-15 11:57:05 UTC`
- Result: `PASS`

## Expected
- Mileage is calculated only on rows where meter_level == configured trigger and follows segment formula

## Observed
- User: vehiwallet.qa.gauge.20260215103616@example.com
- Trigger: 1
- Rows checked: 4
- Rows passed: 4
- No mismatches

## Step Timeline (Minute-level)
- 2026-02-15 11:57:05 UTC | Resolved gauge user UID
- 2026-02-15 11:57:05 UTC | Fetched fuel logs: 10
- 2026-02-15 11:57:05 UTC | Loaded trigger=1
- 2026-02-15 11:57:05 UTC | Validated gauge mileage rows=4
