package app.measure.share

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import app.measure.geometry.P2
import kotlin.math.hypot
import kotlin.math.min

class PlanColors(val line: Int, val fill: Int, val text: Int, val dot: Int)

/** Draws a measured shape to scale with the length of each side; used on screen and in the PDF. */
object PlanPainter {
    fun draw(canvas: Canvas, box: RectF, shape: List<P2>, colors: PlanColors, textSize: Float, label: (Double) -> String) {
        if (shape.size < 3) return
        val minX = shape.minOf { it.x }
        val maxX = shape.maxOf { it.x }
        val minY = shape.minOf { it.y }
        val maxY = shape.maxOf { it.y }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.text
            this.textSize = textSize
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val widest = shape.indices.maxOf { text.measureText(label(side(shape, it))) }
        val marginX = widest + textSize
        val marginY = textSize * 2
        val w = (maxX - minX).coerceAtLeast(1e-6)
        val h = (maxY - minY).coerceAtLeast(1e-6)
        val scale = min((box.width() - 2 * marginX) / w, (box.height() - 2 * marginY) / h)
        if (scale <= 0) return
        fun x(p: P2) = (box.centerX() + (p.x - (minX + maxX) / 2) * scale).toFloat()
        fun y(p: P2) = (box.centerY() - (p.y - (minY + maxY) / 2) * scale).toFloat()

        val path = Path()
        shape.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p), y(p)) else path.lineTo(x(p), y(p)) }
        path.close()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.fill })
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.line
            style = Paint.Style.STROKE
            strokeWidth = textSize * 0.22f
            strokeJoin = Paint.Join.MITER
        })
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.dot }
        shape.forEach { canvas.drawCircle(x(it), y(it), textSize * 0.28f, dot) }

        // Labels go outside the shape: to the right of each side when walking clockwise.
        val turn = shape.indices.sumOf { i ->
            val a = shape[i]
            val b = shape[(i + 1) % shape.size]
            a.x * b.y - b.x * a.y
        }
        val out = if (turn > 0) 1 else -1
        val taken = ArrayList<RectF>()
        for (i in shape.indices) {
            val a = shape[i]
            val b = shape[(i + 1) % shape.size]
            val len = side(shape, i)
            if (len < 1e-6) continue
            val nx = (b.y - a.y) / len * out
            val ny = -(b.x - a.x) / len * out
            val value = label(len)
            val reachX = text.measureText(value) / 2 + textSize * 0.6
            val half = text.measureText(value) / 2
            // In an inside corner two labels can meet; the second one then goes inside the shape.
            fun at(side: Int): RectF {
                val px = (x(a) + x(b)) / 2 + (nx * reachX * side).toFloat()
                val py = (y(a) + y(b)) / 2 - (ny * textSize * 1.2 * side).toFloat()
                return RectF(px - half, py - textSize * 0.6f, px + half, py + textSize * 0.6f)
            }
            val place = listOf(at(1), at(-1)).firstOrNull { r -> taken.none { RectF.intersects(it, r) } } ?: at(1)
            taken += place
            val cx = place.centerX()
            val cy = place.centerY()
            canvas.drawText(value, cx, cy + textSize * 0.36f, text)
        }
    }

    private fun side(shape: List<P2>, i: Int): Double {
        val a = shape[i]
        val b = shape[(i + 1) % shape.size]
        return hypot(b.x - a.x, b.y - a.y)
    }
}
