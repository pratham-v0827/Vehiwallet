# Vehiwallet

Professional UI/UX fuel tracking web app with Firebase Auth + Firestore, plus a Python `system_app/` (untouched). This README documents structure, Firebase setup, data schema, and deployment so you can resume after a long break.

---

## Repo Layout

```
Vehiwallet/
  android/                   # Capacitor Android project
  system_app/                # Python app (do not touch here)
  web_app/                   # Web UI (host this)
    admin.html
    admin.js
    index.html               # entry page (same as user_auth)
    login.html               # no separate admin login, redirects to user_auth
    profile.html
    profile.js
    styles.css
    user_auth.html
    user_auth.js
    web_page.html
    assets/logo/             # Brand logo files
  capacitor.config.json      # Capacitor config (web dir set to web_app)
  package.json
  package-lock.json
  .gitignore
  README.md
```

> Note: `system_app/*.json` is ignored in `.gitignore` to protect Firebase Admin SDK keys.

---

## What This App Does

### User Side
- Login/Register with Firebase Auth (email + password)
- Remember‑me toggle (local/session persistence)
- Password reset via email (Firebase reset link flow)
- User dashboard (fuel logs + metrics)
- Profile editing on a **separate** page

### Admin Side
- Admin‑only access to admin panel (`admin.html`)
- Create users (Firebase Auth + Firestore profile)
- Restrict/unrestrict users
- Delete user profile (Firestore only)
- View/delete all fuel logs

---

## Branding
- App name is `Vehiwallet`.
- Shared web logo path is `web_app/assets/logo/vehiwallet-logo.png`.
- Current `vehiwallet-logo.png` is a placeholder file. Replace it with your final logo image using the same filename.

---

## Firebase Setup

### 1) Create/Use Firebase Project
- Firebase Console → Create/select project
- Add Web App → copy config
- Enable **Authentication → Email/Password**

### 2) Admin User
Create the admin user in Firebase Auth:
- Email: `admin001@fueltracker.local`
- Password: `admin@123`

Then open Authentication → Users → click admin user → copy **UID**

### 3) Update Admin UID in Code
Set the UID in:
- `web_app/admin.js`
- `web_app/user_auth.js`

```js
const ADMIN_UID = "<YOUR_ADMIN_UID>";
```

### 4) Firestore Database
Enable **Cloud Firestore** (test mode for dev, then apply rules below).

---

## Firestore Data Model

### Collection: `users`
Document ID = Firebase Auth `uid`

Fields:
```
first_name: string
last_name: string
email: string
gender: string
vehicle_type: string
vehicle_model: string
fuel_type: string
registration_number: string
status: "active" | "restricted"
createdAt: timestamp
updatedAt: timestamp
createdBy: uid (admin uid, if created by admin)
```

### Collection: `fuel_logs`
Document ID = auto

Fields:
```
odometer_reading: number
fuel_volume: number
fuel_price: number
fuel_total_cost: number
fuel_type: string
location: string
notes: string
uid: string (owner uid)
user_email: string
user_name: string
date: timestamp
```

---

## Firestore Security Rules

Replace `ADMIN_UID_HERE` with your admin UID:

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

---

## Web App Pages (UI/UX)

### `user_auth.html`
- Login + Register tabs
- Remember‑me
- Forgot password → email reset
- Restricted user shows: “Admin has restricted your access. Please contact site admin.”

### `web_page.html`
- User dashboard
- Adds fuel logs for current user only
- User menu: Edit profile, Logout

### `profile.html`
- Dedicated profile editor

### `admin.html`
- Admin only
- User management + log management

---

## Hosting

### Vercel (Recommended)
- Import GitHub repo
- Root directory: `web_app`
- No build command
- No output directory

URLs after deploy:
```
https://<project>.vercel.app/user_auth.html
https://<project>.vercel.app/web_page.html
https://<project>.vercel.app/admin.html
```

### GitHub Pages
- Settings → Pages → Deploy from branch
- Branch: `main`
- Folder: `/web_app`

---

## Common Issues

### “Missing or insufficient permissions”
Fix by applying the Firestore rules above.

### Admin login goes to user page
Ensure `ADMIN_UID` is correct in `user_auth.js` and `admin.js`.

### Restricted users still access
Check that `users/{uid}.status` is set to `restricted`.

---

## Security Notes
- Admin SDK keys must never be committed.
- Firestore rules must be locked to admin UID for production.
- Never store plain text passwords in Firestore (we only store via Firebase Auth).

---

## Future Enhancements (Planned)
- Advanced analytics page
- Log comparison + trends
- Admin dashboard KPIs
- Export reports (CSV/PDF)

---

## Quick Start Checklist
1. Set Firebase config in JS files
2. Enable Auth (Email/Password)
3. Create admin user and paste UID
4. Create Firestore and set rules
5. Deploy `web_app/`

---

## Android App (Capacitor)

The Android app wraps the `web_app/` folder using Capacitor. The entry page is `web_app/index.html`.

### Prerequisites (Windows)
- Node.js LTS (npm)
- JDK 17
- Android Studio + Android SDK

### Build Debug APK
From repo root:
```
npx cap copy android
cd android
.\gradlew assembleDebug
```

APK output:
```
android/app/build/outputs/apk/debug/app-debug.apk
```

### Update After Web Changes
```
npx cap copy android
cd android
.\gradlew assembleDebug
```

### Notes
- `android/local.properties` is local and ignored (stores SDK path).
- Debug APKs are not committed.

---

## License
Private / personal project.

