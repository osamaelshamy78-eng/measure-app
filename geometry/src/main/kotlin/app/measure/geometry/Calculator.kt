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

fun circleArea(diameter: Double): Double? = if (diameter > 0) Math.PI * diameter * diameter / 4 else null

/** [a] and [b] are the two parallel sides. */
fun trapezoidArea(a: Double, b: Double, height: Double): Double? =
    if (a > 0 && b > 0 && height > 0) (a + b) / 2 * height else null

fun boxVolume(length: Double, width: Double, height: Double): Double? =
    if (length > 0 && width > 0 && height > 0) length * width * height else null
