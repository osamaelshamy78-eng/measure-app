# Measure App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An Android ARCore app that measures lengths, room areas and wall areas with a line that stays straight. It also has a manual calculator and saves measurements locally under names the user chooses.

**Architecture:** There are two Gradle modules.
- `:geometry` is pure Kotlin/JVM. It holds all the maths and the measuring state machine, and it is unit-tested.
- `:app` is the Android app: Compose UI, Room, and ARCore.

ARCore supplies frames, plane hits, camera rays and detected planes. The `MeasureSession` state machine in `:geometry` turns them into points and results. The camera image is drawn with a minimal GL background renderer. Lines, points and labels are drawn in a Compose `Canvas` overlay by projecting 3D points to the screen, so no custom GL line shader is needed.

**Tech Stack:** Kotlin 2.x, Android Gradle Plugin 8.x (with the installed Gradle 8.14.3 as the wrapper), Jetpack Compose (BOM), Room (KSP), ARCore (`com.google.ar:core`), JUnit 4, Robolectric (Room DAO test).

**Spec:** `docs/superpowers/specs/2026-12-08-measure-app-design.md`

## Global Constraints

- Android only. `minSdk 24`, `compileSdk 35`, `targetSdk 35`. ARCore is **required**: the manifest has `<meta-data android:name="com.google.ar.core" android:value="required"/>` and `<uses-feature android:name="android.hardware.camera.ar" android:required="true"/>`.
- No paid or cloud Google services (no Cloud Anchors, Geospatial or Maps). No network permission.
- Everything is stored on the device (Room). No accounts and no server.
- `:geometry` must have **no Android imports**.
- Internal unit is metres and m². Lengths are shown to 0.01 m and areas to 0.01 m². Conversions happen only at display time.
- Strings live in `res/values` (English) and `res/values-ar` (Arabic). The layout must work in RTL.
- Thresholds are named constants in `Thresholds`:
  - `LOCK_DISTANCE_M = 0.20`
  - `AXIS_SNAP_DEG = 5.0`
  - `CORNER_SNAP_M = 0.08`
  - `CLOSE_SNAP_M = 0.10`
  - `SMOOTH_ALPHA = 0.25`
  - `MIN_SEGMENT_M = 0.01`
  - `CORNER_EXTENT_MARGIN_M = 0.30`
- Area units: `QIRAT = 175.035 m²` and `FEDDAN = 4200.83 m²`.
- Application id `app.measure.ar`, app name "Measure" / "مقاس".
- No publishing for now. The deliverable is a debug APK.
- Pin library versions to the newest stable versions found on `maven.google.com` / Maven Central when Task 1 runs, and record them in `gradle/libs.versions.toml`.

## Review Focus

1. **Tracking lost in the middle of a measurement.** Placing is blocked while tracking is poor, the hint is shown, and the points already placed survive and continue once tracking returns. (Task 4)
2. **A tap on, or within 1 cm of, the previous point.** It is ignored and does not create a zero-length side, and Finish with fewer than 2 points gives no result. (Task 4)
3. **Corners tapped out of order in a room, so the outline crosses itself.** The area is still a number, but the result carries a `SELF_INTERSECTING` warning instead of silently giving a wrong area. (Tasks 3 and 4)
4. **Saving with an empty or whitespace-only name.** The Save button is disabled. Duplicate names are allowed. (Task 6)
5. **An impossible triangle in the calculator (for example 1, 2, 10).** It shows an error, not NaN or 0. (Task 2)

---

## File Structure

