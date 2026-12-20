package app.measure.geometry

import kotlin.math.abs
import kotlin.math.max

/** One picture taken on the way between the points, with the matrices it was drawn with. */
class ShotView(val view: FloatArray, val projection: FloatArray, val width: Int, val height: Int, val ray: Ray)

/**
 * A flat sheet held behind the measured points, facing the camera, on which the pictures taken
 * along the way are laid. x runs right and y down, in metres from the top left corner.
 */
class Sheet(
    private val centre: Vec3, private val right: Vec3, private val up: Vec3, private val toViewer: Vec3,
    private val left: Double, private val top: Double, val width: Double, val height: Double,
) {
    private val plane = Plane(centre, toViewer)

    fun x(p: Vec3) = (p - centre).dot(right) - left
    fun y(p: Vec3) = top - (p - centre).dot(up)

    /**
     * Four matching places, as x,y pairs: in the picture (pixels) and on the sheet (metres). They
     * fix how the picture lies on the sheet. Null when it was taken at too steep an angle.
     */
    fun match(shot: ShotView): Pair<DoubleArray, DoubleArray>? {
        if (abs(shot.ray.dir.dot(toViewer)) < 0.5) return null
        val c = rayPlane(shot.ray, plane) ?: return null
        val reach = c.distanceTo(shot.ray.origin) * 0.2
        val from = DoubleArray(8)
        val to = DoubleArray(8)
        listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).forEachIndexed { i, (a, b) ->
            val p = c + right * (a * reach) + up * (b * reach)
            val s = worldToScreen(p, shot.view, shot.projection, shot.width, shot.height)
            if (!s.visible) return null
            from[2 * i] = s.x.toDouble(); from[2 * i + 1] = s.y.toDouble()
            to[2 * i] = x(p); to[2 * i + 1] = y(p)
        }
        return from to to
    }
}

/** The sheet for [points]: along the wall they outline, or square to the way the camera looked. */
fun sheetFor(points: List<Vec3>, shots: List<ShotView>): Sheet? {
    if (points.size < 2 || shots.isEmpty()) return null
    val centre = points.fold(Vec3.ZERO) { a, b -> a + b } * (1.0 / points.size)
    var look = shots.fold(Vec3.ZERO) { a, s -> a + s.ray.dir }
    if (look.length() < 1e-3) return null
    look = look.normalized()
    val along = points.last() - points.first()
    val face = points.drop(2).map { along.cross(it - points.first()) }.maxByOrNull { it.length() }
    val flat = face != null && face.length() > 0.05 * along.dot(along)
    var n = if (flat) face!!.normalized() else {
        val a = if (along.length() > 1e-6) along.normalized() else return null
        val square = look - a * look.dot(a)
        if (square.length() < 0.2) return null
        -square.normalized()
    }
    if (n.dot(look) > 0) n = -n
    // World up is up in the picture, unless the camera looked almost straight down.
    var up = Vec3.UP - n * Vec3.UP.dot(n)
    if (up.length() < 0.35) {
        val flatLook = Vec3(look.x, 0.0, look.z)
        up = (if (flatLook.length() > 1e-3) flatLook else along).let { it - n * it.dot(n) }
        if (up.length() < 1e-6) return null
    }
    up = up.normalized()
    val right = up.cross(n).normalized()
    val xs = points.map { (it - centre).dot(right) }
    val ys = points.map { (it - centre).dot(up) }
    val w = xs.max() - xs.min()
    val h = ys.max() - ys.min()
    val margin = max(0.15, 0.18 * max(w, h))
    // Not a thin strip: some of the surroundings show where this is.
    val width = max(w + 2 * margin, h * 0.6)
    val height = max(h + 2 * margin, w * 0.6)
    return Sheet(
        centre, right, up, n,
        (xs.max() + xs.min()) / 2 - width / 2, (ys.max() + ys.min()) / 2 + height / 2, width, height,
    )
}

/** Whether all of [points] can be seen in one picture, not right at its edge. */
fun allInView(points: List<Vec3>, view: FloatArray, projection: FloatArray, width: Int, height: Int): Boolean =
    points.all {
        val s = worldToScreen(it, view, projection, width, height)
        s.visible && s.x in width * 0.04f..width * 0.96f && s.y in height * 0.04f..height * 0.96f
    }
