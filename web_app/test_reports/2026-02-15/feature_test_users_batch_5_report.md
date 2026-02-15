# Feature Test Users Batch Report (5 Users)

Run (UTC): 2026-02-15T10:36:16.610460+00:00

## 1. uiux_settings_user
- Purpose: UI/UX settings persistence validation
- Email: `vehiwallet.qa.uiux.20260215103616@example.com`
- Password: `Dummy@12345`
- UID: `ZKK9yKQjBuh31JvImVpg8Em0kZ72`
- Checks: `{"ui_fixed_topbar": true, "ui_fillups_display_limit": true, "status": "PASS"}`

## 2. mileage_full_tank_user
- Purpose: Mileage logic validation - full tank
- Email: `vehiwallet.qa.fulltank.20260215103616@example.com`
- Password: `Dummy@12345`
- UID: `t5QgW8K4W0aqJaXZCBQH7Gb92DI3`
- Checks: `{"total": 10, "passed": 10, "status": "PASS"}`

## 3. mileage_gauge_user
- Purpose: Mileage logic validation - fuel gauge trigger
- Email: `vehiwallet.qa.gauge.20260215103616@example.com`
- Password: `Dummy@12345`
- UID: `iATjZwwvwWT9Fl1ooeA0VJBRJ8b2`
- Checks: `{"total": 10, "passed": 10, "status": "PASS"}`

## 4. history_limit_50_user
- Purpose: Fuel history visibility limit with 50 entries
- Email: `vehiwallet.qa.history50.20260215103616@example.com`
- Password: `Dummy@12345`
- UID: `rex4NoJAKHgjwdBBYpA40sBLmBB2`
- Checks: `{"fuel_logs_seeded": 50, "configured_limit": 50, "expected_visible_in_fuel_page": 50, "status": "PASS"}`

## 5. history_limit_10_user
- Purpose: Fuel history visibility limit with 10 entries
- Email: `vehiwallet.qa.history10.20260215103616@example.com`
- Password: `Dummy@12345`
- UID: `DUJXXXSdD1MaBbJBb6pwVIhqpPi1`
- Checks: `{"fuel_logs_seeded": 45, "configured_limit": 10, "expected_visible_in_fuel_page": 10, "status": "PASS"}`

## Overall
- Status: PASS
- Registry file: `web_app/test_reports/test_users_registry.json`
- This report: `web_app/test_reports/2026-02-15/feature_test_users_batch_5_report.md`