```
settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml, gradlew*, gradle/wrapper/*
scripts/setup-android-sdk.sh             # installs SDK to ~/android-sdk, writes local.properties
CLAUDE.md, README.md, .gitignore
geometry/build.gradle.kts
geometry/src/main/kotlin/app/measure/geometry/
  Vec3.kt            # Vec3, Ray, Plane, projection, rayPlane, plane basis
  Thresholds.kt
  LineLock.kt        # direction lock + axis snap
  LowPass.kt
  Corners.kt         # intersect3, WallPlane, findCorners, nearestCorner
  Area.kt            # polygonArea, rectangleArea, isSelfIntersecting
  Projection.kt      # worldToScreen
  Units.kt           # LengthUnit, AreaUnit, formatting
  Calculator.kt      # rectArea, triangleArea
  measure/MeasureSession.kt  # Mode, FrameInput, Preview, PlaceResult, MeasureResult, Warning
geometry/src/test/kotlin/app/measure/geometry/...  # one test file per main file
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/java/app/measure/
  MainActivity.kt, MeasureApp.kt (NavHost)
  data/ MeasurementEntity.kt, MeasurementDao.kt, AppDatabase.kt, MeasurementRepository.kt, SegmentsCodec.kt
  settings/ UnitPrefs.kt
  ar/ ArSessionHolder.kt, BackgroundRenderer.kt, ArGlView.kt, ArFrameMapper.kt
  ui/ HomeScreen.kt, MeasureScreen.kt, MeasureOverlay.kt, ResultScreen.kt, SaveDialog.kt,
      SavedScreen.kt, CalculatorScreen.kt, SettingsScreen.kt, theme/Theme.kt
app/src/main/res/values/strings.xml, values-ar/strings.xml
app/src/test/java/app/measure/data/MeasurementDaoTest.kt, SegmentsCodecTest.kt
```

---

### Task 1: Project scaffold and Android SDK

