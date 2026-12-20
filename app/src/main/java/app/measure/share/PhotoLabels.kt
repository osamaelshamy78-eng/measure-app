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

/** Writes each side's length on a captured camera picture. */
object PhotoLabels {
    /** Returns how many sides could be labelled; none means the picture does not show the measurement. */
    fun draw(photo: Bitmap, frame: FrameData, sides: List<Pair<Vec3, Vec3>>, label: (Double) -> String): Int {
        val canvas = Canvas(photo)
        val size = photo.width / 24f
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255) }
        var drawn = 0
        for ((a, b) in sides) {
            val (p, q) = segmentToScreen(a, b, frame.view, frame.projection, photo.width, photo.height) ?: continue
            val x = (p.x + q.x) / 2
            val y = (p.y + q.y) / 2
            if (x < 0 || y < 0 || x > photo.width || y > photo.height) continue
            val value = label(a.distanceTo(b))
            val half = text.measureText(value) / 2 + size * 0.4f
            canvas.drawRoundRect(RectF(x - half, y - size * 0.8f, x + half, y + size * 0.8f), size * 0.4f, size * 0.4f, box)
            canvas.drawText(value, x, y + size * 0.36f, text)
            drawn++
        }
        return drawn
    }
}
