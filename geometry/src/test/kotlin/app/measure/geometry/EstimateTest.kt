package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EstimateTest {
    private val floor = Plane(Vec3.ZERO, Vec3.UP)

    @Test fun estimateSlidesAlongTheLineOfSightOntoTheSurface() {
        // Aimed at (0,0,0) from 2 m, but depth said 10 % too near.
        val eye = Vec3(0.0, 1.2, 1.6)
        assertVec(Vec3.ZERO, refineAlongSight(eye, eye * 0.1, floor)!!)
    }

    @Test fun aSurfaceFarFromTheEstimateIsIgnored() {
        val eye = Vec3(0.0, 1.2, 1.6)
        assertNull(refineAlongSight(eye, eye * 0.5, floor))
    }

    @Test fun nearlyLevelAndUprightNormalsAreStraightened() {
        assertVec(Vec3.UP, tidyNormal(Vec3(0.2, 1.0, -0.1)))
        assertEquals(0.0, tidyNormal(Vec3(1.0, 0.2, 0.0)).y, 1e-9)
    }

    @Test fun lookingDownMeansFloorAndLookingAheadMeansWall() {
        assertVec(Vec3.UP, guessSurface(Vec3.ZERO, Ray(Vec3.UP, Vec3(0.0, -0.8, -0.6))).normal)
        assertTrue(guessSurface(Vec3.ZERO, Ray(Vec3.UP, Vec3(0.0, 0.0, -1.0))).isVertical())
    }
}