**Files:** everything at the root, `geometry/build.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, `MainActivity.kt` (shows a "Measure" text), `scripts/setup-android-sdk.sh`, `CLAUDE.md`, `README.md`, `.gitignore`.

**Interfaces:**
- Produces: modules `:geometry` (kotlin-jvm, JUnit 4) and `:app` (depends on `project(":geometry")`). The commands `./gradlew test` and `./gradlew assembleDebug`.

- [ ] **Step 1:** Write `scripts/setup-android-sdk.sh`. It is idempotent and does five things:
  1. Downloads the command-line tools from `dl.google.com` into `$HOME/android-sdk`.
  2. Accepts the licences.
  3. Installs `platform-tools`, `platforms;android-35` and `build-tools;35.0.0`.
  4. Writes `local.properties` with `sdk.dir`.
  5. Exits 0 if everything is already present.
- [ ] **Step 2:** Run it. Expected: `local.properties` exists and `$HOME/android-sdk/platforms/android-35` exists.
- [ ] **Step 3:** Create the Gradle files, `libs.versions.toml` (versions pinned as described in Global Constraints) and the wrapper (`gradle wrapper --gradle-version 8.14.3`). Then create the manifest with the ARCore and camera entries, the `CAMERA` permission, and an empty Compose `MainActivity`. Add `.gitignore` entries for `local.properties`, `build/`, `.gradle/` and `*.apk`.
- [ ] **Step 4:** Add a trivial test `geometry/src/test/.../SmokeTest.kt` that asserts `1 + 1 == 2`. Run `./gradlew test assembleDebug`. Expected: BUILD SUCCESSFUL and `app/build/outputs/apk/debug/app-debug.apk` exists.
- [ ] **Step 5:** Write `CLAUDE.md` with the setup, test and build commands and the module rule ("`:geometry` has no Android imports"). Write a `README.md` in Arabic and English that says how to install the APK.
- [ ] **Step 6:** Commit: `chore: scaffold Android project with geometry module`.

### Task 2: Vector maths, line lock, smoothing, units, calculator

**Files:** `Vec3.kt`, `Thresholds.kt`, `LineLock.kt`, `LowPass.kt`, `Units.kt`, `Calculator.kt`, `Projection.kt`, plus a matching `*Test.kt` for each. Delete `SmokeTest.kt`.

**Interfaces (Produces):**
```kotlin
data class Vec3(val x: Double, val y: Double, val z: Double) {
  operator fun plus(o: Vec3): Vec3; operator fun minus(o: Vec3): Vec3; operator fun times(s: Double): Vec3
  fun dot(o: Vec3): Double; fun cross(o: Vec3): Vec3; fun length(): Double; fun normalized(): Vec3
  fun distanceTo(o: Vec3): Double
  companion object { val UP = Vec3(0.0, 1.0, 0.0) }
}
data class Ray(val origin: Vec3, val dir: Vec3)
data class Plane(val point: Vec3, val normal: Vec3)   // normal is normalized in init
fun Plane.project(p: Vec3): Vec3
fun Plane.isVertical(): Boolean                      // |normal·UP| < 0.3
fun rayPlane(ray: Ray, plane: Plane): Vec3?          // null if parallel (|dir·n| < 1e-6) or behind origin
object Thresholds { /* values from Global Constraints */ }
class LineLock(val start: Vec3, val plane: Plane) {
  val isLocked: Boolean; val direction: Vec3?
  fun update(target: Vec3): Vec3                    // constrained end point
}
fun snapToAxis(dir: Vec3, plane: Plane, maxDeg: Double = Thresholds.AXIS_SNAP_DEG): Vec3
class LowPass(private val alpha: Double = Thresholds.SMOOTH_ALPHA) { fun filter(v: Double): Double; fun reset() }
data class ScreenPoint(val x: Float, val y: Float, val visible: Boolean)
fun worldToScreen(p: Vec3, view: FloatArray, proj: FloatArray, width: Int, height: Int): ScreenPoint  // column-major 4x4 (GL)
enum class LengthUnit(val perMetre: Double) { MM(1000.0), CM(100.0), M(1.0), INCH(39.3700787), FT(3.2808399) }
enum class AreaUnit(val m2PerUnit: Double) { M2(1.0), CM2(0.0001), FT2(0.09290304), QIRAT(175.035), FEDDAN(4200.83) }
fun formatLength(m: Double, unit: LengthUnit): String   // M -> "1.23", CM -> "123", MM -> "1230", INCH/FT -> 2 decimals
fun formatArea(m2: Double, unit: AreaUnit): String      // 2 decimals (QIRAT/FEDDAN: 3 decimals)
fun rectArea(length: Double, width: Double): Double?    // null if either <= 0
fun triangleArea(a: Double, b: Double, c: Double): Double?  // Heron; null if any <= 0 or triangle inequality fails
```

**Line lock behaviour** (an algorithm the signature does not determine):
- `update(target)` first sets `p = plane.project(target)` and `d = p - start`.
- **Not locked yet:**
  - If `|d| < LOCK_DISTANCE_M`, return `start + snapToAxis(d.normalized(), plane) * |d|`. When `|d| == 0`, return `start`.
  - Otherwise lock `direction = snapToAxis(d.normalized(), plane)` and fall through.
- **Locked:** let `t = max(0, (p - start)·direction)` and return `start + direction * t`.
- **Axis snap** uses the in-plane axes:
  - On a vertical plane: `UP`, and the horizontal axis `normal × UP`.
  - On a horizontal plane: snapping is disabled, because there is no meaningful axis on the floor. Return `dir` unchanged.
  - If the angle between `dir` and an axis, or its opposite, is ≤ `maxDeg`, return that axis with `dir`'s sign.

- [ ] **Step 1: Write the failing tests.**
  - `VecTest`
    - `cross(X, Y) == Z`
    - `rayPlane` hits the floor at `(1,0,2)` for a ray from `(1,2,2)` pointing down
    - `rayPlane` returns null for a parallel ray
    - `rayPlane` returns null for a plane behind the ray
  - `LineLockTest`
    - **Shake test.** Start at `(0,0,0)` on the floor. Feeding `(0.3,0,0)` locks along X. Then `(1.0,0,0.05)` returns `(1.0,0,0)`, `(1.5,0,-0.08)` returns `(1.5,0,0)`, and `(1.2,0.04,0.03)` returns `(1.2,0,0)` (all within 1e-9).
    - **Backwards.** After locking, feeding `(-0.5,0,0)` returns `start`.
    - **Wall axis snap.** On the wall plane `z=0` (normal `(0,0,1)`), a direction 3° off vertical locks exactly onto `(0,1,0)`, and one 10° off stays at 10°.
  - `LowPassTest`
    - First value passes through unchanged.
    - A step from 1.0 to 2.0 with α=0.25 gives 1.25, then 1.4375.
    - `reset()` makes the next value pass through.
  - `UnitsTest`
    - `formatLength(1.234, M) == "1.23"` and `formatLength(1.234, CM) == "123"`
    - `formatArea(4200.83, FEDDAN) == "1.000"`
    - `formatArea(175.035*2, QIRAT) == "2.000"`
    - `formatArea(12.3456, M2) == "12.35"`
  - `CalculatorTest`
    - `triangleArea(3,4,5) == 6.0`
    - `triangleArea(1,2,10) == null`
    - `triangleArea(1,1,2) == null` (degenerate)
    - `rectArea(4.0, 3.5) == 14.0`
    - `rectArea(0.0, 3.0) == null`
  - `ProjectionTest`
    - With identity view and a simple perspective proj, the point `(0,0,-1)` maps to the screen centre and `visible == true`.
    - A point behind the camera gives `visible == false`.
- [ ] **Step 2:** `./gradlew :geometry:test`. Expected: compile failures and FAIL.
- [ ] **Step 3:** Implement the interfaces above.
- [ ] **Step 4:** `./gradlew :geometry:test`. Expected: PASS.
- [ ] **Step 5:** Commit: `feat(geometry): vectors, line lock, smoothing, units, calculator`.

### Task 3: Corners and area

**Files:** `Corners.kt`, `Area.kt`, `CornersTest.kt`, `AreaTest.kt`.

**Interfaces:**
- Consumes: `Vec3`, `Plane`, `Thresholds` (Task 2).
- Produces:
```kotlin
data class WallPlane(val plane: Plane, val center: Vec3, val halfWidth: Double)  // halfWidth = horizontal half-extent
fun intersect3(a: Plane, b: Plane, c: Plane): Vec3?        // null if |n1·(n2×n3)| < 1e-3
fun findCorners(floor: Plane, walls: List<WallPlane>): List<Vec3>
fun nearestCorner(p: Vec3, corners: List<Vec3>, maxDist: Double = Thresholds.CORNER_SNAP_M): Vec3?
fun polygonArea(points: List<Vec3>, plane: Plane): Double      // project to plane 2D basis, shoelace, abs
fun rectangleArea(a: Vec3, b: Vec3, c: Vec3): Double           // |ab| * |bc|
fun isSelfIntersecting(points: List<Vec3>, plane: Plane): Boolean  // closed polygon, any non-adjacent edges cross
```
- `findCorners` works like this:
  - For each pair of walls whose normals differ by more than 30°, take `intersect3(floor, w1, w2)`.
  - Keep a corner only if, for both walls, its horizontal distance from `center` along the wall's horizontal axis is ≤ `halfWidth + CORNER_EXTENT_MARGIN_M`.
  - Merge corners that are closer than 5 cm together.
- The plane's 2D basis is `u = any unit vector ⟂ normal`, `v = normal × u`.

- [ ] **Step 1: Write the failing tests.**
  - `intersect3` of the floor `y=0`, wall `x=0` and wall `z=0` gives `(0,0,0)`.
  - Parallel walls give null.
  - `findCorners` on a 4 × 3 m box (four walls, each with centre and halfWidth set) returns exactly the 4 floor corners.
  - Two walls that are far apart in space (centres 10 m apart, halfWidth 1) produce no corner.
  - `nearestCorner` returns a corner 5 cm away, and null for one 12 cm away.
  - `polygonArea`:
    - a 4 × 3 rectangle gives 12.0
    - an L-shape `(0,0),(4,0),(4,2),(2,2),(2,3),(0,3)` on the floor gives 10.0
    - a non-square quad `(0,0),(4,0),(4.1,3),(0,3)` gives 12.15
  - `rectangleArea((0,0,0),(4,0,0),(4,0,3))` gives 12.0.
  - `isSelfIntersecting` is true for the bow-tie `(0,0),(4,3),(4,0),(0,3)` and false for the L-shape.
- [ ] **Step 2:** `./gradlew :geometry:test`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew :geometry:test`. Expected: PASS.
- [ ] **Step 5:** Commit: `feat(geometry): corner detection and polygon area`.

