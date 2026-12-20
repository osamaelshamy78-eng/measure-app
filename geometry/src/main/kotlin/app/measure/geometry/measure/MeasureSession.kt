package app.measure.geometry.measure

import app.measure.geometry.LowPass
import app.measure.geometry.Plane
import app.measure.geometry.Ray
import app.measure.geometry.Thresholds
import app.measure.geometry.Vec3
import app.measure.geometry.isSelfIntersecting
import app.measure.geometry.isVertical
import app.measure.geometry.nearestCorner
import app.measure.geometry.polygonArea
import app.measure.geometry.rayPlane
import app.measure.geometry.rectangleArea
import app.measure.geometry.straighten

enum class Mode { LENGTH, ROOM, WALL }

/** A surface hit under the crosshair. */
data class Hit(
    val point: Vec3,
    val plane: Plane,
    /** False for a lone depth or feature point: its distance is an estimate, not a detected surface. */
    val onSurface: Boolean = true,
)

/** What one camera frame tells the session. */
data class FrameInput(val tracking: Boolean, val hit: Hit?, val centerRay: Ray?, val corners: List<Vec3>)

data class Preview(
    val livePoint: Vec3?,
    val liveLengthM: Double?,
    val snappedToCorner: Boolean,
    val closing: Boolean,
    val canPlace: Boolean,
    val hint: Hint?,
)

enum class Hint { MOVE_SLOWLY_TO_FIND_SURFACE, TRACKING_POOR, AIM_AT_WALL, AIM_AT_FLOOR }

enum class PlaceResult { ADDED, BLOCKED, TOO_CLOSE, CLOSED, COMPLETE }

enum class Warning { SELF_INTERSECTING }

data class MeasureResult(
    val mode: Mode,
    val segmentsM: List<Double>,
    val totalM: Double,
    val areaM2: Double?,
    val assumedRectangle: Boolean,
    val warning: Warning?,
)

/**
 * The measuring flow, independent of ARCore: a chain of straight sides, each locked to
 * one direction, snapping to detected corners, and (in a room) closing back on the start.
 */
class MeasureSession(val mode: Mode) {
    private val _points = mutableListOf<Vec3>()
    val points: List<Vec3> get() = _points

    private var plane: Plane? = null
    private val smoother = LowPass()
    private var closed = false
    /** A room whose outline has been closed back on its first corner. */
    val isClosed: Boolean get() = closed

    private var tracking = false
    private var live: Vec3? = null
    private var livePlane: Plane? = null
    private var closing = false

    private val complete: Boolean get() = closed || (mode == Mode.WALL && _points.size >= 3)

    /** Recent aim points while the crosshair rests on one spot (see [steady]). */
    private val recent = ArrayDeque<Vec3>()

    /** Consecutive frames in which the first point had only an estimated hit (see [roughReady]). */
    private var roughFrames = 0

    /**
     * Whether a first point without a detected surface can be trusted. A start placed at a wrong
     * depth looks right at first, then slides across the scene as the user walks, so wait for
     * ARCore to find a surface, and only then accept an estimate that has settled.
     */
    private fun roughReady(): Boolean =
        roughFrames >= Thresholds.ROUGH_WAIT_FRAMES &&
            recent.size == Thresholds.STEADY_FRAMES &&
            recent.all { it.distanceTo(recent.last()) <= Thresholds.ROUGH_SPREAD_M }

    /**
     * Averages the last few aim points while the crosshair stays within
     * [Thresholds.STEADY_RADIUS_M], so a twitch as the button is pressed does not move the point.
     * Moving further starts a new average.
     */
    private fun steady(p: Vec3): Vec3 {
        // Compare with every kept aim, not just the last: otherwise a slow sweep never resets
        // the average and the target trails behind the crosshair.
        recent.removeAll { p.distanceTo(it) > Thresholds.STEADY_RADIUS_M }
        recent.addLast(p)
        while (recent.size > Thresholds.STEADY_FRAMES) recent.removeFirst()
        var sum = Vec3.ZERO
        for (q in recent) sum += q
        return sum * (1.0 / recent.size)
    }

