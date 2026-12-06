# Security policy

## Supported versions

Only the latest release (the newest [GitHub Release](https://github.com/pratham-v0827/Vehiwallet/releases) and the current `main` web app) receives security fixes.

## Reporting a vulnerability

Please **do not open a public issue**. Report it privately through GitHub: open the repository's **Security** tab and choose **Report a vulnerability**.

Include what is affected (web, Android, Firestore rules), how to reproduce it, and the impact. You should get a reply within 7 days. Please give us a reasonable time to fix the issue before disclosing it publicly.

## How Vehiwallet is secured

- Both clients talk to Firebase directly. **`firestore.rules` is the security boundary**: users can only read and write their own records, only the admin account can change a user's status, and the shared "Preview Mode" demo account is read-only. The rules are tested in `firestore_tests/` on every change.
- Firebase web config values (API key, project ID) are public identifiers by design, not secrets.
- Release APKs are signed in CI with a release key held in GitHub Actions secrets. Each release publishes SHA-256 checksums and a build provenance attestation. Verify a download with:

  ```powershell
  gh attestation verify vehiwallet_apk_<version>.apk --repo pratham-v0827/Vehiwallet
  ```

- The release signing certificate's SHA-256 fingerprint is
  `91:FC:80:F9:64:0E:46:1F:BB:61:6D:A7:CE:ED:A4:2F:4E:1A:B8:A8:28:F0:44:64:1C:8E:D0:01:48:B2:1B:5D`.
  An APK signed with any other key is not an official build.
