package app.measure.geometry.measure

import app.measure.geometry.LowPass
import app.measure.geometry.P2
import app.measure.geometry.Plane
import app.measure.geometry.assumedRectangleOutline
import app.measure.geometry.outlineOf
import app.measure.geometry.rectangleOutline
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
import kotlin.math.abs

enum class Mode { LENGTH, ROOM, WALL }

/** A surface hit under the crosshair. */
data class Hit(
    val point: Vec3,
    val plane: Plane,
    /** False when the distance is an estimate (depth, a feature point), not a detected surface. */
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

enum class Warning {
    SELF_INTERSECTING,
    /** A point still rested on an estimated depth when the measurement was finished. */
    ESTIMATED,
}

data class MeasureResult(
    val mode: Mode,
    val segmentsM: List<Double>,
    val totalM: Double,
    val areaM2: Double?,
    val assumedRectangle: Boolean,
    val warning: Warning?,
    /** The shape as drawn on paper; empty for a plain length. */
    val outline: List<P2> = emptyList(),
)

/**
 * The measuring flow, independent of ARCore: a chain of straight sides, each locked to
 * one direction, snapping to detected corners, and (in a room) closing back on the start.
 */
class MeasureSession(val mode: Mode) {
    private val _points = mutableListOf<Vec3>()
    val points: List<Vec3> get() = _points

    /** The surface direction under each placed point. */
    private val normals = mutableListOf<Vec3>()

    /**
     * The surface the next point is expected on. A room or wall is one flat surface, set by its
     * first point; a length may go from any surface to any other, so it follows the last point.
     */
    private val plane: Plane?
        get() = when {
            _points.isEmpty() -> null
            mode == Mode.LENGTH -> Plane(_points.last(), normals.last())
            else -> Plane(_points.first(), normals.first())
        }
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

    /** Where the camera was, if the last placed point rests on an estimated depth; else null. */
    var lastPlacedEstimateEye: Vec3? = null
        private set
    private val estimated = mutableListOf<Boolean>()
    private var liveEstimated = false
    private var eye: Vec3? = null

    /** The last good aim, kept briefly while the surface under the crosshair flickers out. */
    private var held: Hit? = null
    private var heldDir: Vec3? = null
    private var heldFrames = 0

    private fun hold(input: FrameInput): Hit? {
        val dir = input.centerRay?.dir
        if (input.hit != null) {
            held = input.hit
            heldDir = dir
            heldFrames = 0
            return input.hit
        }
        heldFrames++
        val from = heldDir
        val still = dir != null && from != null && dir.dot(from) > 0.9994 // within 2 degrees
        if (heldFrames > Thresholds.HOLD_FRAMES || !still) held = null
        return held
    }

    /** An estimated normal may come out slanted: a room's floor is level and a wall is upright, so use that. */
    private fun fitToMode(hit: Hit, ray: Ray?): Hit {
        val slanted = !hit.onSurface && abs(hit.plane.normal.y) in 0.3..0.8
        return when {
            !slanted || mode == Mode.LENGTH -> hit
            mode == Mode.ROOM -> hit.copy(plane = Plane(hit.point, Vec3.UP))
            else -> {
                val n = ray?.let { Vec3(-it.dir.x, 0.0, -it.dir.z) } ?: return hit
                if (n.length() < 1e-6) hit else hit.copy(plane = Plane(hit.point, n))
            }
        }
    }

    /** Where a length's next point lands: on the current surface if the aim is about there, else on whatever is aimed at. */
    private fun freeAim(onPlane: Vec3?, hit: Hit?): Pair<Vec3?, Boolean> {
        if (hit == null || onPlane == null) return (onPlane ?: hit?.point) to (onPlane == null)
        val range = eye?.distanceTo(hit.point) ?: 0.0
        val same = hit.point.distanceTo(onPlane) <= maxOf(Thresholds.SAME_SURFACE_M, range * Thresholds.SAME_SURFACE_RATIO)
        return if (same) onPlane to false else hit.point to true
    }

    /**
     * Averages the last few aim points while the crosshair stays within
     * [Thresholds.STEADY_RADIUS_M], so a twitch as the button is pressed does not move the point.
     * Moving further starts a new average.
     */
    private fun steady(p: Vec3): Vec3 {
        // Compare with every kept aim, not just the last: otherwise a slow sweep never resets
        // the average and the target trails behind the crosshair.
        val range = eye?.distanceTo(p) ?: 0.0
        val radius = maxOf(Thresholds.STEADY_RADIUS_M, range * Thresholds.STEADY_RADIUS_RATIO)
        recent.removeAll { p.distanceTo(it) > radius }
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
            held = null
            return Preview(null, null, false, false, false, Hint.TRACKING_POOR)
        }

        var snapped = false
        eye = input.centerRay?.origin
        val hit = hold(input)?.let { fitToMode(it, input.centerRay) }
        val lockedPlane = plane
        if (lockedPlane == null) {
            // The first point fixes the surface for the whole measurement: a wall must start on
            // the wall and a room on the floor, or every later point is projected onto the wrong one.
            val surface = hit?.plane
            val wrong = when {
                surface == null -> null
                mode == Mode.WALL && !surface.isVertical() -> Hint.AIM_AT_WALL
                mode == Mode.ROOM && surface.isVertical() -> Hint.AIM_AT_FLOOR
                else -> null
            }
            if (wrong != null) return Preview(null, null, false, false, false, wrong)
        }
        // Where the crosshair actually points: on the measuring surface, or, for a length, anywhere.
        val onPlane = lockedPlane?.let { pl -> input.centerRay?.let { rayPlane(it, pl) } }
            // A shallow aim, or a tilted guess of the surface, meets the plane metres away.
            ?.takeIf { p -> eye?.let { it.distanceTo(p) <= Thresholds.MAX_RANGE_M } ?: true }
            ?.takeIf { mode != Mode.LENGTH || hit != null || !estimated.last() || lockedPlane.normal == Vec3.UP }
        val offSurface: Boolean
        val aim: Vec3?
        if (lockedPlane == null) {
            aim = hit?.point
            offSurface = true
        } else if (mode == Mode.LENGTH) {
            val (point, off) = freeAim(onPlane, hit)
            aim = point
            offSurface = off
        } else {
            aim = onPlane
            offSurface = false
        }
        livePlane = if (offSurface) hit?.plane else lockedPlane
        // A point on a surface that was itself estimated is just as uncertain.
        liveEstimated = if (offSurface) hit?.onSurface == false else if (mode == Mode.LENGTH) estimated.last() else estimated.first()
        val last0 = _points.lastOrNull()
        var p: Vec3? = if (offSurface || lockedPlane == null || last0 == null) aim else aim?.let { straighten(last0, it, lockedPlane) }
        p = p?.let(::steady)
        if (p != null) {
            val first = _points.firstOrNull()
            if (mode == Mode.ROOM && _points.size >= 3 && first != null && p.distanceTo(first) <= Thresholds.CLOSE_SNAP_M) {
                p = first
                closing = true
            } else {
                // Check the straightened point first, then the raw aim point.
                (nearestCorner(p!!, input.corners) ?: aim?.let { nearestCorner(it, input.corners) })
                    ?.let { p = it; snapped = true; liveEstimated = false }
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
        val surface = livePlane ?: return PlaceResult.BLOCKED
        _points += p
        normals += surface.normal
        estimated += liveEstimated
        lastPlacedEstimateEye = if (liveEstimated) eye else null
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
        return true
    }

    fun undo() {
        if (closed) {
            closed = false
            return
        }
        if (_points.isEmpty()) return
        _points.removeAt(_points.lastIndex)
        normals.removeAt(normals.lastIndex)
        estimated.removeAt(estimated.lastIndex)
        recent.clear()
        smoother.reset()
    }

    fun result(): MeasureResult? {
        if (_points.size < 2) return null
        val sides = _points.zipWithNext { a, b -> a.distanceTo(b) }
        return when (mode) {
            Mode.LENGTH -> MeasureResult(mode, sides, sides.sum(), null, false, null)
            Mode.WALL -> {
                if (_points.size < 3) return null
                MeasureResult(mode, sides, sides.sum(), sides[0] * sides[1], false, null, rectangleOutline(sides[0], sides[1]))
            }
            Mode.ROOM -> when {
                _points.size == 2 -> MeasureResult(mode, sides, sides.sum(), null, false, null)
                _points.size == 3 && !closed ->
                    MeasureResult(mode, sides, sides.sum(), rectangleArea(_points[0], _points[1], _points[2]), true, null,
                        assumedRectangleOutline(outlineOf(_points, plane!!)))
                else -> {
                    val all = sides + _points.last().distanceTo(_points.first())
                    val warning = if (isSelfIntersecting(_points, plane!!)) Warning.SELF_INTERSECTING else null
                    MeasureResult(mode, all, all.sum(), polygonArea(_points, plane!!), false, warning, outlineOf(_points, plane!!))
                }
            }
        }
    }
}
