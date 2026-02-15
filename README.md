# Vehiwallet

Vehicle expense tracking platform with web app (`web_app/`) and Android projects (`mobile_android_app/`).

## Quick Navigation
- Web app entry: `web_app/index.html`
- User auth: `web_app/user_auth.html`
- Dashboard: `web_app/web_page.html`
- Fuel Fill: `web_app/fuel.html`
- Service: `web_app/service.html`
- Other Charges: `web_app/other_charges.html`
- Analytics: `web_app/analytics.html`
- Settings: `web_app/settings.html`
- Profile: `web_app/profile.html`
- Admin console: `web_app/admin.html`
- Shared logo: `web_app/assets/logo/vehiwallet-logo.png`

## Repository Layout
```text
Vehiwallet/
  mobile_android_app/          # Android projects (native + web wrapper)
  qa_tools/                    # QA helper scripts
  system_app/                  # Legacy python app (kept untouched)
  web_app/                     # Main production web app
    test_reports/              # QA evidence and regression reports
  README.md
```

## Web App Features
- Firebase Email/Password authentication
- Role-based admin access
- Fuel / Service / Other charge tracking
- Mileage modes: full tank and gauge trigger
- Dashboard insights + analytics filters/charts
- User settings (UI/UX and mileage behavior)

## Firebase Collections
- `users`
- `fuel_logs`
- `service_logs`
- `other_charges`

## Firestore Security Rules (Baseline)
Update admin UID before deploy:

```rules
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isAdmin() {
      return request.auth != null && request.auth.uid == "ADMIN_UID_HERE";
    }
    function isSignedIn() {
      return request.auth != null;
    }
    function isOwner() {
      return isSignedIn() && resource.data.uid == request.auth.uid;
    }
    function isOwnerCreate() {
      return isSignedIn() && request.resource.data.uid == request.auth.uid;
    }

    match /users/{userId} {
      allow read, write: if isAdmin();
      allow read, write: if isSignedIn() && request.auth.uid == userId;
    }

    match /fuel_logs/{logId} {
      allow create: if isAdmin() || isOwnerCreate();
      allow read, update, delete: if isAdmin() || isOwner();
    }

    match /service_logs/{logId} {
      allow create: if isAdmin() || isOwnerCreate();
      allow read, update, delete: if isAdmin() || isOwner();
    }

    match /other_charges/{logId} {
      allow create: if isAdmin() || isOwnerCreate();
      allow read, update, delete: if isAdmin() || isOwner();
    }
  }
}
```

## QA Reports and Evidence
All QA artifacts are in `web_app/test_reports/`.

Primary files:
- Latest detailed master report: `web_app/test_reports/2026-02-15/qa_master_summary_report_round4_detailed.md`
- Latest detailed check suite: `web_app/test_reports/2026-02-15/qa_suite_round4_detailed/`
- Detailed machine-readable summary: `web_app/test_reports/2026-02-15/qa_round4_detailed_results.json`
- User cleanup and visibility validation: `web_app/test_reports/2026-02-15/user_cleanup_visibility_fix.md`
- QA account registry (reusable users): `web_app/test_reports/test_users_registry.json`

Previous baselines:
- Round 3 master: `web_app/test_reports/2026-02-15/qa_master_summary_report_round3.md`
- Round 3 suite: `web_app/test_reports/2026-02-15/qa_suite_round3/`
- Round 2 master: `web_app/test_reports/2026-02-15/qa_master_summary_report_round2.md`
- Round 2 suite: `web_app/test_reports/2026-02-15/qa_suite_round2/`

## Backup Convention
Source backups are stored under:
- `g:\code_backups\vehi_wallet_src_backup_DD_MM_YYYY_HHMMSS`

Latest backup for this update:
- `g:\code_backups\vehi_wallet_src_backup_15_02_2026_175007`

## Build Notes
### Web
Deploy `web_app/` to hosting (Vercel recommended).

### Android Web Wrapper (Capacitor)
```powershell
npx cap copy android
cd android
.\gradlew assembleDebug
```

## Next Iterations
- Continue feature development on web app first.
- Run regression from `test_users_registry.json` before every release.
- Keep report set updated in `web_app/test_reports/` and commit with release tags.