### Task 4: MeasureSession state machine

**Files:** `measure/MeasureSession.kt`, `measure/MeasureSessionTest.kt`.

**Interfaces:**
- Consumes: everything in Tasks 2 and 3.
- Produces:
```kotlin
enum class Mode { LENGTH, ROOM, WALL }
data class Hit(val point: Vec3, val plane: Plane)
data class FrameInput(val tracking: Boolean, val hit: Hit?, val centerRay: Ray?, val corners: List<Vec3>)
data class Preview(val livePoint: Vec3?, val liveLengthM: Double?, val snappedToCorner: Boolean,
                   val closing: Boolean, val canPlace: Boolean, val hint: Hint?)
enum class Hint { MOVE_SLOWLY_TO_FIND_SURFACE, TRACKING_POOR }
enum class PlaceResult { ADDED, BLOCKED, TOO_CLOSE, CLOSED, COMPLETE }
enum class Warning { SELF_INTERSECTING }
data class MeasureResult(val mode: Mode, val segmentsM: List<Double>, val totalM: Double,
                         val areaM2: Double?, val assumedRectangle: Boolean, val warning: Warning?)
class MeasureSession(val mode: Mode) {
  val points: List<Vec3>
  fun onFrame(input: FrameInput): Preview
  fun place(): PlaceResult
  fun undo()
  fun result(): MeasureResult?
}
```

