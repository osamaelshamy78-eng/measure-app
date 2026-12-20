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
        assertNull(refineAlongSight(eye, eye * 0.6, floor))
    }

    @Test fun nearlyLevelAndUprightNormalsAreStraightened() {
        assertVec(Vec3.UP, tidyNormal(Vec3(0.2, 1.0, -0.1)))
        assertEquals(0.0, tidyNormal(Vec3(1.0, 0.2, 0.0)).y, 1e-9)
    }

    private fun ray(eye: Vec3, at: Vec3) = Ray(eye, (at - eye).normalized())

    /** Floor points with [noise] m of height error, plus wild readings like the ones ARCore gives early on. */
    private fun cloud(r: java.util.Random, eye: Vec3, at: Vec3, good: Int, wild: Int, noise: Double = 0.015): List<Vec3> =
        List(good) {
            Vec3(at.x + r.nextGaussian() * 0.3, r.nextGaussian() * noise, at.z + r.nextGaussian() * 0.3)
        } + List(wild) {
            val d = (at - eye).normalized()
            val spread = Vec3(d.x + r.nextGaussian() * 0.1, d.y + r.nextGaussian() * 0.1, d.z + r.nextGaussian() * 0.1)
            eye + spread.normalized() * (0.3 + r.nextDouble() * 12)
        }

    // Regression (owner's screenshot): about half a metre along a cupboard was shown as 11.09 m.
    @Test fun halfAMetreOnTheFloorIsNeverMetresOff() {
        val r = java.util.Random(7)
        var measured = 0
        repeat(500) {
            val eye = Vec3(r.nextGaussian() * 0.1, 1.2 + r.nextDouble() * 0.4, 1.3)
            val a = Vec3(-0.25, 0.0, 0.0)
            val b = Vec3(0.25, 0.0, 0.0)
            val ends = listOf(a, b).map { p ->
                levelUnderAim(ray(eye, p), cloud(r, eye, p, good = 30, wild = 20))?.let { rayPlane(ray(eye, p), it) }
            }
            if (ends.all { it != null }) {
                measured++
                val length = ends[0]!!.distanceTo(ends[1]!!)
                assertTrue("0.50 m was measured as $length", length in 0.45..0.55)
            }
        }
        assertTrue("only $measured of 500 could be measured", measured > 450)
    }

    @Test fun wildReadingsAloneAreNotASurface() {
        val r = java.util.Random(3)
        val eye = Vec3(0.0, 1.4, 1.3)
        val believed = (1..300).count { levelUnderAim(ray(eye, Vec3.ZERO), cloud(r, eye, Vec3.ZERO, 0, 30)) != null }
        assertTrue("$believed of 300 random clouds were believed", believed <= 6)
    }

    @Test fun aReadingTenMetresAwayIsNotBelieved() {
        val eye = Vec3(0.0, 1.4, 1.3)
        val r = ray(eye, Vec3.ZERO)
        assertTrue(plausibleEstimate(r, Vec3.ZERO))
        assertTrue(!plausibleEstimate(r, eye + r.dir * 11.0))
        // Through the floor: 2.5 m below a hand-held phone.
        assertTrue(!plausibleEstimate(r, eye + r.dir * 3.5))
    }

    @Test fun lookingAheadIsNotAFloor() {
        val eye = Vec3(0.0, 1.4, 0.0)
        assertNull(levelUnderAim(Ray(eye, Vec3(0.0, 0.0, -1.0)), List(50) { Vec3(0.0, 0.0, -2.0) }))
    }

    // Whatever the surface is: a slanted board, a sofa side, a wall with a few marks on it.
    @Test fun anySlantOfSurfaceIsMeasuredWithoutKnowingWhatItIs() {
        val r = java.util.Random(11)
        var measured = 0
        repeat(300) {
            val normal = Vec3(r.nextGaussian() * 0.4, r.nextGaussian() * 0.4, 1.0).normalized()
            val surface = Plane(Vec3(0.0, 1.0, -1.5), normal)
            val eye = Vec3(0.0, 1.2, 0.2)
            fun on(x: Double, y: Double) = rayPlane(ray(eye, Vec3(x, y, -1.5)), surface)!!
            val cloud = List(60) { on(r.nextGaussian() * 0.4, 1.0 + r.nextGaussian() * 0.4) + normal * (r.nextGaussian() * 0.006) } +
                List(30) { eye + Vec3(r.nextGaussian() * 0.3, r.nextGaussian() * 0.3, -1.0).normalized() * (0.4 + r.nextDouble() * 6) }
            val a = on(-0.3, 1.0); val b = on(0.3, 1.1)
            val ends = listOf(a, b).map { p -> planeUnderAim(ray(eye, p), cloud)?.let { rayPlane(ray(eye, p), it) } }
            if (ends.all { it != null }) {
                measured++
                val truth = a.distanceTo(b)
                val got = ends[0]!!.distanceTo(ends[1]!!)
                assertEquals(truth, got, truth * 0.15)
            }
        }
        assertTrue("only $measured of 300 could be measured", measured > 240)
    }

    @Test fun scatteredReadingsAreNotASurfaceAtAnySlant() {
        val r = java.util.Random(5)
        val eye = Vec3(0.0, 1.2, 0.0)
        val believed = (1..200).count {
            planeUnderAim(Ray(eye, Vec3(0.0, 0.0, -1.0)), List(60) {
                eye + Vec3(r.nextGaussian() * 0.3, r.nextGaussian() * 0.3, -1.0).normalized() * (0.4 + r.nextDouble() * 4)
            }) != null
        }
        assertEquals(0, believed)
    }
}
