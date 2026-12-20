package app.measure.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import app.measure.geometry.segmentToScreen
import app.measure.geometry.worldToScreen
import app.measure.ui.theme.Accent

private val LineColor = Accent
private val SnapColor = Color(0xFF00E676)

/**
 * Draws the measurement over the camera image: placed sides with their lengths, a target
 * marker where the next point will land, and the crosshair.
 */
@Composable
fun MeasureOverlay(
    frame: FrameData?,
    points: List<Vec3>,
    links: List<Pair<Int, Int>>,
    closed: Boolean,
    preview: Preview?,
    sideLabel: (Double) -> String,
) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(size.width / 2, size.height / 2)
        if (frame != null && frame.input.tracking) {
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

            fun segment(a: Vec3, b: Vec3): Pair<Offset, Offset>? =
                segmentToScreen(a, b, frame.view, frame.projection, size.width.toInt(), size.height.toInt())
                    ?.let { (p, q) -> Offset(p.x, p.y) to Offset(q.x, q.y) }

            fun onScreen(o: Offset) = o.x in 0f..size.width && o.y in 0f..size.height

            val sides = links.filter { (a, b) -> a < points.size && b < points.size }.map { (a, b) -> points[a] to points[b] }
            // Sides and points are drawn in GL with the camera image (MarkerRenderer); only labels here.
            for ((a, b) in sides) {
                val seg = segment(a, b) ?: continue
                val mid = (seg.first + seg.second) / 2f
                if (onScreen(mid)) label(sideLabel(a.distanceTo(b)), mid)
            }

            // While the user walks to the next point nothing is measured: only a target marker
            // shows where the point will land. The side appears once both ends are placed.
            val live = preview?.livePoint
            if (live != null && !closed) {
                screen(live)?.let { target(it, snapped = preview.snappedToCorner || preview.closing) }
            }
        }
        crosshair(centre, preview?.canPlace == true, sure = frame?.input?.hit?.onSurface == true)
    }
}

private fun DrawScope.target(at: Offset, snapped: Boolean) {
    val color = if (snapped) SnapColor else Color.White
    drawCircle(Color.Black.copy(alpha = 0.35f), 22f, at)
    drawCircle(color, 22f, at, style = Stroke(5f))
    drawCircle(color, 6f, at)
}

private fun DrawScope.crosshair(c: Offset, active: Boolean, sure: Boolean) {
    // Green: on a detected surface, so the point will be accurate.
    val color = if (active && sure) SnapColor else if (active) Color.White else Color.White.copy(alpha = 0.5f)
    drawCircle(color, 28f, c, style = Stroke(4f))
    drawLine(color, Offset(c.x - 14f, c.y), Offset(c.x + 14f, c.y), 3f)
    drawLine(color, Offset(c.x, c.y - 14f), Offset(c.x, c.y + 14f), 3f)
}
