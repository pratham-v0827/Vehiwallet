# QA Check 04 - Mileage Formula - Full Tank

## Check Metadata
- Started: `2026-02-15 11:57:05 UTC`
- Completed: `2026-02-15 11:57:05 UTC`
- Result: `PASS`

## Expected
- Stored mileage_value matches formula ((current ODO - previous full-tank ODO) / liters since previous full tank)

## Observed
- User: vehiwallet.qa.fulltank.20260215103616@example.com
- Rows checked: 3
- Rows passed: 3
- No mismatches

## Step Timeline (Minute-level)
- 2026-02-15 11:57:05 UTC | Resolved full tank user UID
- 2026-02-15 11:57:05 UTC | Fetched fuel logs: 10
- 2026-02-15 11:57:05 UTC | Validated full-tank mileage rows=3
