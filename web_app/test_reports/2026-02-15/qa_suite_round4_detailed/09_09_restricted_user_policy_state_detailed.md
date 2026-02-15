# Detailed QA Check 09 - Restricted User Policy State

## Test Case
- Source report: `web_app/test_reports/2026-02-15/qa_suite_round3/09_restricted_user_policy_state.md`

## Expected vs Got
| Parameter | Expected | Got | Result |
|---|---|---|---|
| Primary assertion | Restricted QA user should keep users/{uid}.status = restricted | User: vehiwallet.qa.restricted@example.com; status=restricted | PASS |
| Observation 1 | Captured in source run | User: vehiwallet.qa.restricted@example.com | PASS |
| Observation 2 | Captured in source run | status=restricted | PASS |

## Timeline (from executed run)
- 2026-02-15 11:57:06 UTC | Loaded restricted user profile

## Verdict
- Result: `PASS`
