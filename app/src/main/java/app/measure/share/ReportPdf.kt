package app.measure.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.View
import app.measure.R
import app.measure.data.EstimateEntity
import app.measure.data.MeasurementEntity
import app.measure.data.shape
import java.io.File

/** An A4 report of a project or a single measurement: plans, sizes, photos, materials and cost. */
class ReportPdf(private val context: Context, private val labels: Labels) {
    /** Where the pages are drawn: a PDF file in the app, pictures in the tests. */
    interface Pages {
        fun start(number: Int): Canvas
        fun finish()
    }

    private class PdfPages(private val doc: PdfDocument) : Pages {
        private var page: PdfDocument.Page? = null
        override fun start(number: Int): Canvas {
            finish()
            return doc.startPage(PdfDocument.PageInfo.Builder(W, H, number).create()).also { page = it }.canvas
        }

        override fun finish() {
            page?.let(doc::finishPage)
            page = null
        }
    }

    private val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    private lateinit var pages: Pages
    private var number = 0
    private var y = 0f
    private lateinit var canvas: Canvas

    private fun paint(size: Float, bold: Boolean = false, ink: Int = INK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        color = ink
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun layout(s: String, p: TextPaint, width: Float, end: Boolean = false): StaticLayout =
        StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt())
            .setAlignment(if (end) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .build()

    private fun newPage() {
        number++
        canvas = pages.start(number)
        y = M
        val foot = layout("${context.getString(R.string.app_name)} · $number", paint(8f, ink = GREY), W - 2 * M)
        at(M, H - M + 8f) { foot.draw(canvas) }
    }

    private fun room(height: Float) {
        if (y + height > H - M - 8f) newPage()
    }

    private inline fun at(x: Float, top: Float, draw: () -> Unit) {
        canvas.save()
        canvas.translate(x, top)
        draw()
        canvas.restore()
    }

    private fun line(s: String, p: TextPaint, gap: Float = 4f) {
        val l = layout(s, p, W - 2 * M)
        room(l.height + gap)
        at(M, y) { l.draw(canvas) }
        y += l.height + gap
    }

    private fun row(label: String, value: String, bold: Boolean = false) {
        val width = W - 2 * M
        val v = layout(value, paint(11f, true), width * 0.4f, end = true)
        val l = layout(label, paint(11f, bold), width * 0.58f)
        val height = maxOf(l.height, v.height) + 6f
        room(height)
        at(if (rtl) W - M - width * 0.58f else M, y) { l.draw(canvas) }
        at(if (rtl) M else W - M - width * 0.4f, y) { v.draw(canvas) }
        y += height
        canvas.drawLine(M, y - 2f, W - M, y - 2f, Paint().apply { color = RULE; strokeWidth = 0.5f })
    }

    fun write(
        title: String,
        measurements: List<MeasurementEntity>,
        estimates: List<EstimateEntity>,
        photos: Map<Long, Bitmap>,
        date: String,
        out: File,
    ) {
        val doc = PdfDocument()
        try {
            draw(title, measurements, estimates, photos, date, PdfPages(doc))
            out.outputStream().use(doc::writeTo)
        } finally {
            doc.close()
        }
    }

    fun draw(
        title: String,
        measurements: List<MeasurementEntity>,
        estimates: List<EstimateEntity>,
        photos: Map<Long, Bitmap>,
        date: String,
        on: Pages,
    ) {
        pages = on
        number = 0
        newPage()
        line(title, paint(22f, true))
        line(date, paint(10f, ink = GREY), gap = 14f)
        for (e in measurements) measurement(e, photos[e.id])
        if (estimates.isNotEmpty()) {
            y += 6f
            room(60f)
            line(context.getString(R.string.materials_title), paint(15f, true), gap = 8f)
            for (e in estimates) {
                val (what, packs) = labels.estimate(e)
                row(what, if (e.cost != null) "$packs · ${labels.money(e.cost)}" else packs)
            }
            val total = estimates.mapNotNull { it.cost }
            if (total.isNotEmpty()) row(context.getString(R.string.total_cost), labels.money(total.sum()), bold = true)
            y += 4f
            line(context.getString(R.string.estimate_note), paint(9f, ink = GREY))
        }
        pages.finish()
    }

    private fun measurement(e: MeasurementEntity, photo: Bitmap?) {
        val shape = e.shape()
        room(if (shape.isNotEmpty() || photo != null) 240f else 60f)
        line(e.name, paint(15f, true), gap = 2f)
        line(labels.type(e.type), paint(10f, ink = GREY), gap = 6f)
        if (shape.isNotEmpty() || photo != null) {
            val top = y
            val half = (W - 2 * M - 12f) / 2
            if (shape.isNotEmpty()) {
                val box = RectF(M, top, if (photo != null) M + half else W - M, top + 170f)
                PlanPainter.draw(canvas, box, shape, PlanColors(INK, FILL, INK, ACCENT), 10f, labels::length)
            }
            if (photo != null) {
                val left = if (shape.isNotEmpty()) M + half + 12f else M
                val room = RectF(left, top, left + half, top + 170f)
                val scale = minOf(room.width() / photo.width, room.height() / photo.height)
                val w = photo.width * scale
                val x = room.centerX() - w / 2
                canvas.drawBitmap(photo, null, RectF(x, top, x + w, top + photo.height * scale), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            y = top + 180f
        }
        labels.sides(e).forEach { (l, v) -> row(l, v) }
        if (e.areaM2 != null) row(context.getString(R.string.result_area), labels.area(e.areaM2), bold = true)
        y += 16f
    }

    companion object {
        const val W = 595
        const val H = 842
        const val M = 40f
        val INK = Color.rgb(20, 33, 43)
        val GREY = Color.rgb(105, 118, 128)
        val RULE = Color.rgb(222, 227, 231)
        val FILL = Color.rgb(238, 243, 247)
        val ACCENT = Color.rgb(255, 179, 0)
    }
}
