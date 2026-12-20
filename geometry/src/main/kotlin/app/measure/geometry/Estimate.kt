package app.measure.geometry

import java.util.Random
import kotlin.math.abs
import kotlin.math.cos

/**
 * Cleans up the normal of an estimated surface. Depth normals wobble by many degrees, while real
 * floors are level and real walls upright, so a nearly level or upright one is made exactly so.
 */
fun tidyNormal(n: Vec3): Vec3 {
    val u = n.normalized()
    if (abs(u.y) > 0.8) return if (u.y > 0) Vec3.UP else -Vec3.UP
    if (abs(u.y) < 0.4) return Vec3(u.x, 0.0, u.z).normalized()
    return u
}

/** True when the camera looks down steeply enough for the aim to be a floor or table top. */
fun Ray.looksDown(): Boolean = dir.y < -0.25

/**
 * The level surface under the crosshair, agreed on by many feature points. One feature point can be
 * metres off, but a crowd at the same height is a real floor or table. Null without such agreement.
 */
fun levelUnderAim(ray: Ray, cloud: List<Vec3>): Plane? {
    if (!ray.looksDown()) return null
    val heights = cloud.filter { p ->
        val below = ray.origin.y - p.y
        val to = p - ray.origin
        val range = to.length()
        below in Thresholds.MIN_CAMERA_HEIGHT_M..Thresholds.MAX_CAMERA_HEIGHT_M &&
            range <= Thresholds.MAX_ESTIMATE_RANGE_M && to.dot(ray.dir) >= range * 0.94 // within 20 degrees
    }.map { it.y }.sorted()
    if (heights.size < Thresholds.LEVEL_MIN_POINTS) return null
    var bestFrom = 0
    var bestCount = 0
    var from = 0
    for (to in heights.indices) {
        while (heights[to] - heights[from] > Thresholds.LEVEL_BAND_M) from++
        if (to - from + 1 > bestCount) { bestCount = to - from + 1; bestFrom = from }
    }
    if (bestCount < Thresholds.LEVEL_MIN_POINTS || bestCount < heights.size * Thresholds.LEVEL_MIN_SHARE) return null
    return Plane(Vec3(ray.origin.x, heights[bestFrom + bestCount / 2], ray.origin.z), Vec3.UP)
}

/** Whether a single estimated reading is physically believable for a hand-held phone indoors. */
fun plausibleEstimate(ray: Ray, p: Vec3): Boolean =
    p.distanceTo(ray.origin) <= Thresholds.MAX_ESTIMATE_RANGE_M &&
        ray.origin.y - p.y <= Thresholds.MAX_CAMERA_HEIGHT_M

/**
 * Corrects a point that was placed at an estimated depth, once a real [surface] is known: it slides
 * along the line of sight it was placed from, so it stays on the spot the user aimed at.
 * Null when the surface is too far from [estimate] to be what the user meant.
 */
fun refineAlongSight(eye: Vec3, estimate: Vec3, surface: Plane): Vec3? {
    val sight = estimate - eye
    val range = sight.length()
    if (range < 1e-6) return null
    val p = rayPlane(Ray(eye, sight * (1.0 / range)), surface) ?: return null
    return p.takeIf { it.distanceTo(estimate) <= range * Thresholds.REFINE_MAX_RATIO }
}

/**
 * The flat surface under the crosshair at any slant, agreed on by the feature points around it.
 * It need not be recognised as a wall or a floor, and the spot aimed at may itself be plain, as
 * long as enough of the same surface is visible around it. Null without a clear agreement.
 */
fun planeUnderAim(ray: Ray, cloud: List<Vec3>): Plane? {
    val wide = cos(Math.toRadians(25.0))
    val tight = cos(Math.toRadians(13.0))
    fun angle(p: Vec3) = (p - ray.origin).let { it.dot(ray.dir) / it.length().coerceAtLeast(1e-6) }
    val near = cloud.filter { (it - ray.origin).length() in 0.15..Thresholds.MAX_ESTIMATE_RANGE_M && angle(it) >= wide }
    if (near.size < Thresholds.PLANE_MIN_POINTS) return null
    val random = Random(1) // fixed, so the same view always gives the same answer
    var best: List<Vec3> = emptyList()
    var bestNormal = Vec3.UP
    repeat(80) {
        val a = near[random.nextInt(near.size)]
        val b = near[random.nextInt(near.size)]
        val c = near[random.nextInt(near.size)]
        val n = (b - a).cross(c - a)
        // Three points almost in a row, or too close together, say nothing about the slant.
        if (n.length() < 0.004) return@repeat
        val normal = n.normalized()
        if (abs(normal.dot(ray.dir)) < 0.3) return@repeat
        val fits = near.filter { abs((it - a).dot(normal)) <= maxOf(0.015, 0.015 * it.distanceTo(ray.origin)) }
        if (fits.size > best.size) { best = fits; bestNormal = normal }
    }
    if (best.size < Thresholds.PLANE_MIN_POINTS || best.size < near.size * Thresholds.PLANE_MIN_SHARE) return null
    if (best.count { angle(it) >= tight } < 4) return null
    val normal = tidyNormal(bestNormal)
    if (abs(normal.dot(ray.dir)) < 0.25) return null
    val offset = best.map { it.dot(normal) }.sorted()[best.size / 2]
    val plane = Plane(normal * offset, normal)
    val hit = rayPlane(ray, plane)?.distanceTo(ray.origin) ?: return null
    val typical = best.map { it.distanceTo(ray.origin) }.sorted()[best.size / 2]
    return plane.takeIf { hit in typical * 0.65..typical * 1.5 }
}
