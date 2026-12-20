# Measure App: Design

Date: 2026-12-08
Status: draft, waiting for owner approval

## 1. Intent

An Android app that measures real things with the phone camera: the width and height of a wall, the floor area of a room, a wardrobe, a bed, a small plot of land. It is for anyone who needs a measurement. It is not meant for large farmland.

The owner has used camera-measuring apps before and found them hard to use and inaccurate. The line jumped up and down as the hand moved. **The main reason this app exists is a measuring line that stays straight and steady.** The goal is the best accuracy practical on a phone. Perfect accuracy is not the goal, but the results must be good enough to trust for furniture and rooms.

## 2. Goals, non-goals, anti-goals

**Goals**
- Camera measuring on ARCore with a line that stays straight however much the hand shakes.
- A chain of measured sides from corner to corner. Each side stops at a corner on its own, or the user taps the corner.
- Room or floor area from those corners, which stays correct when the angles are not exactly 90°.
- Wall area from two lines: width × height.
- A manual calculator: the user types the measurements, and the app gives the area and converts between units.
- After each result the app asks "Save it?". On yes, the user types a name of their choice and the measurement is saved. On no, nothing is kept.
- A list of saved measurements: open, rename, delete.
- Arabic first (RTL) and English.

**Non-goals (version 1)**
- iPhone.
- Farmland or GPS measuring, and agricultural units beyond what the calculator converts (qirat and feddan are fine there).
- Cloud sync, accounts or a server. Everything stays on the phone.
- Publishing to Google Play. For now the owner installs a debug APK directly. The owner already has a developer account for later.
- Sharing a photo with the dimensions drawn on it. Possible later.
- 3D volume of furniture. Length, width and height are measured separately as plain lines.

**Anti-goals (a failure even if the app works)**
- A measurement line or number that jumps around while the user holds the phone.
- Showing a number with more confidence than it deserves. Results show about 1 cm precision, and the app warns when tracking is poor.
- Any paid Google service (Cloud Anchors, Geospatial, Maps API). The app must cost nothing to run.

## 3. Constraints

- Android only, on ARCore-supported phones. The app is listed as AR Required.
- No ongoing costs. ARCore runs on the device and is free.
- Typical accuracy on a good phone: about 1–3 cm error over a few metres. The Depth API is used where the phone supports it.
- The builder's environment has no device. AR behaviour has to be checked on the owner's phone. All geometry is pure Kotlin and unit-tested on the JVM.

## 4. Approaches considered

| Approach | Trade-off | Decision |
|---|---|---|
| **A. Native Kotlin with ARCore directly** | Full control over plane data, hit-tests, depth, snapping and smoothing. The best accuracy available on Android. iPhone would need a separate build later. | **Chosen**, because accuracy is the main goal |
| B. Expo / React Native with an AR library (Viro and similar) | Same stack as the owner's other app, and possibly iPhone too. Only shallow control over AR, so the line-lock, corner snap and smoothing would be hard or impossible. That is exactly the weakness of the apps the owner disliked. | Rejected |
| C. Unity with AR Foundation | Cross-platform and powerful, but heavy for this app, with a large APK. Hard to build and verify from this environment. | Rejected |

## 5. Decided behaviour

### 5.1 Home screen
Three entries: **Length**, **Area**, **Calculator**, plus **Saved**.

### 5.2 Length and chained measuring (the core flow)
1. A crosshair sits in the middle of the screen. The app waits until ARCore finds a plane (floor or wall) and says "Move the phone slowly to detect the surface".
2. The user taps to drop the **first point**, for example at the bottom corner of a wall. The point is anchored on the detected **surface**, not in the air.
3. As the user moves along, the end point is **where the crosshair's ray meets the surface of the first point**. The side is the straight line from the last point to that end, so it always goes exactly where the user points. Raising or tilting the phone does not lift the end off the surface. A live counter shows the length, for example 1.50 m, in a large label just above the crosshair, so it stays on screen even when the start point is behind the user.
   *Changed 2026-12-08 after the owner's first device test:* the original design locked the direction after the first 20 cm. On the phone, that lock caught the direction while the user was still turning, so the reading went up and down or showed 0.00 m. The lock was removed.
   *Changed 2026-12-09 at the owner's request:* nothing is measured while the user walks to the next point. Only a target marker shows where the point will land. When the user taps, the point is the average of the last few aim points (up to 10 frames within 5 cm), so a twitch on the button does not move it. The side and its length appear once both ends are placed, in a large reading at the top of the screen.
   *Changed 2026-12-09:* each placed point is an ARCore anchor, so it follows ARCore's map corrections as the user moves, and lengths use the anchors' current positions. Points and sides are drawn in GL in the same frame as the camera image, so they do not trail the camera. Labels stay in the Compose overlay.
   *Changed 2026-12-20 at the owner's request:* the user never waits for a detected surface. A point can be placed before that on believable depth, or where many feature points agree on one level (a lone reading once showed 0.5 m as 11 m); it is shown as approximate (≈) and slides along its line of sight onto the real surface once ARCore finds it. In Length, each point may be on a different surface (floor to table top); Room and Wall stay on one.
   *Changed 2026-12-20 after the owner's video:* points slid because their distance was wrong, not because tracking was shaky. `PatchDepth` remembers the spot's appearance and finds the distance at which views from several places agree; this overrides guesses and detected planes. After the second end of a length the screen shows a frozen picture, so nothing moves; "Add a side" returns to the camera.
