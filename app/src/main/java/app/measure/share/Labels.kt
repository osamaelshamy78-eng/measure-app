package app.measure.share

import android.content.Context
import app.measure.R
import app.measure.data.EstimateEntity
import app.measure.data.MeasurementEntity
import app.measure.data.SegmentsCodec
import app.measure.geometry.AreaUnit
import app.measure.geometry.Job
import app.measure.geometry.LengthUnit
import app.measure.geometry.formatArea
import app.measure.geometry.formatLength
import app.measure.geometry.formatMm
import app.measure.settings.UnitPrefs
import java.text.DateFormat
import java.util.Date
import java.util.Locale

fun lengthUnitRes(unit: LengthUnit): Int = when (unit) {
    LengthUnit.MM -> R.string.unit_MM
    LengthUnit.CM -> R.string.unit_CM
    LengthUnit.M -> R.string.unit_M
    LengthUnit.INCH -> R.string.unit_INCH
    LengthUnit.FT -> R.string.unit_FT
}

fun areaUnitRes(unit: AreaUnit): Int = when (unit) {
    AreaUnit.M2 -> R.string.unit_M2
    AreaUnit.CM2 -> R.string.unit_CM2
    AreaUnit.FT2 -> R.string.unit_FT2
    AreaUnit.QIRAT -> R.string.unit_QIRAT
    AreaUnit.FEDDAN -> R.string.unit_FEDDAN
}

fun modeRes(type: String): Int? = when (type) {
    "LENGTH" -> R.string.mode_LENGTH
    "ROOM" -> R.string.mode_ROOM
    "WALL" -> R.string.mode_WALL
    "CALC_RECT" -> R.string.mode_CALC_RECT
    "CALC_TRIANGLE" -> R.string.mode_CALC_TRIANGLE
    "CALC_CIRCLE" -> R.string.mode_CALC_CIRCLE
    "CALC_TRAPEZOID" -> R.string.mode_CALC_TRAPEZOID
    "RULER" -> R.string.mode_RULER
    else -> null
}

fun jobRes(job: Job): Int = when (job) {
    Job.PAINT -> R.string.job_paint
    Job.TILES -> R.string.job_tiles
    Job.WALLPAPER -> R.string.job_wallpaper
    Job.SKIRTING -> R.string.job_skirting
}

fun packRes(job: Job): Int = when (job) {
    Job.PAINT -> R.string.pack_paint
    Job.TILES -> R.string.pack_tiles
    Job.WALLPAPER -> R.string.pack_wallpaper
    Job.SKIRTING -> R.string.pack_skirting
}

/** What each side of a [type] is called. */
fun sideLabel(c: Context, type: String, i: Int): String = when {
    type == "WALL" && i == 0 -> c.getString(R.string.result_width)
    type == "WALL" && i == 1 -> c.getString(R.string.result_height)
    type == "CALC_CIRCLE" -> c.getString(R.string.calc_diameter_label)
    type == "CALC_TRAPEZOID" && i == 2 -> c.getString(R.string.result_height)
    else -> c.getString(R.string.result_side, "${i + 1}")
}

fun formatMoney(v: Double): String = String.format(Locale.US, "%,.2f", v)

fun formatPlain(v: Double): String =
    if (v == Math.rint(v)) String.format(Locale.US, "%.0f", v) else String.format(Locale.US, "%.1f", v)

fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** Text for sharing outside Compose, in the app's language and the user's units. */
class Labels(private val c: Context, prefs: UnitPrefs) {
    private val lengthUnit = prefs.lengthUnit
    private val areaUnit = prefs.areaUnit
    private val currency = prefs.currency ?: c.getString(R.string.default_currency)

    fun length(m: Double) = "${formatLength(m, lengthUnit)} ${c.getString(lengthUnitRes(lengthUnit))}"
    fun area(m2: Double) = "${formatArea(m2, areaUnit)} ${c.getString(areaUnitRes(areaUnit))}"
    fun money(v: Double) = "${formatMoney(v)} $currency"
    fun type(t: String) = modeRes(t)?.let(c::getString) ?: t
    fun text(id: Int) = c.getString(id)

    fun main(e: MeasurementEntity): String = when {
        e.areaM2 != null -> area(e.areaM2)
        e.type == "RULER" -> "${formatMm(e.totalM * 1000)} ${c.getString(R.string.unit_mm_short)}"
        else -> length(e.totalM)
    }

    fun sides(e: MeasurementEntity): List<Pair<String, String>> =
        SegmentsCodec.decode(e.segmentsJson).mapIndexed { i, s -> sideLabel(c, e.type, i) to length(s) }

    fun estimate(e: EstimateEntity): Pair<String, String> {
        val job = Job.valueOf(e.job)
        return "${c.getString(jobRes(job))} · ${e.place}" to c.getString(R.string.pack_count, "${e.packs}", c.getString(packRes(job)))
    }

    fun summary(e: MeasurementEntity): String =
        (listOf("${e.name}: ${main(e)}") + sides(e).map { "${it.first}: ${it.second}" }).joinToString("\n")
}
