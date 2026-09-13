# VehiWallet Native v0.8.3 Visual System Pass

Date: 2026-02-17  
Build: `0.8.3` (`versionCode 5`)

## Visual System Work

- Introduced design tokens:
  - `core/designsystem/theme/Tokens.kt`
  - spacing scale
  - corner radius scale
  - icon size scale
  - elevation scale
- Introduced typography scale:
  - `core/designsystem/theme/Type.kt`
  - consistent headline/title/body/label hierarchy
- Introduced shape system:
  - `core/designsystem/theme/Shape.kt`
  - wired in `Theme.kt`

## UI Consistency Applied

- Unified card radius/elevation usage across summary, insight, help, and skeleton cards.
- Standardized spacing primitives in core reusable components.
- Standardized icon sizing in top app bar/logo area.
- Kept motion + pull-to-refresh + skeleton behavior from v0.8.2.
- Insights upgraded to full-screen swipeable story experience (status-style overlay).
- Fuel tab redesigned with clear segmented structure (`Fuel Entry` / `Fuel History`).
- Service screen stabilized so only service history panel scrolls internally (no page jump).

## Build Validation

| Check | Command | Result |
|---|---|---|
| Native build | `:nativeapp:assembleDebug` | PASS |
| Static checks | `:nativeapp:lintDebug` | PASS |

## Artifact

- `G:\VehiWallet-Releases\v0.8.3\VehiWallet_native_v0.8.3.apk`

## Backup

- `G:\code_backups\vehi_wallet_src_backup_17_02_2026_004023`
