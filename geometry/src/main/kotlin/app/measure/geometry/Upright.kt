package app.measure.geometry

/** Where an aim passes the upright line through a point: [height] above it, missing the line by [gap] at [range]. */
data class UprightAim(val point: Vec3, val height: Double, val gap: Double, val range: Double)

/**
 * Measures straight up (or down) from [foot] without needing to see any surface there, so it works
 * on a plain white wall. Null when looking along the line itself or away from it.
 */
fun aimAbove(foot: Vec3, ray: Ray): UprightAim? {
    val w = foot - ray.origin
    val b = ray.dir.y
    val denom = 1 - b * b
    if (denom < 1e-3) return null
    val t = (w.dot(ray.dir) - b * w.y) / denom
    if (t <= 0) return null
    val height = t * b - w.y
    val p = foot + Vec3.UP * height
    return UprightAim(p, height, (ray.origin + ray.dir * t).distanceTo(p), t)
}

/** How high the aim is on the upright wall standing on the floor line [a]-[b]; null if it misses it. */
fun heightOnWall(a: Vec3, b: Vec3, ray: Ray): Double? {
    val along = Vec3(b.x - a.x, 0.0, b.z - a.z)
    if (along.length() < 1e-6) return null
    return rayPlane(ray, Plane(a, along.cross(Vec3.UP)))?.let { it.y - a.y }
}