**Behaviour:**
- **The plane** is chosen from `hit.plane` when the first point is placed. ROOM always uses the hit's plane, which should be the floor. WALL and LENGTH use whatever plane was hit.
- **The live point** is worked out like this:
  1. Before the first point it is `hit?.point`.
  2. After that, take `rayPlane(centerRay, lockedPlane)` (falling back to `hit.point`) and pass it through the current segment's `LineLock`.
  3. If `nearestCorner(live, corners)` finds a corner, use it and set `snappedToCorner`. In ROOM mode with at least 3 points, a live point within `CLOSE_SNAP_M` of `points[0]` becomes `points[0]` and sets `closing`.
- **The live length** is the distance from the last point to the live point, passed through `LowPass`. Reset the filter whenever a new segment starts.
- **`canPlace`** requires `tracking`, a non-null live point, and (when it is not the first point) a live length ≥ `MIN_SEGMENT_M`. Otherwise `place()` returns `BLOCKED` when tracking is lost, or `TOO_CLOSE` when the point is too near.
- **`place()`** stores the **raw** live point, not the smoothed one, and starts a new `LineLock` from it.
  - WALL is `COMPLETE` once it has 3 points.
  - ROOM returns `CLOSED` when `closing`, and the shape is then closed: no extra point is stored and the edge back to `points[0]` counts as a segment.
- **`result()`** is null if there are fewer than 2 points.
  - **LENGTH:** segments, total, no area.
  - **WALL:** needs 3 points. Area = seg1 × seg2, `assumedRectangle = false`.
  - **ROOM:** with exactly 3 points and not closed, area = `rectangleArea` and `assumedRectangle = true`. When closed, area = `polygonArea`, `assumedRectangle = false`, and the warning `SELF_INTERSECTING` is set when `isSelfIntersecting`. With 4 or more points not yet closed, the shape is treated as closed implicitly and computed the same way.
- **`undo()`** removes the last point, reopens the shape if it was closed, and restores the previous segment's lock.

