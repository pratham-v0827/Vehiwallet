# VehiWallet Native v0.8.2 UX Motion Report

Date: 2026-02-17  
Build: `0.8.2` (`versionCode 4`)

## Scope Implemented

- Removed redundant top quick-action buttons below dashboard hero.
- Added mobile-first user menu (`Profile`, `Settings`, `Help`, `Analytics`, `Logout`) with icons.
- Added separate routes/pages:
  - Profile
  - Settings
  - Help (FAQ with mileage explanation)
  - Crash & Feedback
- Added pull-to-refresh on dashboard.
- Added dashboard skeleton loading cards.
- Added improved in-screen transition feel (animated entry for loaded dashboard section).
- Added scrollable structured Recent Activity panel (fixed height, top 10 entries).
- Added dashboard "story-style" insights row (Today spend, Month spend, Avg/day, category spend this month).
- Removed left-side username text near app logo in top bar title.
- Added fuel location UX polish:
  - explicit loading text: "Waiting... auto fetching location"
  - inline progress indicator
  - location suggestions while typing
  - map pin/search action
- Added toast-based feedback for success/error events on key pages.
- Fuel/Service/Other history sections now:
  - limited to latest 10
  - internally scrollable panels
  - visible right-side custom scrollbar

## Validation

| Check | Command | Result |
|---|---|---|
| Native build | `:nativeapp:assembleDebug` | PASS |
| Lint | `:nativeapp:lintDebug` | PASS |

## Artifact

- `G:\VehiWallet-Releases\v0.8.2\VehiWallet_native_v0.8.2.apk`

## Backup

- `G:\code_backups\vehi_wallet_src_backup_17_02_2026_001701`