    fun onFrame(input: FrameInput): Preview {
        tracking = input.tracking
        closing = false
        live = null
        livePlane = null
        if (!input.tracking) {
            recent.clear()
            roughFrames = 0
            return Preview(null, null, false, false, false, Hint.TRACKING_POOR)
        }

        var snapped = false
        val lockedPlane = plane
        if (lockedPlane == null) {
            // The first point fixes the surface for the whole measurement: a wall must start on
            // the wall and a room on the floor, or every later point is projected onto the wrong one.
            val surface = input.hit?.plane
            val wrong = when {
                surface == null -> null
                mode == Mode.WALL && !surface.isVertical() -> Hint.AIM_AT_WALL
                mode == Mode.ROOM && surface.isVertical() -> Hint.AIM_AT_FLOOR
                else -> null
            }
            if (wrong != null) return Preview(null, null, false, false, false, wrong)
        }
        // Where the crosshair actually points, kept on the measuring surface.
        val aim: Vec3? = if (lockedPlane == null) {
            livePlane = input.hit?.plane
            input.hit?.point
        } else {
            input.centerRay?.let { rayPlane(it, lockedPlane) } ?: input.hit?.point
        }
        val last0 = _points.lastOrNull()
        var p: Vec3? = if (lockedPlane == null || last0 == null) aim else aim?.let { straighten(last0, it, lockedPlane) }
        p = p?.let(::steady)
        if (lockedPlane == null) {
            roughFrames = if (input.hit != null && !input.hit.onSurface) roughFrames + 1 else 0
            if (roughFrames > 0 && !roughReady()) {
                return Preview(null, null, false, false, false, Hint.MOVE_SLOWLY_TO_FIND_SURFACE)
            }
        }
        if (p != null) {
            val first = _points.firstOrNull()
            if (mode == Mode.ROOM && _points.size >= 3 && first != null && p.distanceTo(first) <= Thresholds.CLOSE_SNAP_M) {
                p = first
                closing = true
            } else {
                // Check the straightened point first, then the raw aim point.
                (nearestCorner(p!!, input.corners) ?: aim?.let { nearestCorner(it, input.corners) })
                    ?.let { p = it; snapped = true }
            }
        }
        live = p

        val last = _points.lastOrNull()
        val rawLength = if (p != null && last != null) p.distanceTo(last) else null
        val shown = rawLength?.let { smoother.filter(it) }
        val canPlace = p != null && !complete && (rawLength == null || rawLength >= Thresholds.MIN_SEGMENT_M)
        val hint = if (p == null) Hint.MOVE_SLOWLY_TO_FIND_SURFACE else null
        return Preview(p, shown, snapped, closing, canPlace, hint)
    }

    fun place(): PlaceResult {
        val p = live
        if (!tracking || p == null || complete) return PlaceResult.BLOCKED
        val last = _points.lastOrNull()
        if (last != null && p.distanceTo(last) < Thresholds.MIN_SEGMENT_M) return PlaceResult.TOO_CLOSE
        if (closing) {
            closed = true
            return PlaceResult.CLOSED
        }
        if (plane == null) plane = livePlane ?: return PlaceResult.BLOCKED
        _points += p
        recent.clear()
        smoother.reset()
        return if (mode == Mode.WALL && _points.size == 3) PlaceResult.COMPLETE else PlaceResult.ADDED
    }

    /**
     * Replaces the placed points with their latest tracked positions (ARCore anchors move as
     * its map is refined). Ignored, returning false, unless there is one position per point.
     */
    fun updatePoints(positions: List<Vec3>): Boolean {
        if (positions.size != _points.size || positions.isEmpty()) return false
        for (i in positions.indices) _points[i] = positions[i]
        // The measuring surface moves with its points, or the next point lands on the old one.
        plane = plane?.let { Plane(positions.first(), it.normal) }
        return true
    }

    fun undo() {
        if (closed) {
            closed = false
            return
        }
        if (_points.isEmpty()) return
        _points.removeAt(_points.lastIndex)
        recent.clear()
        smoother.reset()
        val last = _points.lastOrNull()
        if (last == null) plane = null
    }

    fun result(): MeasureResult? {
        if (_points.size < 2) return null
        val sides = _points.zipWithNext { a, b -> a.distanceTo(b) }
        return when (mode) {
            Mode.LENGTH -> MeasureResult(mode, sides, sides.sum(), null, false, null)
            Mode.WALL -> {
                if (_points.size < 3) return null
                MeasureResult(mode, sides, sides.sum(), sides[0] * sides[1], false, null)
            }
            Mode.ROOM -> when {
                _points.size == 2 -> MeasureResult(mode, sides, sides.sum(), null, false, null)
                _points.size == 3 && !closed ->
                    MeasureResult(mode, sides, sides.sum(), rectangleArea(_points[0], _points[1], _points[2]), true, null)
                else -> {
                    val all = sides + _points.last().distanceTo(_points.first())
                    val warning = if (isSelfIntersecting(_points, plane!!)) Warning.SELF_INTERSECTING else null
                    MeasureResult(mode, all, all.sum(), polygonArea(_points, plane!!), false, warning)
                }
            }
        }
    }
}