- [ ] **Step 1: Write the failing tests.** Use a helper that builds `FrameInput`s on the floor plane.
  - **Shake test, end to end.** Place at the origin, then send frames `(0.3,0,0.02)`, `(1.0,0,0.06)` and `(2.0,0.0,-0.05)` and place. The segment is 2.00 ± 1e-6.
  - **Tracking lost.** `tracking=false` gives `canPlace=false` and the `TRACKING_POOR` hint, `place()` returns `BLOCKED`, and the existing points are unchanged. Once tracking is back, placing works.
  - **Too close.** A second point 0.5 cm away returns `TOO_CLOSE`, and `result()` is null with only one point.
  - **Corner snap.** With a corner at `(4,0,0)` and a live point at `(3.95,0,0)`, `snappedToCorner` is set and the placed point equals `(4,0,0)`.
  - **ROOM, rectangle assumption.** Points `(0,0,0)`, `(4,0,0)`, `(4,0,3)` give area 12.0 and `assumedRectangle=true`.
  - **ROOM, closed L-shape.** Placing the 6 L-shape points and then going back near the origin returns `CLOSED`, with area 10.0 and `assumedRectangle=false`.
  - **ROOM, bow-tie.** The closed shape gives `warning == SELF_INTERSECTING`.
  - **WALL.** On a vertical plane, points `(0,0,0)`, `(3.2,0,0)`, `(3.2,2.8,0)` give area 8.96, and the third `place()` returns `COMPLETE`.
  - **Undo.** After undoing a closed ROOM, the shape is no longer closed and the result is that of the remaining points.
