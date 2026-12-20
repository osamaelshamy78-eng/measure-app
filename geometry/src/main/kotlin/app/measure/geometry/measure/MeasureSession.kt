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
import app.measure.geometry.aimAbove
import app.measure.geometry.heightOnWall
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
data class FrameInput(val tracking: Boolean, val hit: Hit?, val centerRay: Ray?, val corners: List<Vec3>,
    /** The floor, continued in every direction, and whether it was detected or only estimated. */
    val floor: Plane? = null,
    val floorSure: Boolean = false,
)

data class Preview(
    val livePoint: Vec3?,
    val liveLengthM: Double?,
    val snappedToCorner: Boolean,
    val closing: Boolean,
    val canPlace: Boolean,
    val hint: Hint?,
)

enum class Hint { MOVE_SLOWLY_TO_FIND_SURFACE, TRACKING_POOR, AIM_AT_FLOOR }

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

    /** For a wall: which of its two sizes each point after the first one gives. */
    private enum class Role { FOOT, WIDTH, HEIGHT }
    private val roles = mutableListOf<Role>()
    private var liveRole = Role.FOOT
    /** The aim that set the height, so the height can follow when the foot is corrected. */
    private var topRay: Ray? = null
    private var liveRay: Ray? = null

    val hasWidth: Boolean get() = Role.WIDTH in roles
    val hasHeight: Boolean get() = Role.HEIGHT in roles

    /** Which points are joined by a side. */
    val links: List<Pair<Int, Int>>
        get() = if (mode == Mode.WALL) {
            val width = roles.indexOf(Role.WIDTH)
            val height = roles.indexOf(Role.HEIGHT)
            listOfNotNull(
                (0 to width).takeIf { width > 0 },
                ((if (width in 1 until height) width else 0) to height).takeIf { height > 0 },
            )
        } else {
            (1 until _points.size).map { it - 1 to it } +
                if (closed && _points.size > 2) listOf(_points.lastIndex to 0) else emptyList()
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
    /** The surface direction at the last placed point, or null if it hangs in the air or sits on a known corner. */
    var lastPlacedNormal: Vec3? = null
        private set
    private var liveSolid = false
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

    /**
     * Rooms and walls start on the floor, which is far easier to see than a plain wall. A floor
     * found anywhere will do: it is continued to the spot under the crosshair.
     */
    private fun onFloor(hit: Hit?, input: FrameInput): Hit? {
        val floor = input.floor
        val ray = input.centerRay
        if (floor != null && ray != null) {
            rayPlane(ray, floor)?.takeIf { it.distanceTo(ray.origin) <= Thresholds.MAX_RANGE_M }
                ?.let { return Hit(it, floor, input.floorSure) }
        }
        if (hit == null || hit.plane.isVertical()) return null
        return hit.copy(plane = Plane(hit.point, Vec3.UP))
    }

    /** The wall's next point: the other foot on the floor, or the top, whichever the aim fits. */
    private fun wallAim(ray: Ray?): Vec3? {
        if (ray == null) return null
        val foot = _points.first()
        val other = roles.indexOf(Role.WIDTH).takeIf { it > 0 }?.let { _points[it] }
        if (other != null) {
            val height = heightOnWall(foot, other, ray)?.takeIf { it > Thresholds.MIN_UPRIGHT_M } ?: return null
            liveRole = Role.HEIGHT
            return other + Vec3.UP * height
        }
        if (!hasHeight) {
            val up = aimAbove(foot, ray)
            if (up != null && up.height > Thresholds.MIN_UPRIGHT_M && up.gap <= up.range * Thresholds.WALL_UPRIGHT_RATIO) {
                liveRole = Role.HEIGHT
                return up.point
            }
        }
        liveRole = Role.WIDTH
        return rayPlane(ray, Plane(foot, Vec3.UP))?.takeIf { it.distanceTo(ray.origin) <= Thresholds.MAX_RANGE_M }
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
        liveRay = input.centerRay
        val seen = hold(input)
        val lockedPlane = plane
        val hit = if (mode == Mode.LENGTH) seen else onFloor(seen, input)
        if (lockedPlane == null && mode != Mode.LENGTH && hit == null && seen != null) {
            return Preview(null, null, false, false, false, Hint.AIM_AT_FLOOR)
        }
        // Where the crosshair actually points: on the measuring surface, or, for a length, anywhere.
        val onPlane = lockedPlane?.let { pl -> input.centerRay?.let { rayPlane(it, pl) } }
            // A shallow aim, or a tilted guess of the surface, meets the plane metres away.
            ?.takeIf { p -> eye?.let { it.distanceTo(p) <= Thresholds.MAX_RANGE_M } ?: true }
            // With nothing seen under the crosshair, carry on along the surface of the last point,
            // unless it is a guess seen at a slant: there a small error becomes a large distance.
            ?.takeIf { p ->
                mode != Mode.LENGTH || hit != null || !estimated.last() || lockedPlane.normal == Vec3.UP ||
                    input.centerRay?.let { abs(it.dir.dot(lockedPlane.normal)) > 0.4 && it.origin.distanceTo(p) <= Thresholds.MAX_ESTIMATE_RANGE_M } == true
            }
        // Straight above or below the last point needs no surface: plain walls stay measurable.
        val upright = if (mode == Mode.LENGTH && lockedPlane != null && hit?.onSurface != true) {
            input.centerRay?.let { aimAbove(_points.last(), it) }?.takeIf {
                abs(it.height) > Thresholds.MIN_UPRIGHT_M && it.gap <= it.range * Thresholds.UPRIGHT_RATIO && it.range <= Thresholds.MAX_RANGE_M
            }
        } else null
        val offSurface: Boolean
        val aim: Vec3?
        if (lockedPlane == null) {
            liveRole = Role.FOOT
            aim = hit?.point
            offSurface = true
        } else if (mode == Mode.WALL) {
            aim = wallAim(input.centerRay)
            offSurface = false
        } else if (upright != null) {
            aim = upright.point
            offSurface = false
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
        // A point hanging above its foot has no surface of its own to be corrected to.
        val inAir = upright != null || (mode == Mode.WALL && liveRole == Role.HEIGHT)
        if (inAir) liveEstimated = false
        liveSolid = !inAir
        val free = offSurface || upright != null || mode == Mode.WALL
        var p: Vec3? = if (free || lockedPlane == null || last0 == null) aim else aim?.let { straighten(last0, it, lockedPlane) }
        p = p?.let(::steady)
        if (p != null) {
            val first = _points.firstOrNull()
            if (mode == Mode.ROOM && _points.size >= 3 && first != null && p.distanceTo(first) <= Thresholds.CLOSE_SNAP_M) {
                p = first
                closing = true
            } else if (upright == null && liveRole != Role.HEIGHT) {
                // Check the straightened point first, then the raw aim point.
                (nearestCorner(p!!, input.corners) ?: aim?.let { nearestCorner(it, input.corners) })
                    ?.let { p = it; snapped = true; liveEstimated = false; liveSolid = false }
            }
        }
        live = p

        val last = _points.lastOrNull()
        val rawLength = if (p != null && last != null) p.distanceTo(last) else null
        val shown = rawLength?.let { smoother.filter(it) }
        val canPlace = p != null && !complete && (rawLength == null || rawLength >= Thresholds.MIN_SEGMENT_M)
        // Between two points of a wall the screen already says where to aim next.
        val hint = if (p == null && !(mode == Mode.WALL && _points.isNotEmpty())) Hint.MOVE_SLOWLY_TO_FIND_SURFACE else null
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
        roles += liveRole
        if (liveRole == Role.HEIGHT) topRay = liveRay
        normals += surface.normal
        estimated += liveEstimated
        lastPlacedEstimateEye = if (liveEstimated) eye else null
        lastPlacedNormal = if (liveSolid) surface.normal else null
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
        // The height hangs on its foot: work it out again from where the foot is now.
        val top = roles.indexOf(Role.HEIGHT)
        val ray = topRay
        if (top > 0 && ray != null) {
            val width = roles.indexOf(Role.WIDTH)
            val foot = if (width in 1 until top) _points[width] else _points[0]
            val height = if (width in 1 until top) heightOnWall(_points[0], foot, ray) else aimAbove(foot, ray)?.height
            if (height != null && height > 0) _points[top] = foot + Vec3.UP * height
        }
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
        roles.removeAt(roles.lastIndex)
        recent.clear()
        smoother.reset()
    }

    fun result(): MeasureResult? {
        if (_points.size < 2) return null
        val sides = links.filter { mode == Mode.WALL || it.second > it.first }.map { (a, b) -> _points[a].distanceTo(_points[b]) }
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
