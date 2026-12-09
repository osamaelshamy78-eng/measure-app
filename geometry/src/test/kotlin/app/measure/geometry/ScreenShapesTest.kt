package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ScreenShapesTest {
    @Test fun thickSegmentIsTwoTrianglesInDeviceCoordinates() {
        val v = thickSegment(100f, 500f, 900f, 500f, widthPx = 10f, width = 1000, height = 1000)
        assertEquals(12, v.size) // 6 vertices x (x, y)
        val xs = v.filterIndexed { i, _ -> i % 2 == 0 }
        val ys = v.filterIndexed { i, _ -> i % 2 == 1 }
        assertEquals(-0.8f, xs.min(), 1e-5f)
        assertEquals(0.8f, xs.max(), 1e-5f)
        assertEquals(-0.01f, ys.min(), 1e-5f)
        assertEquals(0.01f, ys.max(), 1e-5f)
    }

    @Test fun screenTopIsDeviceTop() {
        val v = thickSegment(500f, 0f, 500f, 0f + 1f, widthPx = 2f, width = 1000, height = 1000)
        assertTrue(v.filterIndexed { i, _ -> i % 2 == 1 }.all { it > 0.99f })
    }

    @Test fun discVerticesStayWithinRadius() {
        val v = disc(500f, 500f, radiusPx = 20f, width = 1000, height = 1000, slices = 12)
        assertEquals(12 * 3 * 2, v.size)
        for (i in v.indices step 2) {
            val px = (v[i] + 1f) / 2f * 1000f
            val py = (1f - v[i + 1]) / 2f * 1000f
            assertTrue(hypot(px - 500f, py - 500f) <= 20.001f)
        }
    }
}
