package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AreaTest {
    private val floor = Plane(Vec3.ZERO, Vec3.UP)
    private fun pts(vararg xz: Double) = xz.toList().chunked(2).map { (x, z) -> Vec3(x, 0.0, z) }

    private val lShape = pts(0.0, 0.0, 4.0, 0.0, 4.0, 2.0, 2.0, 2.0, 2.0, 3.0, 0.0, 3.0)

    @Test fun rectangleArea12() = assertEquals(12.0, polygonArea(pts(0.0, 0.0, 4.0, 0.0, 4.0, 3.0, 0.0, 3.0), floor), 1e-9)
    @Test fun lShapeArea10() = assertEquals(10.0, polygonArea(lShape, floor), 1e-9)
    @Test fun skewedQuad() = assertEquals(12.15, polygonArea(pts(0.0, 0.0, 4.0, 0.0, 4.1, 3.0, 0.0, 3.0), floor), 1e-9)

    @Test fun pointsSlightlyOffThePlaneUseTheirProjection() {
        val raised = listOf(Vec3(0.0, 0.02, 0.0), Vec3(4.0, -0.01, 0.0), Vec3(4.0, 0.0, 3.0), Vec3(0.0, 0.03, 3.0))
        assertEquals(12.0, polygonArea(raised, floor), 1e-9)
    }

    @Test fun wallPolygonOnVerticalPlane() {
        val wall = Plane(Vec3.ZERO, Vec3(0.0, 0.0, 1.0))
        val r = listOf(Vec3(0.0, 0.0, 0.0), Vec3(3.2, 0.0, 0.0), Vec3(3.2, 2.8, 0.0), Vec3(0.0, 2.8, 0.0))
        assertEquals(8.96, polygonArea(r, wall), 1e-9)
    }

    @Test fun rectangleFromThreeCorners() =
        assertEquals(12.0, rectangleArea(Vec3(0.0, 0.0, 0.0), Vec3(4.0, 0.0, 0.0), Vec3(4.0, 0.0, 3.0)), 1e-9)

    @Test fun bowTieCrossesItself() = assertTrue(isSelfIntersecting(pts(0.0, 0.0, 4.0, 3.0, 4.0, 0.0, 0.0, 3.0), floor))
    @Test fun lShapeDoesNotCrossItself() = assertFalse(isSelfIntersecting(lShape, floor))
    @Test fun triangleDoesNotCrossItself() = assertFalse(isSelfIntersecting(pts(0.0, 0.0, 4.0, 0.0, 4.0, 3.0), floor))
}
