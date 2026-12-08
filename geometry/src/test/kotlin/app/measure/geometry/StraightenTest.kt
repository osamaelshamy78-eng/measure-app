package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class StraightenTest {
    private val floor = Plane(Vec3.ZERO, Vec3.UP)
    private val wall = Plane(Vec3.ZERO, Vec3(0.0, 0.0, 1.0))

    @Test fun floorEndIsWhereTheUserAims() =
        assertVec(Vec3(1.0, 0.0, 0.3), straighten(Vec3.ZERO, Vec3(1.0, 0.0, 0.3), floor))

    @Test fun pointAboveTheFloorDropsOntoIt() =
        assertVec(Vec3(1.0, 0.0, 0.0), straighten(Vec3.ZERO, Vec3(1.0, 0.4, 0.0), floor))

    @Test fun wallLineThreeDegreesOffVerticalSnapsToVertical() {
        val a = Math.toRadians(3.0)
        assertVec(Vec3(0.0, 2.0, 0.0), straighten(Vec3.ZERO, Vec3(sin(a) * 2, cos(a) * 2, 0.0), wall))
    }

    @Test fun wallLineTenDegreesOffVerticalIsNotSnapped() {
        val a = Math.toRadians(10.0)
        val target = Vec3(sin(a) * 2, cos(a) * 2, 0.0)
        assertVec(target, straighten(Vec3.ZERO, target, wall))
    }

    @Test fun downwardWallLineSnapsToDownwardVertical() {
        val a = Math.toRadians(2.0)
        val end = straighten(Vec3(0.0, 2.0, 0.0), Vec3(sin(a) * 0.5, 2.0 - cos(a) * 0.5, 0.0), wall)
        assertVec(Vec3(0.0, 1.5, 0.0), end)
    }

    @Test fun floorLinesAreNotAxisSnapped() {
        val d = Vec3(1.0, 0.0, 0.05).normalized()
        assertEquals(d, snapToAxis(d, floor))
    }
}
