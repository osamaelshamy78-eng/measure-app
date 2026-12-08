package app.measure.geometry

import java.util.Locale
import kotlin.math.floor

/** Long side of an ID-1 card (bank card, national ID): ISO/IEC 7810. */
const val CARD_LENGTH_MM = 85.60

enum class TickKind { MM, HALF_CM, CM }

data class Tick(val mm: Int, val px: Double, val kind: TickKind)

/**
 * On-screen ruler. [dpi] is the screen's physical pixel density along the ruler;
 * [calibration] corrects phones that report it wrongly (1.0 = trust the phone).
 */
class Ruler(val dpi: Double, val calibration: Double = 1.0) {
    val pxPerMm: Double get() = dpi / 25.4 * calibration

    fun mm(px: Double): Double = px / pxPerMm

    fun px(mm: Double): Double = mm * pxPerMm

    /** One tick per millimetre from 0 up to [lengthPx]. */
    fun ticks(lengthPx: Double): List<Tick> {
        val count = floor(mm(lengthPx)).toInt()
        return (0..count).map { i ->
            val kind = when {
                i % 10 == 0 -> TickKind.CM
                i % 5 == 0 -> TickKind.HALF_CM
                else -> TickKind.MM
            }
            Tick(i, px(i.toDouble()), kind)
        }
    }

    companion object {
        /**
         * The correction that makes [knownMm] span [measuredPx]; null when it is more than
         * 30% off the phone's own figure, which means the card was not lined up.
         */
        fun calibrationFor(measuredPx: Double, dpi: Double, knownMm: Double): Double? {
            if (measuredPx <= 0 || dpi <= 0 || knownMm <= 0) return null
            val factor = measuredPx / (knownMm * dpi / 25.4)
            return factor.takeIf { it in 0.7..1.3 }
        }
    }
}

fun formatMm(mm: Double): String = String.format(Locale.US, "%.0f", mm)

fun formatCm(mm: Double): String = String.format(Locale.US, "%.1f", mm / 10)
