package app.measure.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import app.measure.geometry.ShotView
import app.measure.geometry.Vec3
import app.measure.geometry.sheetFor
import kotlin.math.max

class Shot(val picture: Bitmap, val view: ShotView)

/** Joins the pictures taken between the points into one that shows the whole measurement. */
object Panorama {
    private const val LONG_SIDE = 1600

    fun make(points: List<Vec3>, links: List<Pair<Int, Int>>, shots: List<Shot>, label: (Double) -> String): Bitmap? {
        val sheet = sheetFor(points, shots.map { it.view }) ?: return null
        val scale = LONG_SIDE / max(sheet.width, sheet.height)
        val out = Bitmap.createBitmap((sheet.width * scale).toInt(), (sheet.height * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(24, 36, 44))
        var laid = 0
        for (shot in shots) {
            val (from, to) = sheet.match(shot.view) ?: continue
            val place = Matrix()
            val src = FloatArray(8) { from[it].toFloat() }
            val dst = FloatArray(8) { (to[it] * scale).toFloat() }
            if (!place.setPolyToPoly(src, 0, dst, 0, 4)) continue
            // The picture may be stored smaller than the screen its matrices belong to.
            place.preScale(shot.view.width.toFloat() / shot.picture.width, shot.view.height.toFloat() / shot.picture.height)
            val soft = softEdges(shot.picture)
            canvas.drawBitmap(soft, place, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            soft.recycle()
            laid++
        }
        if (laid == 0) return null
        val spots = points.map { (sheet.x(it) * scale).toFloat() to (sheet.y(it) * scale).toFloat() }
        PhotoLabels.draw(canvas, out.width, links.map { (a, b) -> Triple(spots[a], spots[b], label(points[a].distanceTo(points[b]))) })
        return out
    }

    /** Fades the borders, so neighbouring pictures blend instead of showing a seam. */
    private fun softEdges(picture: Bitmap): Bitmap {
        val w = picture.width.toFloat()
        val h = picture.height.toFloat()
        val out = picture.copy(Bitmap.Config.ARGB_8888, true)
        out.setHasAlpha(true)
        val c = Canvas(out)
        fun fade(x1: Float, y1: Float, edge: Float) {
            val p = Paint()
            p.shader = LinearGradient(
                0f, 0f, x1, y1,
                intArrayOf(Color.TRANSPARENT, Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                floatArrayOf(0f, edge, 1 - edge, 1f), Shader.TileMode.CLAMP,
            )
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            c.drawRect(0f, 0f, w, h, p)
        }
        fade(w, 0f, 0.14f)
        fade(0f, h, 0.08f)
        return out
    }
}
