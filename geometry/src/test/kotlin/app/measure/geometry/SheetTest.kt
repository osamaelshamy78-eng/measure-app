package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetTest {
    private fun shot(dir: Vec3) = ShotView(FloatArray(16), FloatArray(16), 100, 200, Ray(Vec3(0.0, 1.0, 2.0), dir.normalized()))

    @Test fun bothEndsFitWithRoomAroundThem() {
        val a = Vec3(0.0, 0.0, 0.0)
        val b = Vec3(3.0, 0.2, 0.0)
        val s = sheetFor(listOf(a, b), listOf(shot(Vec3(-0.5, -0.6, -1.0)), shot(Vec3(0.5, -0.6, -1.0))))!!
        for (p in listOf(a, b)) {
            assertTrue(s.x(p) > 0.1 && s.x(p) < s.width - 0.1)
            assertTrue(s.y(p) > 0.1 && s.y(p) < s.height - 0.1)
        }
        assertTrue("left stays left", s.x(a) < s.x(b))
        assertTrue("higher is nearer the top", s.y(b) < s.y(a))
        // True to size: the distance on the sheet is the measured one.
        assertEquals(a.distanceTo(b), kotlin.math.hypot(s.x(b) - s.x(a), s.y(b) - s.y(a)), 1e-9)
    }

    @Test fun aWallIsShownStraightOn() {
        val s = sheetFor(listOf(Vec3.ZERO, Vec3(3.0, 0.0, 0.0), Vec3(3.0, 2.8, 0.0)), listOf(shot(Vec3(0.4, 0.2, -1.0))))!!
        assertEquals(3.0, s.x(Vec3(3.0, 0.0, 0.0)) - s.x(Vec3.ZERO), 1e-9)
        assertEquals(2.8, s.y(Vec3.ZERO) - s.y(Vec3(0.0, 2.8, 0.0)), 1e-9)
    }

    @Test fun nothingToShowWithoutPictures() = assertNull(sheetFor(listOf(Vec3.ZERO, Vec3.UP), emptyList()))
}
