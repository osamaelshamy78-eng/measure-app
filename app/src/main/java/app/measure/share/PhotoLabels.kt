package app.measure.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import app.measure.ar.FrameData
import app.measure.geometry.Vec3
import app.measure.geometry.segmentToScreen

/** Writes each side's length on a picture. */
object PhotoLabels {
    /** For a camera picture, where the lines are already drawn. Returns how many sides could be labelled. */
    fun draw(photo: Bitmap, frame: FrameData, sides: List<Pair<Vec3, Vec3>>, label: (Double) -> String): Int {
        val canvas = Canvas(photo)
        var drawn = 0
        for ((a, b) in sides) {
            val (p, q) = segmentToScreen(a, b, frame.view, frame.projection, photo.width, photo.height) ?: continue
            val x = (p.x + q.x) / 2
            val y = (p.y + q.y) / 2
            if (x < 0 || y < 0 || x > photo.width || y > photo.height) continue
            tag(canvas, label(a.distanceTo(b)), x, y, photo.width / 24f)
            drawn++
        }
        return drawn
    }

    /** Draws the lines, their ends and their lengths: from, to, text. */
    fun draw(canvas: Canvas, width: Int, sides: List<Triple<Pair<Float, Float>, Pair<Float, Float>, String>>) {
        val size = width / 30f
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = YELLOW; strokeWidth = size * 0.22f; strokeCap = Paint.Cap.ROUND }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        for ((a, b, _) in sides) canvas.drawLine(a.first, a.second, b.first, b.second, line)
        for ((a, b, _) in sides) for ((x, y) in listOf(a, b)) {
            canvas.drawCircle(x, y, size * 0.45f, dot.apply { color = Color.WHITE })
            canvas.drawCircle(x, y, size * 0.3f, dot.apply { color = YELLOW })
        }
        for ((a, b, text) in sides) tag(canvas, text, (a.first + b.first) / 2, (a.second + b.second) / 2, size)
    }

    private fun tag(canvas: Canvas, value: String, x: Float, y: Float, size: Float) {
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255) }
        val half = text.measureText(value) / 2 + size * 0.4f
        canvas.drawRoundRect(RectF(x - half, y - size * 0.8f, x + half, y + size * 0.8f), size * 0.4f, size * 0.4f, box)
        canvas.drawText(value, x, y + size * 0.36f, text)
    }

    private val YELLOW = Color.rgb(255, 179, 0)
}
