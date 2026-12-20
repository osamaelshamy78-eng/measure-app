package app.measure.geometry

import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * A grey camera picture and where it was taken from. [right], [up] and [back] are the camera's
 * axes in the world (it looks along -[back]); [fx], [fy], [cx], [cy] are in pixels.
 */
class CameraView(
    val gray: ByteArray, val width: Int, val height: Int,
    val fx: Double, val fy: Double, val cx: Double, val cy: Double,
    val origin: Vec3, val right: Vec3, val up: Vec3, val back: Vec3,
) {
    /** The direction seen at a pixel (not normalized: one unit forward). */
    fun through(u: Double, v: Double): Vec3 = right * ((u - cx) / fx) - up * ((v - cy) / fy) - back

    fun pixel(p: Vec3): Pair<Double, Double>? {
        val d = p - origin
        val z = -d.dot(back)
        if (z < 0.05) return null
        return cx + fx * d.dot(right) / z to cy - fy * d.dot(up) / z
    }

    /** Brightness between pixels; negative outside the picture. */
    fun at(u: Double, v: Double): Double {
        if (u < 0 || v < 0 || u >= width - 1 || v >= height - 1) return -1.0
        val x = u.toInt()
        val y = v.toInt()
        val a = u - x
        val b = v - y
        val i = y * width + x
        fun g(k: Int) = (gray[k].toInt() and 255).toDouble()
        return (g(i) * (1 - a) + g(i + 1) * a) * (1 - b) + (g(i + width) * (1 - a) + g(i + width + 1) * a) * b
    }
}

/**
 * Finds how far away the spot under the crosshair is by looking at it from several places, the way
 * two eyes do. It needs no detected surface: it remembers what the spot looked like when the point
 * was placed, and tries which distance makes every other view show the same thing there.
 */
class PatchDepth(private val key: CameraView, private val guess: Vec3, normal: Vec3) {
    private val sight = (guess - key.origin).normalized()
    private val expected = guess.distanceTo(key.origin)
    private val near = maxOf(0.12, expected * 0.35)
    private val far = minOf(Thresholds.MAX_RANGE_M, maxOf(expected * 2.8, near * 2))
    private val step = ln(far / near) / (STEPS - 1)

    private val rays = ArrayList<Vec3>()
    private val template = ArrayList<Double>()
    /** Whether there is anything to recognise in the spot at all. */
    val hasDetail: Boolean

    /** The spot may lie on the floor, on the surface that was guessed, or face the camera. */
    private val slants = listOf(normal, Vec3.UP, -sight)
        .filter { kotlin.math.abs(it.dot(sight)) > 0.2 }
        .fold(listOf<Vec3>()) { all, n -> if (all.any { kotlin.math.abs(it.dot(n)) > 0.97 }) all else all + n }
    private val sums = slants.map { DoubleArray(STEPS) }
    private var views = 0
    private var widest = 0.0

    init {
        val centre = key.pixel(guess)
        if (centre != null) {
            for (j in -HALF..HALF) for (i in -HALF..HALF) {
                val u = centre.first + i * SPACING
                val v = centre.second + j * SPACING
                val g = key.at(u, v)
                if (g >= 0) { rays += key.through(u, v); template += g }
            }
        }
        hasDetail = template.size >= (2 * HALF + 1) * (2 * HALF + 1) * 3 / 4 && spread(template) > 4.0
    }

    private fun spread(v: List<Double>): Double {
        val m = v.average()
        return sqrt(v.sumOf { (it - m) * (it - m) } / v.size)
    }

    /** The angle between this view and the first one, seen from the spot, in degrees. */
    fun parallax(view: CameraView): Double {
        val a = (key.origin - guess).normalized()
        val d = view.origin - guess
        if (d.length() < 1e-6) return 0.0
        return Math.toDegrees(acos(a.dot(d.normalized()).coerceIn(-1.0, 1.0)))
    }

    /** Adds a view; false when it adds nothing (same place, or the spot is out of sight). */
    fun add(view: CameraView): Boolean {
        if (!hasDetail || views >= MAX_VIEWS) return false
        val angle = parallax(view)
        if (angle < 0.5 || angle > 50) return false
        val scores = slants.map { n -> DoubleArray(STEPS) { k -> score(view, n, near * exp(k * step)) } }
        if (scores.all { s -> s.count { it > -2 } < STEPS / 2 }) return false
        scores.forEachIndexed { i, s -> for (k in s.indices) sums[i][k] += maxOf(s[k], 0.0) }
        views++
        widest = maxOf(widest, angle)
        return true
    }

    /** How alike the spot looks in [view] if it is [distance] away: 1 is identical, -9 is out of sight. */
    private fun score(view: CameraView, normal: Vec3, distance: Double): Double {
        val height = sight.dot(normal) * distance
        var n = 0
        var sa = 0.0; var sb = 0.0; var saa = 0.0; var sbb = 0.0; var sab = 0.0
        for (i in rays.indices) {
            val r = rays[i]
            val along = r.dot(normal)
            if (along * height <= 0) continue
            val (u, v) = view.pixel(key.origin + r * (height / along)) ?: continue
            val b = view.at(u, v)
            if (b < 0) continue
            val a = template[i]
            n++; sa += a; sb += b; saa += a * a; sbb += b * b; sab += a * b
        }
        if (n < rays.size * 0.8) return -9.0
        val va = saa - sa * sa / n
        val vb = sbb - sb * sb / n
        if (va < 1e-6 || vb < n * 2.0) return 0.0
        return (sab - sa * sb / n) / sqrt(va * vb)
    }

    /** The spot itself, or null until the views agree on one distance and clearly reject the others. */
    fun spot(): Vec3? {
        if (views < 3 || widest < 1.5) return null
        val best = sums.maxByOrNull { it.max() } ?: return null
        val s = DoubleArray(STEPS) { best[it] / views }
        val k = s.indices.maxByOrNull { s[it] }!!
        if (k < 2 || k > STEPS - 3 || s[k] < 0.75) return null
        // A quarter nearer or further must look clearly worse, or the distance is not settled.
        val away = maxOf(2, (0.22 / step).toInt())
        val rival = s.indices.filter { it <= k - away || it >= k + away }.maxOfOrNull { s[it] } ?: 0.0
        if (s[k] - rival < 0.06) return null
        val bend = s[k - 1] - 2 * s[k] + s[k + 1]
        val shift = if (bend < -1e-9) (0.5 * (s[k - 1] - s[k + 1]) / bend).coerceIn(-0.5, 0.5) else 0.0
        return key.origin + sight * (near * exp((k + shift) * step))
    }

    private companion object {
        const val STEPS = 80
        const val HALF = 8
        const val SPACING = 2.0
        const val MAX_VIEWS = 40
    }
}
