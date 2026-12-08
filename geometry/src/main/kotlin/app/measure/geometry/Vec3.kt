package app.measure.geometry

import kotlin.math.abs
import kotlin.math.sqrt

data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun length() = sqrt(dot(this))
    fun normalized(): Vec3 {
        val l = length()
        require(l > 0.0) { "cannot normalize a zero vector" }
        return this * (1.0 / l)
    }
    fun distanceTo(o: Vec3) = (this - o).length()

    companion object {
        val ZERO = Vec3(0.0, 0.0, 0.0)
        val UP = Vec3(0.0, 1.0, 0.0)
    }
}

data class Ray(val origin: Vec3, val dir: Vec3)

/** An infinite plane through [point]; [normal] is stored normalized. */
class Plane(val point: Vec3, normal: Vec3) {
    val normal: Vec3 = normal.normalized()

    override fun equals(other: Any?) = other is Plane && other.point == point && other.normal == normal
    override fun hashCode() = 31 * point.hashCode() + normal.hashCode()
    override fun toString() = "Plane(point=$point, normal=$normal)"
}

fun Plane.signedDistance(p: Vec3): Double = (p - point).dot(normal)

fun Plane.project(p: Vec3): Vec3 = p - normal * signedDistance(p)

/** A wall or other upright surface: the normal is close to horizontal. */
fun Plane.isVertical(): Boolean = abs(normal.dot(Vec3.UP)) < 0.3

/** Two orthonormal in-plane axes (u, v), so that u × v == normal. */
fun Plane.basis(): Pair<Vec3, Vec3> {
    val helper = if (abs(normal.x) < 0.9) Vec3(1.0, 0.0, 0.0) else Vec3(0.0, 0.0, 1.0)
    val u = normal.cross(helper).normalized()
    val v = normal.cross(u)
    return u to v
}

/** Where [ray] meets [plane], or null if it is parallel to it or the plane is behind the ray. */
fun rayPlane(ray: Ray, plane: Plane): Vec3? {
    val denom = ray.dir.dot(plane.normal)
    if (abs(denom) < 1e-6) return null
    val t = (plane.point - ray.origin).dot(plane.normal) / denom
    if (t < 0.0) return null
    return ray.origin + ray.dir * t
}
