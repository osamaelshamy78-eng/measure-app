# Measure app: agent notes

Android ARCore measuring app (Arabic first). Spec: `docs/superpowers/specs/2026-12-08-measure-app-design.md`. Plan: `docs/superpowers/plans/2026-12-08-measure-app.md`.

- SDK: `./scripts/setup-android-sdk.sh` (installs to `~/android-sdk`, writes `local.properties`; safe to re-run)
- Test: `./gradlew test` (`:geometry` JVM tests + `:app` Robolectric tests)
- Build APK: `./gradlew assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk`
- Repositories: Google's Maven Central mirror is listed before `mavenCentral()` because repo.maven.apache.org returns 429 through the session proxy.

## Rules
- `:geometry` is pure Kotlin: no Android imports. All maths and the measuring state machine live there, with tests.
- Internal units are metres / m²; convert only for display (`Units.kt`).
- Thresholds are constants in `Thresholds.kt`; tune them there.
- No paid or cloud Google services. Data stays on the device (Room). INTERNET is used only to check and download updates from GitHub Releases (`update/`).
- Every user-facing string goes in both `res/values` and `res/values-ar`.
- Arabic in the app is always formal Modern Standard Arabic (فصحى), never dialect (owner's rule).
- AR behaviour cannot be tested here (no device): keep logic in `:geometry`, keep `app/.../ar` thin.

## Releases and updates
- `.github/workflows/release.yml` runs on every push: tests, builds a release APK signed with the key from the `KEYSTORE_BASE64` / `KEYSTORE_PASSWORD` secrets (alias `measure`), and publishes it as release `v<versionCode>` (`versionCode` = run number + 100).
- The app reads `releases/latest` on launch and offers a newer version (`update/Updater.kt`, `ui/UpdatePrompt.kt`).
- The signing key never goes in the repo. Losing it means every user must uninstall once to move to a new key.
- `.github/workflows/check.yml` tests and builds `dev/**` branches without publishing, and force-pushes pictures of every non-camera screen to the `dev-screens` branch (`ScreensTest`). Look at them after any UI change.

## What is where
- `geometry/Materials.kt`: paint, tiles, wallpaper, skirting. `Outline.kt`: floor plans. `Level.kt`: spirit level.
- `share/`: plan drawing (`PlanPainter`, used on screen and in the PDF), photo labels, `ReportPdf`, Android share sheet.
- `geometry/PatchDepth.kt` + `ar/SpotFinder.kt`: a point's real distance from several views. `geometry/Sheet.kt` + `share/Panorama.kt`: one picture of the whole measurement, joined from shots taken between the points.
- Database version 2. Any schema change needs a migration and a case in `MigrationTest`: saved measurements must survive updates.
- Digits are always Western: pass numbers to strings as text (`%1$s`), never `%d`.
