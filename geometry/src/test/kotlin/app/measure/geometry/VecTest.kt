package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VecTest {
    private val floor = Plane(Vec3(0.0, 0.0, 0.0), Vec3(0.0, 1.0, 0.0))

    @Test fun crossOfXAndYIsZ() {
        assertEquals(Vec3(0.0, 0.0, 1.0), Vec3(1.0, 0.0, 0.0).cross(Vec3(0.0, 1.0, 0.0)))
    }

    @Test fun rayPointingDownHitsFloorBelowIt() {
        val p = rayPlane(Ray(Vec3(1.0, 2.0, 2.0), Vec3(0.0, -1.0, 0.0)), floor)!!
        assertVec(Vec3(1.0, 0.0, 2.0), p)
    }

    @Test fun rayParallelToPlaneMissesIt() {
        assertNull(rayPlane(Ray(Vec3(0.0, 1.0, 0.0), Vec3(1.0, 0.0, 0.0)), floor))
    }

    @Test fun planeBehindRayIsNotHit() {
        assertNull(rayPlane(Ray(Vec3(0.0, 1.0, 0.0), Vec3(0.0, 1.0, 0.0)), floor))
    }

    @Test fun projectDropsPointOntoPlane() {
        assertVec(Vec3(1.0, 0.0, 3.0), floor.project(Vec3(1.0, 0.7, 3.0)))
    }
}

fun assertVec(expected: Vec3, actual: Vec3, eps: Double = 1e-9) {
    assertEquals("x", expected.x, actual.x, eps)
    assertEquals("y", expected.y, actual.y, eps)
    assertEquals("z", expected.z, actual.z, eps)
}
