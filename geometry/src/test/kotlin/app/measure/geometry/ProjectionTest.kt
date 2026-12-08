package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectionTest {
    private val identity = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

    // Column-major perspective, 90° fov, aspect 1, near 0.1, far 100.
    private val proj: FloatArray = run {
        val n = 0.1f; val f = 100f
        floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, -(f + n) / (f - n), -1f,
            0f, 0f, -2f * f * n / (f - n), 0f,
        )
    }

    @Test fun pointStraightAheadIsScreenCentre() {
        val s = worldToScreen(Vec3(0.0, 0.0, -1.0), identity, proj, 1000, 2000)
        assertTrue(s.visible)
        assertEquals(500f, s.x, 1e-3f)
        assertEquals(1000f, s.y, 1e-3f)
    }

    @Test fun pointUpAndRightMapsToUpperRight() {
        val s = worldToScreen(Vec3(0.5, 0.5, -1.0), identity, proj, 1000, 1000)
        assertEquals(750f, s.x, 1e-3f)
        assertEquals(250f, s.y, 1e-3f)
    }

    @Test fun pointBehindCameraIsNotVisible() {
        assertFalse(worldToScreen(Vec3(0.0, 0.0, 1.0), identity, proj, 1000, 1000).visible)
    }
}
