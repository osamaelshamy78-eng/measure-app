package app.measure.geometry

import kotlin.math.abs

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

/** The likely surface at [p] when only its position is known: a floor when looking down, else a wall facing the camera. */
fun guessSurface(p: Vec3, ray: Ray): Plane {
    val flat = Vec3(-ray.dir.x, 0.0, -ray.dir.z)
    val lookingDown = ray.dir.y < -0.35
    return Plane(p, if (lookingDown || flat.length() < 1e-6) Vec3.UP else flat.normalized())
}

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
