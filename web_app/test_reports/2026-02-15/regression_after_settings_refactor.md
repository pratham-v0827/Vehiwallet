# Regression Verification Report

Date (UTC): 2026-02-15T10:27:31Z
Purpose: Re-run mileage validation after settings-page/navigation refactor.
Overall status: PASS

## Backup
- Created source backup at: `g:\code_backups\vehi_wallet_src_backup_15_02_2026_2`
- Scope: repo source copied, excluded heavy/generated folders (`node_modules`, Gradle build caches, APKs).

## Regression Test 1: Full Tank Mileage
- User: `vehiwallet.regress.full.20260215102731@example.com`
- Password: `Dummy@12345`
- UID: `HdiZI5lwJ8V2q0k9PjJ1jaW4bxf1`
- Result: PASS (`5/5` rows)

| # | Doc ID | Expected | Actual | Status |
|---|---|---:|---:|---|
| 1 | `uE73HzywKSjOsNFHyFsw` | NA | NA | PASS |
| 2 | `Ggd3NSICaHYLgYeCBklS` | NA | NA | PASS |
| 3 | `UDysTcYTxh3ZF2ZgsT7c` | 20.000 | 20.000 | PASS |
| 4 | `IyvZ7nfDM4Tl6SwGPGxV` | NA | NA | PASS |
| 5 | `bjUV3B62gFw2SALZLKXD` | 22.667 | 22.667 | PASS |

## Regression Test 2: Gauge Trigger Mileage (Trigger = 1)
- User: `vehiwallet.regress.gauge.20260215102731@example.com`
- Password: `Dummy@12345`
- UID: `Mueb6tFCMCOqwLHcWFltC7maCK33`
- Result: PASS (`5/5` rows)

| # | Doc ID | Expected | Actual | Status |
|---|---|---:|---:|---|
| 1 | `gFx3uMPAVkK9J0XHQRp8` | NA | NA | PASS |
| 2 | `nVamlI02MCXZpFo9KY6D` | NA | NA | PASS |
| 3 | `K6gTt3peAEnpS61LFgck` | NA | NA | PASS |
| 4 | `KL8omg9FfrnAcrLLTJ0R` | 22.143 | 22.143 | PASS |
| 5 | `mxCDKLjRkvsF3gXNFhQg` | 17.778 | 17.778 | PASS |

## Conclusion
- Settings page split and nav changes did not break mileage logic.
- Both full-tank and gauge-trigger calculations are still correct.
