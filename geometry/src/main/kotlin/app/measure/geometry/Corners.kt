package app.measure.geometry

import kotlin.math.abs
import kotlin.math.cos

/** A detected wall: its plane, the centre of its detected area and its horizontal half-width. */
data class WallPlane(val plane: Plane, val center: Vec3, val halfWidth: Double)

/** The single point shared by three planes, or null when two of them are (nearly) parallel. */
fun intersect3(a: Plane, b: Plane, c: Plane): Vec3? {
    val n1 = a.normal; val n2 = b.normal; val n3 = c.normal
    val det = n1.dot(n2.cross(n3))
    if (abs(det) < 1e-3) return null
    val d1 = n1.dot(a.point); val d2 = n2.dot(b.point); val d3 = n3.dot(c.point)
    return (n2.cross(n3) * d1 + n3.cross(n1) * d2 + n1.cross(n2) * d3) * (1.0 / det)
}

/** Floor corners where two detected walls meet the floor, close to where both walls were seen. */
fun findCorners(floor: Plane, walls: List<WallPlane>): List<Vec3> {
    val maxCos = cos(Math.toRadians(30.0))
    val found = mutableListOf<Vec3>()
    for (i in walls.indices) for (j in i + 1 until walls.size) {
        val w1 = walls[i]; val w2 = walls[j]
        if (abs(w1.plane.normal.dot(w2.plane.normal)) > maxCos) continue
        val c = intersect3(floor, w1.plane, w2.plane) ?: continue
        if (!w1.reaches(c) || !w2.reaches(c)) continue
        if (found.none { it.distanceTo(c) < 0.05 }) found += c
    }
    return found
}

private fun WallPlane.reaches(p: Vec3): Boolean {
    val n = plane.normal
    val flat = Vec3(n.x, 0.0, n.z)
    if (flat.length() < 1e-6) return false
    val along = flat.normalized().cross(Vec3.UP).normalized()
    return abs((p - center).dot(along)) <= halfWidth + Thresholds.CORNER_EXTENT_MARGIN_M
}

fun nearestCorner(p: Vec3, corners: List<Vec3>, maxDist: Double = Thresholds.CORNER_SNAP_M): Vec3? =
    corners.filter { it.distanceTo(p) <= maxDist }.minByOrNull { it.distanceTo(p) }
