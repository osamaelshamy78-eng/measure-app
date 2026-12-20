package app.measure.data

import app.measure.geometry.P2
import app.measure.geometry.rectangleOutline

/** Stores a drawn shape as "x,y;x,y" in metres. */
object OutlineCodec {
    fun encode(outline: List<P2>): String? =
        outline.takeIf { it.size >= 3 }?.joinToString(";") { "${it.x},${it.y}" }

    fun decode(text: String?): List<P2> = text.orEmpty().split(";").mapNotNull { pair ->
        val xy = pair.split(",").mapNotNull { it.toDoubleOrNull() }
        if (xy.size == 2) P2(xy[0], xy[1]) else null
    }
}

/** The shape to draw for a saved row, including rectangles saved before drawings were stored. */
fun MeasurementEntity.shape(): List<P2> {
    val stored = OutlineCodec.decode(outline)
    if (stored.size >= 3) return stored
    val sides = SegmentsCodec.decode(segmentsJson)
    val rectangle = type == "WALL" || type == "CALC_RECT" || (type == "ROOM" && assumedRectangle)
    return if (rectangle && sides.size >= 2) rectangleOutline(sides[0], sides[1]) else emptyList()
}
