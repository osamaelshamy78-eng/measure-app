package app.measure.geometry

import kotlin.math.abs
import kotlin.math.cos

/**
 * The end of the side from [start] to where the user aims ([target]), kept on [plane].
 * The side is a straight line between the two, so it always goes exactly where the
 * crosshair points; on a wall it snaps to true vertical/horizontal when within [maxDeg].
 */
fun straighten(start: Vec3, target: Vec3, plane: Plane, maxDeg: Double = Thresholds.AXIS_SNAP_DEG): Vec3 {
    val d = plane.project(target) - plane.project(start)
    val dist = d.length()
    if (dist == 0.0) return start
    return start + snapToAxis(d * (1.0 / dist), plane, maxDeg) * dist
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
