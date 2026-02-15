# Web App Fuel Mileage Test Report

Date (UTC): 2026-02-15T10:05:30Z
Project: `fueltrackerapp-39888`
Scope: Dummy user creation, fuel log seeding (8 entries), full-tank mileage validation

## Test User
- Email: `vehiwallet.test.20260215100528@example.com`
- Password: `Dummy@12345`
- UID: `esF3OmOrS8ai0mHbsdDASh24dRX2`
- Profile settings:
- `mileage_method = full_tank`
- `fuel_gauge_trigger = 1`
- `gauge_trigger_enabled = true`

## Seeded Fuel Logs
| # | Doc ID | Odometer | Liters | Full Tank | Expected Mileage | Actual Mileage | Result |
|---|---|---:|---:|---|---:|---:|---|
| 1 | `8FBebqPHPIYaCAjNpyrK` | 10000 | 10 | Yes | NA | NA | PASS |
| 2 | `ypW1i7VTujmS2UtePb2b` | 10120 | 8 | No | NA | NA | PASS |
| 3 | `05gnDCQYLkVTjv6t55U3` | 10280 | 7 | Yes | 18.667 | 18.667 | PASS |
| 4 | `kebomwaatWLI4hsjn4iR` | 10400 | 6 | No | NA | NA | PASS |
| 5 | `wkts4Wp2HwLmbjnuQ981` | 10550 | 5 | No | NA | NA | PASS |
| 6 | `d1q86EpZ1GLj4VYZMEYy` | 10720 | 9 | Yes | 22.000 | 22.000 | PASS |
| 7 | `d1Mq1PIkqqs9GqEBuch2` | 10820 | 6 | No | NA | NA | PASS |
| 8 | `47YgqOBta9fhDUqqUTkM` | 10990 | 8 | Yes | 19.286 | 19.286 | PASS |

## Validation Logic
Mileage calculation mode validated against `web_app/fuel.js` full-tank formula:

`Mileage = (current_odometer - last_full_tank_odometer) / total_liters_filled_since_last_full_tank_including_current`

Checks performed:
- For non-full-tank entries -> mileage must be `NA`
- For full-tank entries with no previous full-tank -> mileage must be `NA`
- For full-tank entries with valid previous full-tank -> computed mileage must match stored `mileage_value`

## Final Result
- Logs created: `8`
- Mileage checks passed: `8/8`
- Overall status: `PASS`
