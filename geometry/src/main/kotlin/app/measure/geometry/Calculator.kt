package app.measure.geometry

import kotlin.math.sqrt

fun rectArea(length: Double, width: Double): Double? =
    if (length > 0 && width > 0) length * width else null

/** Heron's formula; null when the sides cannot form a real triangle. */
fun triangleArea(a: Double, b: Double, c: Double): Double? {
    if (a <= 0 || b <= 0 || c <= 0) return null
    if (a + b <= c || a + c <= b || b + c <= a) return null
    val s = (a + b + c) / 2
    val sq = s * (s - a) * (s - b) * (s - c)
    return if (sq > 0) sqrt(sq) else null
}
