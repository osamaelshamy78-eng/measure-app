package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class LineLockTest {
    private val floor = Plane(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 1.0, 0.0))
    private val wall = Plane(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 0.0, 1.0))

    @Test fun shakyHandStaysOnTheLockedLine() {
        val lock = LineLock(Vec3(0.0, 0.0, 0.0), floor)
        lock.update(Vec3(0.3, 0.0, 0.0))
        assertTrue(lock.isLocked)
        assertVec(Vec3(1.0, 0.0, 0.0), lock.update(Vec3(1.0, 0.0, 0.05)))
        assertVec(Vec3(1.5, 0.0, 0.0), lock.update(Vec3(1.5, 0.0, -0.08)))
        assertVec(Vec3(1.2, 0.0, 0.0), lock.update(Vec3(1.2, 0.04, 0.03)))
    }

    @Test fun notLockedBeforeLockDistance() {
        val lock = LineLock(Vec3(0.0, 0.0, 0.0), floor)
        lock.update(Vec3(0.1, 0.0, 0.05))
        assertFalse(lock.isLocked)
    }

    @Test fun movingBackwardsPastStartClampsToStart() {
        val start = Vec3(0.0, 0.0, 0.0)
        val lock = LineLock(start, floor)
        lock.update(Vec3(0.3, 0.0, 0.0))
        assertVec(start, lock.update(Vec3(-0.5, 0.0, 0.0)))
    }

    @Test fun wallLineThreeDegreesOffVerticalSnapsToVertical() {
        val lock = LineLock(Vec3(0.0, 0.0, 0.0), wall)
        val a = Math.toRadians(3.0)
        lock.update(Vec3(sin(a) * 0.5, cos(a) * 0.5, 0.0))
        assertVec(Vec3(0.0, 1.0, 0.0), lock.direction!!)
    }

    @Test fun wallLineTenDegreesOffVerticalIsNotSnapped() {
        val lock = LineLock(Vec3(0.0, 0.0, 0.0), wall)
        val a = Math.toRadians(10.0)
        lock.update(Vec3(sin(a) * 0.5, cos(a) * 0.5, 0.0))
        assertVec(Vec3(sin(a), cos(a), 0.0), lock.direction!!)
    }

    @Test fun downwardWallLineSnapsToDownwardVertical() {
        val lock = LineLock(Vec3(0.0, 2.0, 0.0), wall)
        val a = Math.toRadians(2.0)
        lock.update(Vec3(sin(a) * 0.5, 2.0 - cos(a) * 0.5, 0.0))
        assertVec(Vec3(0.0, -1.0, 0.0), lock.direction!!)
    }

    @Test fun floorLinesAreNotAxisSnapped() {
        val d = Vec3(1.0, 0.0, 0.05).normalized()
        assertEquals(d, snapToAxis(d, floor))
    }
}
