# Vehiwallet APK Releases

This folder is the local release workspace for versioned Vehiwallet APKs.

## Current release

- Version: `1.1.0`
- File: `vehiwallet_apk_1.1.0.apk`
- Variant: native Android debug APK
- Source build module: `mobile_android_app/android/nativeapp`
- Package: `com.pratha.vehiwallet`
- Build command: `:nativeapp:assembleDebug`
- Verified size: `31,873,832` bytes (built 2026-09-14)

APK binaries in this folder are ignored by Git so the repository does not grow with generated build artifacts. This README remains tracked so the release convention and current version are visible to every contributor.

## Versioning rules

1. Start at `1.0.0`.
2. Use semantic versions: increment the patch number for fixes, the minor number for backward-compatible features, and the major number for breaking product changes.
3. Use the exact version in the APK filename: `vehiwallet_apk_<version>.apk`.
4. Increment Android `versionCode` for every APK build. Never reuse a version code for a new artifact.
5. Update this file and the root `update_log.md` before committing and pushing.
6. Record the build variant, APK size, tests, and any device/emulator verification honestly.

## Release checklist

- [ ] Update `versionName` and `versionCode`.
- [ ] Run the applicable tests.
- [ ] Run `npx cap copy android` when web assets changed.
- [ ] Build `:nativeapp:assembleDebug` or the approved release variant.
- [ ] Copy the output to `apk_release/vehiwallet_apk_<version>.apk`.
- [ ] Verify the APK exists and has non-zero size.
- [ ] Update this README and root `update_log.md`.
- [ ] Review the diff and push the commit without force-pushing.

## Release history

### 1.1.0

- Mobile UI/UX surgery: neutral backgrounds, compact dashboard, discrete 0–8 fuel-level selector, compact history controls, and edit-mode station preservation.
- Removed active Fuel Level After and redundant location action buttons while preserving legacy data fields.

### 1.0.0

- First versioned release in this workspace.
- Includes the fuel-history management upgrade, live fuel pricing calculations, historical mileage recalculation, required-field validation, and the professional mobile/web visual refresh.
