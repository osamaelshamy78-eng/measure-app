package app.measure.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SegmentsCodecTest {
    @Test fun roundTrips() {
        val s = listOf(1.0, 2.5, 0.01)
        assertEquals(s, SegmentsCodec.decode(SegmentsCodec.encode(s)))
    }

    @Test fun emptyRoundTrips() = assertEquals(emptyList<Double>(), SegmentsCodec.decode(SegmentsCodec.encode(emptyList())))
}
