package app.measure.geometry

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.round
import kotlin.math.sqrt

/**
 * How far the phone is from level, in degrees. Lying [flat], [x] and [y] are the tilt along each
 * edge and [angle] the total; standing on an edge, [angle] is the signed lean of that edge.
 */
data class Tilt(val flat: Boolean, val x: Double, val y: Double, val angle: Double) {
    val isLevel: Boolean get() = abs(angle) < 0.35
}

/** [gx], [gy], [gz]: the gravity reading along the phone's axes. Null in free fall. */
fun tiltOf(gx: Double, gy: Double, gz: Double): Tilt? {
    val g = sqrt(gx * gx + gy * gy + gz * gz)
    if (g < 1.0) return null
    fun deg(r: Double) = r * 180 / PI
    val x = deg(asin((gx / g).coerceIn(-1.0, 1.0)))
    val y = deg(asin((gy / g).coerceIn(-1.0, 1.0)))
    if (abs(gz) / g > 0.75) return Tilt(true, x, y, deg(acos((abs(gz) / g).coerceIn(0.0, 1.0))))
    val lean = deg(atan2(gx, gy))
    return Tilt(false, x, y, lean - round(lean / 90) * 90)
}
