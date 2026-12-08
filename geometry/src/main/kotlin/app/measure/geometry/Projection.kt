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
