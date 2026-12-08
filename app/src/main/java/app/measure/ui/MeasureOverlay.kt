package app.measure.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.measure.ar.FrameData
import app.measure.geometry.Vec3
import app.measure.geometry.measure.Preview
import app.measure.geometry.worldToScreen
import app.measure.ui.theme.Accent

private val LineColor = Accent
private val SnapColor = Color(0xFF00E676)

/**
 * Draws the measurement over the camera image: placed sides with their lengths, the live
 * dashed side to the crosshair, corner-snap ring and the crosshair itself.
 */
@Composable
fun MeasureOverlay(
    frame: FrameData?,
    points: List<Vec3>,
    closed: Boolean,
    preview: Preview?,
    sideLabel: (Double) -> String,
) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(size.width / 2, size.height / 2)
        if (frame != null) {
            fun screen(p: Vec3): Offset? {
                val s = worldToScreen(p, frame.view, frame.projection, size.width.toInt(), size.height.toInt())
                return if (s.visible) Offset(s.x, s.y) else null
            }

            fun label(text: String, at: Offset) {
                val layout = measurer.measure(text, TextStyle(color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                val pad = 8f
                val topLeft = Offset(at.x - layout.size.width / 2f - pad, at.y - layout.size.height / 2f - pad)
                drawRoundRect(
                    Color.White.copy(alpha = 0.9f), topLeft,
                    Size(layout.size.width + 2 * pad, layout.size.height + 2 * pad), CornerRadius(12f),
                )
                drawText(layout, topLeft = Offset(topLeft.x + pad, topLeft.y + pad))
            }

            val sides = points.zipWithNext() + if (closed && points.size > 2) listOf(points.last() to points.first()) else emptyList()
            for ((a, b) in sides) {
                val sa = screen(a); val sb = screen(b)
                if (sa != null && sb != null) {
                    drawLine(LineColor, sa, sb, strokeWidth = 7f)
                    label(sideLabel(a.distanceTo(b)), (sa + sb) / 2f)
                }
            }
            points.mapNotNull(::screen).forEach { dot(it) }

            val live = preview?.livePoint
            val last = points.lastOrNull()
            if (live != null && last != null && !closed) {
                val sa = screen(last); val sb = screen(live)
                if (sa != null && sb != null) {
                    drawLine(
                        Color.White, sa, sb, strokeWidth = 6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 16f)),
                    )
                    preview.liveLengthM?.let { label(sideLabel(it), (sa + sb) / 2f) }
                }
            }
            if (live != null && (preview.snappedToCorner || preview.closing)) {
                screen(live)?.let { drawCircle(SnapColor, 34f, it, style = Stroke(6f)) }
            }
        }
        crosshair(centre, preview?.canPlace == true)
    }
}

private fun DrawScope.dot(at: Offset) {
    drawCircle(Color.White, 13f, at)
    drawCircle(LineColor, 9f, at)
}

private fun DrawScope.crosshair(c: Offset, active: Boolean) {
    val color = if (active) Color.White else Color.White.copy(alpha = 0.5f)
    drawCircle(color, 28f, c, style = Stroke(4f))
    drawLine(color, Offset(c.x - 14f, c.y), Offset(c.x + 14f, c.y), 3f)
    drawLine(color, Offset(c.x, c.y - 14f), Offset(c.x, c.y + 14f), 3f)
}
