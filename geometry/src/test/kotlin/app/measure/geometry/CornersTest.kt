package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CornersTest {
    private val floor = Plane(Vec3.ZERO, Vec3.UP)
    private fun v(x: Double, z: Double) = Vec3(x, 0.0, z)

    // A 4 m x 3 m room: x from 0 to 4, z from 0 to 3.
    private val box = listOf(
        WallPlane(Plane(Vec3(0.0, 0.0, 0.0), Vec3(1.0, 0.0, 0.0)), Vec3(0.0, 1.0, 1.5), 1.5),
        WallPlane(Plane(Vec3(4.0, 0.0, 0.0), Vec3(-1.0, 0.0, 0.0)), Vec3(4.0, 1.0, 1.5), 1.5),
        WallPlane(Plane(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 0.0, 1.0)), Vec3(2.0, 1.0, 0.0), 2.0),
        WallPlane(Plane(Vec3(0.0, 0.0, 3.0), Vec3(0.0, 0.0, -1.0)), Vec3(2.0, 1.0, 3.0), 2.0),
    )

    @Test fun floorAndTwoWallsMeetAtTheCorner() {
        val c = intersect3(floor, Plane(Vec3.ZERO, Vec3(1.0, 0.0, 0.0)), Plane(Vec3.ZERO, Vec3(0.0, 0.0, 1.0)))!!
        assertVec(Vec3.ZERO, c)
    }

    @Test fun parallelWallsHaveNoCorner() {
        assertNull(intersect3(floor, Plane(Vec3.ZERO, Vec3(1.0, 0.0, 0.0)), Plane(Vec3(4.0, 0.0, 0.0), Vec3(-1.0, 0.0, 0.0))))
    }

    @Test fun boxRoomHasExactlyItsFourFloorCorners() {
        val corners = findCorners(floor, box)
        assertEquals(4, corners.size)
        for (expected in listOf(v(0.0, 0.0), v(4.0, 0.0), v(4.0, 3.0), v(0.0, 3.0))) {
            assertTrue("missing $expected in $corners", corners.any { it.distanceTo(expected) < 1e-9 })
        }
    }

    @Test fun wallsFarApartMakeNoCorner() {
        val a = WallPlane(Plane(Vec3.ZERO, Vec3(1.0, 0.0, 0.0)), Vec3(0.0, 1.0, 0.0), 1.0)
        val b = WallPlane(Plane(Vec3(0.0, 0.0, 10.0), Vec3(0.0, 0.0, 1.0)), Vec3(10.0, 1.0, 10.0), 1.0)
        assertTrue(findCorners(floor, listOf(a, b)).isEmpty())
    }

    @Test fun nearbyCornerIsFound() {
        assertVec(v(4.0, 0.0), nearestCorner(v(3.95, 0.0), listOf(v(4.0, 0.0), v(0.0, 0.0)))!!)
    }

    @Test fun farCornerIsIgnored() = assertNull(nearestCorner(v(3.88, 0.0), listOf(v(4.0, 0.0))))
}
