package app.measure.geometry

import java.util.Locale

enum class LengthUnit(val perMetre: Double, internal val decimals: Int) {
    MM(1000.0, 0), CM(100.0, 0), M(1.0, 2), INCH(39.3700787, 2), FT(3.2808399, 2);

    fun fromMetres(m: Double) = m * perMetre
    fun toMetres(v: Double) = v / perMetre
}

enum class AreaUnit(val m2PerUnit: Double, internal val decimals: Int) {
    M2(1.0, 2), CM2(0.0001, 0), FT2(0.09290304, 2), QIRAT(175.035, 3), FEDDAN(4200.83, 3);

    fun fromM2(m2: Double) = m2 / m2PerUnit
    fun toM2(v: Double) = v * m2PerUnit
}

/** Always Western digits and a dot, whatever the phone's locale. */
fun formatLength(m: Double, unit: LengthUnit): String =
    String.format(Locale.US, "%.${unit.decimals}f", unit.fromMetres(m))

fun formatArea(m2: Double, unit: AreaUnit): String =
    String.format(Locale.US, "%.${unit.decimals}f", unit.fromM2(m2))

/**
 * Reads a number typed by the user: Western, Arabic-Indic (٠-٩) or Persian (۰-۹) digits,
 * with '.', ',' or '٫' as the decimal separator. Returns null for anything else.
 */
fun parseUserNumber(text: String): Double? {
    val normalized = buildString {
        for (ch in text.trim()) {
            append(
                when (ch) {
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    ',', '٫' -> '.'
                    else -> ch
                },
            )
        }
    }
    if (!Regex("""\d+(\.\d*)?|\.\d+""").matches(normalized)) return null
    return normalized.toDoubleOrNull()
}
