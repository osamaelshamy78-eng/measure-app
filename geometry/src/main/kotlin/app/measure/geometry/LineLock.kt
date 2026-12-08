package app.measure.geometry

import kotlin.math.abs
import kotlin.math.cos

/**
 * Keeps one measured side straight. Points are projected onto [plane]; once the
 * user has moved [Thresholds.LOCK_DISTANCE_M] from [start] the direction locks and
 * every later point is projected onto that line, so hand shake cannot bend it.
 */
class LineLock(val start: Vec3, val plane: Plane) {
    var direction: Vec3? = null
        private set
    val isLocked: Boolean get() = direction != null

    fun update(target: Vec3): Vec3 {
        val p = plane.project(target)
        val d = p - plane.project(start)
        val dist = d.length()
        if (direction == null) {
            if (dist == 0.0) return start
            val snapped = snapToAxis(d.normalized(), plane)
            if (dist < Thresholds.LOCK_DISTANCE_M) return start + snapped * dist
            direction = snapped
        }
        val dir = direction!!
        val t = maxOf(0.0, (p - start).dot(dir))
        return start + dir * t
    }
}

/**
 * On a wall, snaps [dir] to exact vertical or horizontal when it is within [maxDeg].
 * On the floor there is no meaningful axis, so [dir] is returned unchanged.
 */
fun snapToAxis(dir: Vec3, plane: Plane, maxDeg: Double = Thresholds.AXIS_SNAP_DEG): Vec3 {
    if (!plane.isVertical()) return dir
    val horizontal = plane.normal.cross(Vec3.UP).normalized()
    val minCos = cos(Math.toRadians(maxDeg))
    for (axis in listOf(Vec3.UP, horizontal)) {
        val c = dir.dot(axis)
        if (abs(c) >= minCos) return if (c >= 0) axis else -axis
    }
    return dir
}
