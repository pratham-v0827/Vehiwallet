# Fuel Tracker Android App (Capacitor)

This Android project is generated and managed by Capacitor. It wraps the web UI from `../web_app` and uses `index.html` as the entry page.

---

## Prerequisites (Windows)
- Node.js LTS (npm)
- JDK 17
- Android Studio + Android SDK

Verify:
```
node -v
npm -v
java -version
```

---

## Build Debug APK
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

---

## Update After Web Changes
Any change in `web_app/` must be copied into Android assets and rebuilt:
```
npx cap copy android
cd android
.\gradlew assembleDebug
```

---

## Release APK (Optional)
1. Create a keystore (example):
```
keytool -genkeypair -v -keystore fueltracker-release.keystore -alias fueltracker -keyalg RSA -keysize 2048 -validity 10000
```
2. Configure signing in `android/app/build.gradle`.
3. Build release:
```
.\gradlew assembleRelease
```

Release output:
```
android/app/build/outputs/apk/release/app-release.apk
```

---

## Troubleshooting
- **SDK not found**: ensure Android SDK installed, and `android/local.properties` contains:
```
sdk.dir=C:\\Users\\prath\\AppData\\Local\\Android\\Sdk
```
- **Web changes not showing**: run `npx cap copy android` before building.

