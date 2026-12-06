# Releasing Vehiwallet

Android and web release independently. Android releases are tagged `vX.Y.Z`; the web app and Firestore rules deploy from `main`.

## Android release (tag-driven)

1. Make sure `main` is green in CI and contains everything for the release.
2. Add a dated `update_log.md` entry for the release (what changed, what was verified, what was not).
3. Tag and push:

   ```powershell
   git switch main; git pull
   git tag -a v1.6.0 -m "Vehiwallet 1.6.0"
   git push origin v1.6.0
   ```

4. Approve the run: the job waits for a maintainer review in the `release` environment (Actions → the run → *Review deployments*).
5. [`release-android.yml`](.github/workflows/release-android.yml) then:
   - checks that the tagged commit is on `main`;
   - runs the unit tests and builds the release APK with `versionName 1.6.0` and `versionCode 10600`;
   - signs it with the release key and the rotation lineage, then checks the signer fingerprints for Android 7–8 and 9+, the version, and that it is not debuggable;
   - publishes `vehiwallet_apk_1.6.0.apk`, `SHA256SUMS.txt` and generated release notes as a GitHub Release, with a build provenance attestation.
6. Edit the release notes if needed (immutable releases lock the APK and the tag, not the notes), and install the APK over the previous release on a device to confirm the upgrade works.

**Versions:** `versionCode = major*10000 + minor*100 + patch`, with minor and patch below 100. A newer tag always has a higher `versionCode`. Installed APKs can't be downgraded, so a hotfix is always a new patch tag (`v1.6.1`), never a re-tag.

**Repository protections:**

- **`release` environment:** a required maintainer review, and only `v*.*.*` tags may deploy to it.
- **Tag rulesets:** only repository admins can create `v*` tags, and nobody can move or delete one. To fix a mistaken tag that has no release yet, temporarily disable the "Release tags: never move or delete" ruleset, then turn it back on.
- **Immutable releases:** once published, a release's assets and its tag can't change, so a bad release is fixed with a new patch version.

### Signing keys

| Secret (Settings → Environments → `release` → Environment secrets) | Contents |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | base64 of `vehiwallet-release.jks` (alias `vehiwallet`) |
| `RELEASE_KEYSTORE_PASSWORD` | its store/key password |
| `ROTATION_OLD_KEYSTORE_BASE64` | base64 of the original signing key (the Android debug keystore used for 1.x up to 1.5.0) |

- 1.0.0–1.5.0 were signed with a debug key. From 1.6.0 on, APKs are signed with the release key **plus** a rotation lineage (`mobile_android_app/android/signing/vehiwallet-signing.lineage`). Android 9+ trusts the new key as the successor of the old one; Android 7–8 still verify the old signer. Existing installs upgrade in place on every supported Android version.
- The keystore and its password are kept outside the repo, with an offline backup. **If the release keystore is lost, no future update can be installed over existing installs.** Keep at least two offline copies.
- To rotate again later, create a new key, extend the lineage with `apksigner rotate --in <current lineage> …`, and update the secrets.
- If Google Play is adopted, enrol in Play App Signing and use this key as the upload key.

## Web app and Firestore rules

- Merging to `main` with changes to `web_app/`, `firestore.rules` or `firebase.json` runs [`deploy-firebase.yml`](.github/workflows/deploy-firebase.yml). It runs the rules tests, then `firebase deploy --only firestore:rules,hosting`.
- The workflow deploys only when the `FIREBASE_DEPLOY_SERVICE_ACCOUNT` secret holds a JSON key for a service account with the **Firebase Hosting Admin** and **Firebase Rules Admin** roles. Without it, the job skips.
- Manual deploy: `npx firebase-tools deploy --only firestore:rules,hosting` from the repo root, after `firebase login`.
- **Rollback:** web: Firebase console → Hosting → release history → *Rollback*. Rules: Firebase console → Firestore → Rules → history, or revert the commit and redeploy.
- After deploying, check that sign-in and Preview Mode work at https://fueltrackerapp-39888.web.app.

## Release checklist

- [ ] CI green on `main`
- [ ] `update_log.md` entry written
- [ ] Rules changes have tests in `firestore_tests/`
- [ ] Tag pushed; release workflow green; APK, checksum and notes on the GitHub Release
- [ ] Upgrade over the previous APK checked on a device or emulator
- [ ] Web: deploy workflow green; sign-in and Preview Mode checked on the live site
