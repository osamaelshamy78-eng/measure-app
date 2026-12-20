package app.measure.geometry

/** A corner on a drawing: metres, x to the right, y up. */
data class P2(val x: Double, val y: Double)

/**
 * The corners as seen from above (or facing the wall), turned so the first side is level.
 * Turning keeps left and right as they are; the drawing is never mirrored.
 */
fun outlineOf(points: List<Vec3>, plane: Plane): List<P2> {
    if (points.size < 2) return emptyList()
    val (u, v) = plane.basis()
    val flat = points.map { val q = plane.project(it) - points[0]; P2(q.dot(u), q.dot(v)) }
    val dx = flat[1].x - flat[0].x
    val dy = flat[1].y - flat[0].y
    val len = kotlin.math.hypot(dx, dy)
    if (len < 1e-9) return emptyList()
    val c = dx / len
    val s = dy / len
    return flat.map { P2((it.x - flat[0].x) * c + (it.y - flat[0].y) * s, (it.y - flat[0].y) * c - (it.x - flat[0].x) * s) }
}

fun rectangleOutline(width: Double, height: Double): List<P2> =
    listOf(P2(0.0, 0.0), P2(width, 0.0), P2(width, height), P2(0.0, height))

/** The floor plan of two measured sides taken as a rectangle, on the side the user turned to. */
fun assumedRectangleOutline(corners: List<P2>): List<P2> {
    val w = corners[1].x
    val side = kotlin.math.hypot(corners[2].x - corners[1].x, corners[2].y - corners[1].y)
    return rectangleOutline(w, if (corners[2].y < 0) -side else side)
}

fun List<P2>.sideLengths(): List<Double> =
    indices.map { i -> val a = this[i]; val b = this[(i + 1) % size]; kotlin.math.hypot(b.x - a.x, b.y - a.y) }
