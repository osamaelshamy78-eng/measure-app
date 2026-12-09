package app.measure.geometry

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Screen-space shapes for drawing the measurement in OpenGL in the same frame as the camera
 * image. Input is in pixels (origin top-left); output is GL device coordinates (x, y pairs,
 * origin centre, y up), as triangles.
 */

/** A [widthPx]-thick line from (x1, y1) to (x2, y2): two triangles, 6 vertices. */
fun thickSegment(x1: Float, y1: Float, x2: Float, y2: Float, widthPx: Float, width: Int, height: Int): FloatArray {
    val dx = x2 - x1
    val dy = y2 - y1
    val len = hypot(dx, dy).takeIf { it > 0f } ?: 1f
    val nx = -dy / len * widthPx / 2
    val ny = dx / len * widthPx / 2
    val corners = floatArrayOf(
        x1 + nx, y1 + ny, x1 - nx, y1 - ny, x2 + nx, y2 + ny,
        x2 + nx, y2 + ny, x1 - nx, y1 - ny, x2 - nx, y2 - ny,
    )
    return toDevice(corners, width, height)
}

/** A filled circle as [slices] triangles around the centre. */
fun disc(cx: Float, cy: Float, radiusPx: Float, width: Int, height: Int, slices: Int = 16): FloatArray {
    val out = FloatArray(slices * 6)
    for (i in 0 until slices) {
        val a0 = 2 * Math.PI * i / slices
        val a1 = 2 * Math.PI * (i + 1) / slices
        val o = i * 6
        out[o] = cx; out[o + 1] = cy
        out[o + 2] = cx + (radiusPx * cos(a0)).toFloat(); out[o + 3] = cy + (radiusPx * sin(a0)).toFloat()
        out[o + 4] = cx + (radiusPx * cos(a1)).toFloat(); out[o + 5] = cy + (radiusPx * sin(a1)).toFloat()
    }
    return toDevice(out, width, height)
}

private fun toDevice(px: FloatArray, width: Int, height: Int): FloatArray =
    FloatArray(px.size) { i -> if (i % 2 == 0) px[i] / width * 2f - 1f else 1f - px[i] / height * 2f }