4. **Smoothing:** the displayed length passes through a low-pass filter, so it does not flicker.
5. **Axis snap:** on a wall, a side within about 5° of horizontal or vertical snaps to it exactly.
6. **Corner stop:**
   - *Automatic:* where two detected wall planes meet the floor plane, their intersection gives a corner point. When the locked line comes within about 8 cm of a corner, it snaps there and stops with a short vibration.
   - *Manual:* the user taps to set the corner. Auto-snap only helps; it is never required, because white walls and dim light often go undetected.
7. When a side ends, its length is shown and a **new side starts automatically from that corner**, with the counter back at 0. Its direction locks the same way.
8. The user can **Undo** the last point and **Finish**.

### 5.3 Area
- **Room or floor (corners):** the chained flow above, on the floor at the base of the walls. The app stores each corner's **3D position**, not only the side lengths.
  - After **two sides** (three corners) the app shows the area right away, **assuming a rectangle**, and labels it as such.
  - A **"Continue the remaining corners for more accuracy"** button lets the user carry on. When the user closes the shape back near the first corner (it snaps when within about 10 cm) or presses Finish, the area is the true polygon area of the corners projected onto the floor plane (shoelace formula). This stays correct for L-shaped rooms and corners that are not 90°.
- **Wall:** two lines, width then height, and area = width × height.
  *Changed 2026-12-20 after the owner's video:* plain walls are not detected reliably, so nothing is measured against the wall itself. Both bottom corners are placed on the floor plane (continued past its detected edge), and the height is where the aim passes the upright line or plane above them. Width and height can be taken in either order.

### 5.4 Result and saving
- The result screen shows each side's length, the total perimeter where relevant, and the area.
- A dialog asks **"Save this measurement?"**
  - **Yes:** the user types a name of their choice (required, not empty) and the measurement is saved with its type, sides, area, unit and date.
  - **No:** the measurement is discarded and nothing is kept.

### 5.5 Saved list
- Newest first. Each item shows its name, type, main value and date.
- Tap to open the details. Rename and delete are available.
- Stored locally with Room (SQLite).

### 5.6 Calculator
- Shapes: rectangle (length × width), triangle (three sides, Heron's formula), and a free polygon entered as consecutive sides of a rectangle-like shape. *Builder's call: version 1 ships rectangle and triangle; polygon by sides is ambiguous without angles, so it is left out.*
- Unit conversion. Length: mm, cm, m, inch, ft. Area: m², cm², ft², qirat (175.035 m²), feddan (4200.83 m²).
- The result can be saved the same way (5.4).

### 5.7 Units and display
- Metric by default. The unit can be changed in settings.
- Lengths are shown to 0.01 m (1 cm) and areas to 0.01 m².

### 5.8 Accuracy safeguards
- ARCore depth mode is on when the phone supports it.
- Tracking quality is watched (TrackingState and TrackingFailureReason). When it is poor, adding points is blocked and a hint is shown: move slowly, more light, aim at texture.
- Hit-tests only accept results on tracked planes, or depth points as a fallback.

## 6. Architecture

- Kotlin, Jetpack Compose UI, a single activity.
- AR rendering: ARCore with a light OpenGL ES renderer (camera background plus lines and points), based on Google's ARCore samples. No Sceneform, which is deprecated.
- Modules:
  - `geometry`: pure Kotlin with no Android imports. Vector math, line-lock projection, axis snap, the smoothing filter, plane-plane-plane corner intersection, polygon area, the rectangle assumption and unit conversion. **Fully unit-tested.**
  - `ar`: session setup, hit-testing, the corner detector and the measurement state machine (Idle, then Placing, then Locked, then Snapped and so on).
  - `data`: Room database, entity `Measurement(id, name, type, segmentsJson, areaM2, perimeterM, unit, createdAt)`.
  - `ui`: screens for home, measure, result, saved, calculator and settings.
- minSdk 24, with the ARCore "required" manifest entries.
- Strings in `values` (English) and `values-ar` (Arabic, the default locale for the owner).

## 7. Testing

- JVM unit tests for everything in `geometry` and for the measurement state machine, with fake hit results.
- Room DAO tests (Robolectric, or instrumentation where feasible).
- `./gradlew assembleDebug test` must pass in CI or locally.
- Manual device checklist for the owner: a known 1 m object, a wall, a rectangular room, an L-shaped room, a white wall with manual corners, and the save/discard flow.

## 8. Left to the builder

- Exact thresholds (5° axis snap, 8 cm corner snap, 10 cm close snap, the filter constant). These start as named constants and are tuned after the owner's device test.
- Visual styling, icon and colours.
- Whether a debug APK is attached to a GitHub release so the owner can install it.
