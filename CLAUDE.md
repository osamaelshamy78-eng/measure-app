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
- No paid or cloud Google services, no network permission. Data stays on the device (Room).
- Every user-facing string goes in both `res/values` and `res/values-ar`.
- AR behaviour cannot be tested here (no device): keep logic in `:geometry`, keep `app/.../ar` thin.
