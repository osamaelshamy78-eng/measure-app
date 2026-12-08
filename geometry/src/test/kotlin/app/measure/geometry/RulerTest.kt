package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RulerTest {
    @Test fun pixelsPerMmFromDpi() = assertEquals(10.0, Ruler(254.0).pxPerMm, 1e-9)

    @Test fun calibrationScalesPixelsPerMm() = assertEquals(11.0, Ruler(254.0, 1.1).pxPerMm, 1e-9)

    @Test fun pixelsToMm() = assertEquals(73.0, Ruler(254.0).mm(730.0), 1e-9)

    @Test fun mmToPixels() = assertEquals(856.0, Ruler(254.0).px(85.6), 1e-9)

    @Test fun calibrationFromCard() {
        // The phone claims 254 dpi but the 85.6 mm card actually spans 941.6 px.
        val factor = Ruler.calibrationFor(measuredPx = 941.6, dpi = 254.0, knownMm = CARD_LENGTH_MM)!!
        assertEquals(1.1, factor, 1e-9)
        assertEquals(85.6, Ruler(254.0, factor).mm(941.6), 1e-9)
    }

    @Test fun absurdCalibrationIsRejected() {
        assertNull(Ruler.calibrationFor(measuredPx = 100.0, dpi = 254.0, knownMm = CARD_LENGTH_MM))
        assertNull(Ruler.calibrationFor(measuredPx = 0.0, dpi = 254.0, knownMm = CARD_LENGTH_MM))
    }

    @Test fun ticksEveryMmWithLongerHalfAndCentimetreMarks() {
        val ticks = Ruler(254.0).ticks(lengthPx = 205.0)
        assertEquals(21, ticks.size) // 0..20 mm
        assertEquals(TickKind.CM, ticks[0].kind)
        assertEquals(TickKind.MM, ticks[1].kind)
        assertEquals(TickKind.HALF_CM, ticks[5].kind)
        assertEquals(TickKind.CM, ticks[10].kind)
        assertEquals(100.0, ticks[10].px, 1e-9)
    }

    @Test fun rulerReadingFormats() {
        assertEquals("73", formatMm(73.4))
        assertEquals("7.3", formatCm(73.4))
    }
}
