package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitsTest {
    @Test fun metresTwoDecimals() = assertEquals("1.23", formatLength(1.234, LengthUnit.M))
    @Test fun centimetresWhole() = assertEquals("123", formatLength(1.234, LengthUnit.CM))
    @Test fun millimetresWhole() = assertEquals("1234", formatLength(1.234, LengthUnit.MM))
    @Test fun feetTwoDecimals() = assertEquals("3.28", formatLength(1.0, LengthUnit.FT))
    @Test fun oneFeddan() = assertEquals("1.000", formatArea(4200.83, AreaUnit.FEDDAN))
    @Test fun twoQirat() = assertEquals("2.000", formatArea(175.035 * 2, AreaUnit.QIRAT))
    @Test fun squareMetresTwoDecimals() = assertEquals("12.35", formatArea(12.3456, AreaUnit.M2))
    @Test fun formattingIgnoresLocaleDigits() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ar-EG"))
            assertEquals("1.23", formatLength(1.234, LengthUnit.M))
        } finally {
            java.util.Locale.setDefault(old)
        }
    }
    @Test fun lengthToMetresRoundTrips() = assertEquals(2.5, LengthUnit.CM.toMetres(250.0), 1e-12)
}