- [ ] **Step 2:** `./gradlew :geometry:test`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew :geometry:test`. Expected: PASS.
- [ ] **Step 5:** Commit: `feat(geometry): measuring state machine`.

### Task 5: Local storage and unit preference

**Files:** `data/*`, `settings/UnitPrefs.kt`, `app/src/test/java/app/measure/data/MeasurementDaoTest.kt`, `SegmentsCodecTest.kt`. Add Room, KSP and Robolectric to the version catalog.

**Interfaces (Produces):**
```kotlin
@Entity(tableName = "measurements") data class MeasurementEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val type: String, // Mode.name or "CALC_RECT"/"CALC_TRIANGLE"
  val segmentsJson: String, val totalM: Double, val areaM2: Double?, val assumedRectangle: Boolean, val createdAt: Long)
@Dao interface MeasurementDao {
  @Query("SELECT * FROM measurements ORDER BY createdAt DESC") fun observeAll(): Flow<List<MeasurementEntity>>
  @Query("SELECT * FROM measurements WHERE id = :id") suspend fun get(id: Long): MeasurementEntity?
  @Insert suspend fun insert(e: MeasurementEntity): Long
  @Query("UPDATE measurements SET name = :name WHERE id = :id") suspend fun rename(id: Long, name: String)
  @Query("DELETE FROM measurements WHERE id = :id") suspend fun delete(id: Long)
}
object SegmentsCodec { fun encode(segments: List<Double>): String; fun decode(json: String): List<Double> }  // org.json-free: "[1.0,2.5]" via joinToString/split
class MeasurementRepository(dao: MeasurementDao) { fun observeAll(); suspend fun save(name: String, result: MeasureResult): Long /* trims name, throws IllegalArgumentException if blank */; suspend fun saveCalc(...); suspend fun rename(id, name); suspend fun delete(id) }
class UnitPrefs(context: Context) { var lengthUnit: LengthUnit; var areaUnit: AreaUnit }  // SharedPreferences, defaults M / M2
```
- Builder's call (deviation from spec 5.4): values are **always stored in metres**, with no stored unit column, and are shown in the current preference unit. This avoids showing a mix of units.

- [ ] **Step 1: Write the failing tests.**
  - `SegmentsCodec` round-trips `[1.0, 2.5, 0.01]` and also the empty list.
  - DAO with in-memory Room under Robolectric:
    - insert two rows; `observeAll().first()` returns newest first
    - `rename` changes the name
    - `delete` removes the row
  - Repository: `save("   ", r)` throws, and `save("  دولاب  ", r)` stores `"دولاب"`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew :app:testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit: `feat(app): local measurement storage and unit preference`.

### Task 6: Screens without AR (home, calculator, result, save, saved list, settings)

**Files:** `MeasureApp.kt` (NavHost routes `home`, `measure/{mode}`, `result`, `saved`, `saved/{id}`, `calculator`, `settings`), `ui/HomeScreen.kt`, `CalculatorScreen.kt`, `ResultScreen.kt`, `SaveDialog.kt`, `SavedScreen.kt`, `SettingsScreen.kt`, `theme/Theme.kt`, `values/strings.xml`, `values-ar/strings.xml`.

**Interfaces:**
- Consumes: `MeasureResult`, `formatLength`/`formatArea`, `rectArea`/`triangleArea`, `MeasurementRepository`, `UnitPrefs`.
- Produces:
  - `ResultScreen(result: MeasureResult, onSave: (String) -> Unit, onDiscard: () -> Unit)`. The current result is passed through a shared `ResultHolder` singleton (an in-memory `var current: MeasureResult?`).
  - `SaveDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit)`. Confirm is enabled only when `name.isNotBlank()`.

**Behaviour (from spec 5.1, 5.4 to 5.7):**
- The home screen has four large buttons in this order: Length, Room area, Wall area, Calculator. The Saved and Settings icons sit in the top bar.
- The result screen lists every side, then the total, then the area.
  - If `assumedRectangle`, it shows the note `result_assumed_rectangle`.
  - If there is a warning, it shows `result_warning_self_intersecting`.
- When the result screen opens, it asks right away "Save this measurement?" (`save_prompt`):
  - **No:** discard, clear `ResultHolder`, and go back home.
  - **Yes:** open `SaveDialog`. After saving, go to the saved list.
- The calculator has tabs for rectangle and triangle. The inputs use the current length unit. An invalid input shows `calc_invalid_triangle` or `calc_invalid_input`. Results can be saved through the same dialog.
- The saved list shows newest first, with name, type label, main value and date. Tapping a row opens the details, which offer rename (the same dialog) and delete (with confirmation).
- Settings has a length-unit picker and an area-unit picker.
- Arabic strings (`values-ar`) include at least:
  - `app_name` مقاس
  - `home_length` قياس طول
  - `home_room` مساحة أوضة / أرض
  - `home_wall` مساحة حيطة
  - `home_calculator` الحاسبة
  - `save_prompt` تحب تحفظ القياس ده؟
  - `save_name_hint` اسم القياس
  - `result_assumed_rectangle` المساحة محسوبة على إن الشكل مستطيل
  - `continue_corners` كمّل باقي الأركان لدقة أعلى
  - `result_warning_self_intersecting` الأركان متحددة بترتيب غلط، الشكل بيقطع نفسه
  - `hint_find_surface` حرّك الموبايل ببطء عشان يلاقي السطح
  - `hint_tracking_poor` الرؤية مش واضحة: حرّك ببطء، زوّد الإضاءة، ووجّه على سطح فيه تفاصيل
  - `calc_invalid_triangle` الأضلاع دي ما تعملش مثلث

- [ ] **Step 1:** Write a Compose UI test, or a Robolectric test, for `SaveDialog`. With the name "   ", Confirm is disabled. With "دولاب", it is enabled and `onConfirm("دولاب")` is called. If Compose UI testing under Robolectric is impractical, test a pure `fun isValidName(s: String): Boolean` instead, used by the dialog.
- [ ] **Step 2:** Run it. Expected: FAIL.
- [ ] **Step 3:** Implement the screens and strings.
- [ ] **Step 4:** `./gradlew test assembleDebug`. Expected: PASS and the APK builds.
- [ ] **Step 5:** Commit: `feat(app): home, calculator, result, save and saved screens`.

### Task 7: AR measuring screen

**Files:** `ar/ArSessionHolder.kt`, `ar/BackgroundRenderer.kt`, `ar/ArGlView.kt`, `ar/ArFrameMapper.kt`, `ui/MeasureScreen.kt`, `ui/MeasureOverlay.kt`.

**Interfaces:**
- Consumes: `MeasureSession`, `FrameInput`, `Preview`, `Hit`, `WallPlane`, `findCorners`, `worldToScreen`, `ResultHolder`.
- Produces: `MeasureScreen(mode: Mode, onDone: () -> Unit)`.

**Behaviour:**
- **Camera permission and ARCore install.** Request `CAMERA`, then call `ArCoreApk.getInstance().requestInstall(activity, true)`. If ARCore is unsupported, show a message screen.
- **Session config:**
  - `PlaneFindingMode.HORIZONTAL_AND_VERTICAL`
  - `UpdateMode.LATEST_CAMERA_IMAGE`
  - `FocusMode.AUTO`
  - `DepthMode.AUTOMATIC` when `isDepthModeSupported`, otherwise `DISABLED`
- **`ArGlView`** is a `GLSurfaceView` wrapped in `AndroidView`. Its renderer calls `session.update()` and draws the camera background with `BackgroundRenderer`, a port of Google's ARCore sample background renderer under Apache-2.0 (keep the licence header). It hands every frame to `ArFrameMapper`.
- **`ArFrameMapper.map(frame): FrameInput`** fills the fields like this:
  - `tracking = frame.camera.trackingState == TRACKING`
  - `hit` is the first `frame.hitTest(cx, cy)` result. Prefer a `Plane` hit with `isPoseInPolygon`, then a `DepthPoint`. A depth point uses the closest tracked plane's orientation, or a plane facing the camera.
  - `centerRay` is the camera pose origin plus the forward direction through the screen centre.
  - `corners = findCorners(lowestHorizontalUpwardPlane, verticalPlanes.map { WallPlane(...) })`
  - It also returns the view and projection matrices for the overlay.
- **Main thread hand-off.** The mapper runs on the GL thread and posts `(FrameInput, matrices)` to the main thread through a `MutableStateFlow`. `MeasureSession.onFrame` runs on the main thread.
- **`MeasureOverlay`** is a Compose `Canvas` on top of the camera view. It draws:
  - the crosshair at the centre
  - the placed points as dots and the segments as lines, projected with `worldToScreen`
  - the live segment as a dashed line, with its label (`formatLength` of the live length in the preference unit) at the midpoint
  - corner-snap highlighted with a ring, plus a `HapticFeedback` tick on entering a snap
  - the hint text when `preview.hint != null`
- **Bottom controls:** Undo, Add point (enabled when `canPlace`), and Finish.
  - In ROOM mode, once 3 points are placed, a banner shows the assumed-rectangle area and the `continue_corners` button. The user can keep adding points or press Finish.
  - In WALL mode, the result opens on its own after `COMPLETE`.
  - Finish puts `result()` into `ResultHolder` and navigates to `result`.
- **Lifecycle:** pause and resume the session with the screen's lifecycle, and close it on dispose.

- [ ] **Step 1:** Implement it. No unit tests are possible without a device. The geometry is already covered by Tasks 2 to 4.
- [ ] **Step 2:** `./gradlew test assembleDebug`. Expected: PASS and the APK builds with no lint errors in `ar/`.
- [ ] **Step 3:** Write `docs/device-test-checklist.md` (Arabic). It covers measuring a known 1 m object, a wall, a rectangular room, an L-shaped room, a white wall with manual corners, the save and discard flow, and losing tracking by covering the camera.
- [ ] **Step 4:** Commit: `feat(app): AR measuring screen`.

### Task 8: Deliver the APK

- [ ] **Step 1:** `./gradlew clean test assembleDebug`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 2:** Copy the APK to `/home/user/measure-app/dist/measure-debug.apk` (gitignored) and send it to the owner together with the device checklist.
- [ ] **Step 3:** Push the branch and open a PR.
