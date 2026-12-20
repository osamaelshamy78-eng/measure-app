package app.measure.geometry

import kotlin.math.PI
import kotlin.math.ceil

enum class Job { PAINT, TILES, WALLPAPER, SKIRTING }

enum class Surface { WALLS, FLOOR, CEILING }

/** Standard openings that need no paint or tiles. */
const val DOOR_WIDTH_M = 0.90
const val DOOR_M2 = DOOR_WIDTH_M * 2.10
const val WINDOW_M2 = 1.20 * 1.20

/** What there is to cover: a flat area, and the perimeter when it is a floor plan. */
data class CoverSource(
    val areaM2: Double,
    val perimeterM: Double?,
    /** Walls measured on their own, added to the rooms' walls. */
    val extraWallM2: Double = 0.0,
)

/** Several measurements covered in one go: rooms add up as rooms, single walls as walls. */
fun combine(sources: List<CoverSource>): CoverSource? {
    if (sources.isEmpty()) return null
    val (rooms, walls) = sources.partition { it.perimeterM != null }
    val wallM2 = walls.sumOf { it.areaM2 }
    if (rooms.isEmpty()) return CoverSource(wallM2, null)
    return CoverSource(rooms.sumOf { it.areaM2 }, rooms.sumOf { it.perimeterM!! }, wallM2 + rooms.sumOf { it.extraWallM2 })
}

/** [amount] is litres, pieces, m² or metres depending on the job; [packs] is what to buy. */
data class Need(val netSize: Double, val amount: Double, val packs: Int) {
    fun cost(pricePerPack: Double?): Double? = pricePerPack?.let { it * packs }
}

/** Reads what can be covered out of a saved or fresh measurement; null for a plain length. */
fun coverSource(type: String, segmentsM: List<Double>, totalM: Double, areaM2: Double?, assumedRectangle: Boolean): CoverSource? {
    if (areaM2 == null || areaM2 <= 0) return null
    val perimeter = when (type) {
        "ROOM" -> if (assumedRectangle) totalM * 2 else totalM
        "CALC_RECT" -> segmentsM.sum() * 2
        "CALC_TRIANGLE" -> segmentsM.sum()
        "CALC_CIRCLE" -> segmentsM.firstOrNull()?.let { it * PI }
        else -> null
    }
    return CoverSource(areaM2, perimeter)
}

/** The area to cover after taking out doors, windows and anything else. Never negative. */
fun netArea(source: CoverSource, surface: Surface, heightM: Double, doors: Int, windows: Int, otherM2: Double): Double {
    val perimeter = source.perimeterM
    val gross = if (perimeter != null && surface == Surface.WALLS) perimeter * heightM + source.extraWallM2 else source.areaM2
    val openings = if (perimeter == null || surface == Surface.WALLS) doors * DOOR_M2 + windows * WINDOW_M2 else 0.0
    return (gross - openings - otherM2).coerceAtLeast(0.0)
}

private fun packs(x: Double): Int = ceil(x - 1e-9).toInt()

fun paintNeed(netM2: Double, coats: Double, m2PerLitre: Double, canLitres: Double, wastePct: Double): Need? {
    if (coats <= 0 || m2PerLitre <= 0 || canLitres <= 0 || wastePct < 0) return null
    val litres = netM2 * coats / m2PerLitre * (1 + wastePct / 100)
    return Need(netM2, litres, packs(litres / canLitres))
}

fun tileNeed(netM2: Double, widthCm: Double, heightCm: Double, perBox: Double, wastePct: Double): Need? {
    if (widthCm <= 0 || heightCm <= 0 || perBox < 1 || wastePct < 0) return null
    val pieces = packs(netM2 * (1 + wastePct / 100) / (widthCm * heightCm / 10_000))
    return Need(netM2, pieces.toDouble(), packs(pieces / perBox))
}

fun wallpaperNeed(netM2: Double, rollWidthM: Double, rollLengthM: Double, wastePct: Double): Need? {
    if (rollWidthM <= 0 || rollLengthM <= 0 || wastePct < 0) return null
    val m2 = netM2 * (1 + wastePct / 100)
    return Need(netM2, m2, packs(m2 / (rollWidthM * rollLengthM)))
}

fun skirtingNeed(perimeterM: Double, doors: Int, pieceM: Double, wastePct: Double): Need? {
    if (pieceM <= 0 || wastePct < 0) return null
    val net = (perimeterM - doors * DOOR_WIDTH_M).coerceAtLeast(0.0)
    val metres = net * (1 + wastePct / 100)
    return Need(net, metres, packs(metres / pieceM))
}
