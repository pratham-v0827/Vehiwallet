# Web App Fuel Mileage Test Report (Gauge Trigger Mode)

Date (UTC): 2026-02-15T10:14:54Z
Project: `fueltrackerapp-39888`
Scope: Dummy user creation, fuel log seeding (6 entries), fuel-bar-trigger mileage validation

## Test User
- Email: `vehiwallet.gauge.test.20260215101452@example.com`
- Password: `Dummy@12345`
- UID: `12jfNaND0dUZBc1xtftDDnEMfw83`
- Profile settings:
- `mileage_method = gauge`
- `fuel_gauge_trigger = 1`
- `gauge_trigger_enabled = true`

## Seeded Fuel Logs
| # | Doc ID | Odometer | Liters | Meter (before fill) | Expected Mileage | Actual Mileage | Result |
|---|---|---:|---:|---:|---:|---:|---|
| 1 | `ZOhdiD7O4JOQXaSFn0BS` | 15000 | 7 | 2 | NA | NA | PASS |
| 2 | `HGlhdkRTobUv1LW7t0NG` | 15110 | 6 | 1 | NA | NA | PASS |
| 3 | `9VonS94Zvep4mQMDX47v` | 15240 | 6 | 3 | NA | NA | PASS |
| 4 | `7iTVqDEROuKYkDNgPXNg` | 15390 | 8 | 1 | 20.000 | 20.000 | PASS |
| 5 | `J7plXZ0YEijfMZKhKuVq` | 15500 | 5 | 2 | NA | NA | PASS |
| 6 | `rRn8x2IqYLTtrbwUOCEH` | 15670 | 9 | 1 | 20.000 | 20.000 | PASS |

## Validation Logic
Mileage calculation mode validated against `web_app/fuel.js` gauge formula:

`If meter_level == trigger, Mileage = (current_odometer - last_trigger_odometer) / total_liters_filled_since_last_trigger_including_current`

Checks performed:
- Entries where meter bar != trigger -> mileage must be `NA`
- First trigger entry with no previous trigger -> mileage must be `NA`
- Later trigger entries with previous trigger -> computed mileage must match stored `mileage_value`

## Final Result
- Logs created: `6`
- Trigger bar: `1`
- Mileage checks passed: `6/6`
- Overall status: `PASS`
