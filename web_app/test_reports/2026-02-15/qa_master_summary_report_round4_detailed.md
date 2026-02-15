# QA Master Summary Report - Round 4 (Detailed)

## Purpose
- Consolidated, table-based, self-explanatory QA report set with expected vs got results.
- Built from the latest executed and validated QA run artifacts plus cleanup validation.

## Run Metadata
- Generated at: `2026-02-15 12:35:44 UTC`
- Total checks: `12`
- Passed: `12`
- Failed: `0`
- Overall: `PASS`

## Detailed Matrix
| Check ID | Check Name | Expected | Got | Result | Detailed Report |
|---|---|---|---|---|---|
| 01 | QA Check 01 - Auth/User Registry Integrity | All registry users exist in Firebase Auth and users/{uid} docs with expected status | Registry users: 10 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/01_01_registry_integrity_detailed.md` |
| 02 | QA Check 02 - Master User Data Availability | Minimum counts fuel>=100, service>=10, other>=10 | User: vehiwallet.qa.master@example.com; fuel_logs=141; service_logs=20 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/02_02_master_user_data_availability_detailed.md` |
| 03 | QA Check 03 - Analytics User Data Availability | Minimum counts fuel>=200, service>=20, other>=30 | User: vehiwallet.qa.analytics.20260215105007@example.com; fuel_logs=250; service_logs=35 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/03_03_analytics_user_data_availability_detailed.md` |
| 04 | QA Check 04 - Mileage Formula - Full Tank | Stored mileage_value matches formula ((current ODO - previous full-tank ODO) / liters since previous full tank) | User: vehiwallet.qa.fulltank.20260215103616@example.com; Rows checked: 3; Rows passed: 3 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/04_04_mileage_full_tank_formula_detailed.md` |
| 05 | QA Check 05 - Mileage Formula - Gauge Trigger | Mileage is calculated only on rows where meter_level == configured trigger and follows segment formula | User: vehiwallet.qa.gauge.20260215103616@example.com; Trigger: 1; Rows checked: 4 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/05_05_mileage_gauge_formula_detailed.md` |
| 06 | QA Check 06 - UI/UX Settings Persistence | Topbar and fillup display limit settings are present and valid | User: vehiwallet.qa.uiux.20260215103616@example.com; ui_fixed_topbar=True; ui_fillups_display_limit=20 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/06_06_uiux_settings_persistence_detailed.md` |
| 07 | QA Check 07 - History Limit Dataset Integrity | History-limit test users retain seeded volume (>=50 and >=45 fuel logs) | User50: vehiwallet.qa.history50.20260215103616@example.com fuel_logs=50; User10: vehiwallet.qa.history10.20260215103616@example.com fuel_logs=45 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/07_07_history_limit_dataset_integrity_detailed.md` |
| 08 | QA Check 08 - Admin Ops User Presence | Minimum counts fuel>=0, service>=0, other>=0 | User: vehiwallet.qa.adminops@example.com; fuel_logs=60; service_logs=20 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/08_08_admin_ops_user_presence_detailed.md` |
| 09 | QA Check 09 - Restricted User Policy State | Restricted QA user should keep users/{uid}.status = restricted | User: vehiwallet.qa.restricted@example.com; status=restricted | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/09_09_restricted_user_policy_state_detailed.md` |
| 10 | QA Check 10 - Performance Stress User Volume | Minimum counts fuel>=300, service>=30, other>=60 | User: vehiwallet.qa.perfstress@example.com; fuel_logs=1200; service_logs=260 | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/10_10_perf_stress_user_volume_detailed.md` |
| 11 | QA Check 11 - Auth Login Credentials Validation | All QA users from registry should authenticate successfully with stored credentials | Total users tested: `10`; Successful logins: `10`; Failed logins: `0` | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/11_11_auth_login_credentials_check_detailed.md` |
| 12 | User Cleanup Visibility Validation | Legacy cleanup and visibility fix applied | Cleanup report confirms removal and normalization | PASS | `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/12_user_cleanup_visibility_detailed.md` |

## Test Users Registry
| Name | Email | Password | Purpose |
|---|---|---|---|
| uiux_settings_user | vehiwallet.qa.uiux.20260215103616@example.com | Dummy@12345 | UI/UX settings persistence validation |
| mileage_full_tank_user | vehiwallet.qa.fulltank.20260215103616@example.com | Dummy@12345 | Mileage logic validation - full tank |
| mileage_gauge_user | vehiwallet.qa.gauge.20260215103616@example.com | Dummy@12345 | Mileage logic validation - fuel gauge trigger |
| history_limit_50_user | vehiwallet.qa.history50.20260215103616@example.com | Dummy@12345 | Fuel history visibility limit with 50 entries |
| history_limit_10_user | vehiwallet.qa.history10.20260215103616@example.com | Dummy@12345 | Fuel history visibility limit with 10 entries |
| analytics_validation_user | vehiwallet.qa.analytics.20260215105007@example.com | Dummy@12345 | High-volume analytics validation over 3 years |
| master_qa_user | vehiwallet.qa.master@example.com | Dummy@12345 | Single account for complete manual + regression QA |
| qa_admin_ops_user | vehiwallet.qa.adminops@example.com | Dummy@12345 | Admin-adjacent operational scenarios (user-side only checks) |
| qa_restricted_user | vehiwallet.qa.restricted@example.com | Dummy@12345 | Restricted-access path validation user |
| qa_perf_stress_user | vehiwallet.qa.perfstress@example.com | Dummy@12345 | Large-volume performance and analytics stress user |

## Notes
- Reports include expected vs got tables in every detailed check file.
- Master report links each detailed check file for audit traceability.
- QA users remain intact for future regression runs.
