package app.measure.geometry

import kotlin.math.abs

/** Area of the closed polygon [points] after projecting them onto [plane] (shoelace formula). */
fun polygonArea(points: List<Vec3>, plane: Plane): Double {
    val p = to2d(points, plane)
    var sum = 0.0
    for (i in p.indices) {
        val (x1, y1) = p[i]
        val (x2, y2) = p[(i + 1) % p.size]
        sum += x1 * y2 - x2 * y1
    }
    return abs(sum) / 2
}

/** Area of the rectangle whose first two sides are a→b and b→c. */
fun rectangleArea(a: Vec3, b: Vec3, c: Vec3): Double = a.distanceTo(b) * b.distanceTo(c)

/** True when two non-adjacent edges of the closed polygon cross. */
fun isSelfIntersecting(points: List<Vec3>, plane: Plane): Boolean {
    val p = to2d(points, plane)
    val n = p.size
    if (n < 4) return false
    for (i in 0 until n) for (j in i + 1 until n) {
        if (j == i + 1 || (i == 0 && j == n - 1)) continue
        if (segmentsCross(p[i], p[(i + 1) % n], p[j], p[(j + 1) % n])) return true
    }
    return false
}

private fun to2d(points: List<Vec3>, plane: Plane): List<Pair<Double, Double>> {
    val (u, v) = plane.basis()
    return points.map { val q = plane.project(it) - plane.point; q.dot(u) to q.dot(v) }
}

private fun segmentsCross(a: Pair<Double, Double>, b: Pair<Double, Double>, c: Pair<Double, Double>, d: Pair<Double, Double>): Boolean {
    fun orient(p: Pair<Double, Double>, q: Pair<Double, Double>, r: Pair<Double, Double>) =
        (q.first - p.first) * (r.second - p.second) - (q.second - p.second) * (r.first - p.first)
    val d1 = orient(c, d, a); val d2 = orient(c, d, b)
    val d3 = orient(a, b, c); val d4 = orient(a, b, d)
    return d1 * d2 < 0 && d3 * d4 < 0
}
