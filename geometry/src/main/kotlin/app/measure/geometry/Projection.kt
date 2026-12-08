package app.measure.geometry

data class ScreenPoint(val x: Float, val y: Float, val visible: Boolean)

/** Projects a world point to pixels with column-major (OpenGL) view and projection matrices. */
fun worldToScreen(p: Vec3, view: FloatArray, proj: FloatArray, width: Int, height: Int): ScreenPoint {
    val eye = mul(view, doubleArrayOf(p.x, p.y, p.z, 1.0))
    val clip = mul(proj, eye)
    val w = clip[3]
    if (w <= 1e-6) return ScreenPoint(0f, 0f, false)
    val nx = clip[0] / w
    val ny = clip[1] / w
    val x = ((nx + 1.0) / 2.0 * width).toFloat()
    val y = ((1.0 - ny) / 2.0 * height).toFloat()
    return ScreenPoint(x, y, true)
}

private fun mul(m: FloatArray, v: DoubleArray): DoubleArray =
    DoubleArray(4) { row -> (0 until 4).sumOf { col -> m[col * 4 + row] * v[col] } }

/**
 * Projects the segment a→b, first cutting off any part behind the camera (eye-space
 * z > -[near]), so a side whose start is behind the user is still drawn up to the screen
 * edge. Returns null when the whole segment is behind the camera. Ends may be off-screen.
 */
fun segmentToScreen(
    a: Vec3, b: Vec3, view: FloatArray, proj: FloatArray, width: Int, height: Int, near: Double = 0.05,
): Pair<ScreenPoint, ScreenPoint>? {
    val ea = mul(view, doubleArrayOf(a.x, a.y, a.z, 1.0))
    val eb = mul(view, doubleArrayOf(b.x, b.y, b.z, 1.0))
    val inA = ea[2] <= -near
    val inB = eb[2] <= -near
    if (!inA && !inB) return null
    fun cut(from: DoubleArray, to: DoubleArray): DoubleArray {
        val t = (-near - from[2]) / (to[2] - from[2])
        return DoubleArray(4) { from[it] + (to[it] - from[it]) * t }
    }
    val pa = if (inA) ea else cut(ea, eb)
    val pb = if (inB) eb else cut(eb, ea)
    return eyeToScreen(pa, proj, width, height) to eyeToScreen(pb, proj, width, height)
}

private fun eyeToScreen(eye: DoubleArray, proj: FloatArray, width: Int, height: Int): ScreenPoint {
    val clip = mul(proj, eye)
    val w = clip[3]
    val x = ((clip[0] / w + 1.0) / 2.0 * width).toFloat()
    val y = ((1.0 - clip[1] / w) / 2.0 * height).toFloat()
    return ScreenPoint(x, y, true)
}
