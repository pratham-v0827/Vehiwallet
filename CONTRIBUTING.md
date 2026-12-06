# Contributing to Vehiwallet

Thanks for helping. Vehiwallet has two separate clients on one Firebase backend: a plain JavaScript web app (`web_app/`) and a native Kotlin/Compose Android app (`mobile_android_app/android/nativeapp/`). Keep them separate: the Android app does not embed the web app.

## Getting set up

Follow **Quick start** in the [README](README.md). For changes that touch data access, use your own Firebase project (README → Self-hosting) rather than the shared one.

## Making a change

1. Open an issue first for anything larger than a small fix, so the approach can be agreed.
2. Branch from `main` (`feat/…`, `fix/…`, `docs/…`).
3. Keep commits small and use [Conventional Commits](https://www.conventionalcommits.org/) messages, e.g. `fix(web): keep station fields in sync`. Give the pull request a title in the same style: GitHub builds the release notes from merged pull request titles.
4. Run the checks for the areas you touched (README → Testing and quality checks).
5. Add a dated entry to [`update_log.md`](update_log.md) saying what changed and what you verified. Only claim checks you actually ran.
6. Open a pull request. CI must pass, and a maintainer reviews before merging.

## Ground rules

- **Data safety:** Firestore schema changes must be additive and backward compatible. Existing records can have missing or legacy fields; render them safely and never fabricate values.
- **Security:** never commit secrets (service-account keys, keystores, `local.properties`, `.env` files). Access control belongs in `firestore.rules`, with a test in `firestore_tests/`; client-side checks are not a security boundary.
- **Parity:** a user-facing change to one client should say whether the other client needs the same change.
- **Dependencies:** prefer what is already in the project. Dependabot proposes Gradle updates weekly, and npm and GitHub Actions updates monthly.

## Reporting bugs and security issues

Bugs: open a GitHub issue with steps to reproduce, the platform (web or Android version) and the app version. Security vulnerabilities: follow [`SECURITY.md`](SECURITY.md) instead of opening a public issue.

By contributing you agree that your contributions are licensed under the [MIT License](LICENSE).
