package app.measure.geometry

import app.measure.geometry.measure.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialsTest {
    private val room = CoverSource(12.0, 14.0)

    @Test fun roomWallsUsePerimeterTimesHeightLessOpenings() {
        // 14 m x 3 m = 42, less one door (1.89) and two windows (2.88)
        assertEquals(37.23, netArea(room, Surface.WALLS, 3.0, 1, 2, 0.0), 1e-9)
    }

    @Test fun doorsDoNotShrinkTheFloor() = assertEquals(12.0, netArea(room, Surface.FLOOR, 3.0, 2, 2, 0.0), 1e-9)

    @Test fun aSingleWallIsUsedAsItIs() =
        assertEquals(8.96 - 1.44, netArea(CoverSource(8.96, null), Surface.WALLS, 3.0, 0, 1, 0.0), 1e-9)

    @Test fun netAreaIsNeverNegative() = assertEquals(0.0, netArea(CoverSource(1.0, null), Surface.WALLS, 3.0, 3, 0, 0.0), 0.0)

    @Test fun paintIsRoundedUpToWholeCans() {
        val n = paintNeed(40.0, 2.0, 10.0, 4.0, 10.0)!!
        assertEquals(8.8, n.amount, 1e-9)
        assertEquals(3, n.packs)
        assertEquals(360.0, n.cost(120.0)!!, 1e-9)
        assertNull(n.cost(null))
    }

    @Test fun exactCansDoNotRoundUp() = assertEquals(2, paintNeed(40.0, 2.0, 10.0, 4.0, 0.0)!!.packs)

    @Test fun tilesCountPiecesThenBoxes() {
        val n = tileNeed(12.0, 60.0, 60.0, 4.0, 10.0)!! // 13.2 / 0.36 = 36.7
        assertEquals(37.0, n.amount, 0.0)
        assertEquals(10, n.packs)
    }

    @Test fun wallpaperAndSkirting() {
        assertEquals(9, wallpaperNeed(40.0, 0.53, 10.0, 15.0)!!.packs)
        val s = skirtingNeed(14.0, 1, 2.4, 0.0)!!
        assertEquals(13.1, s.amount, 1e-9)
        assertEquals(6, s.packs)
    }

    @Test fun nonsenseInputsGiveNothing() {
        assertNull(paintNeed(10.0, 2.0, 0.0, 4.0, 10.0))
        assertNull(tileNeed(10.0, 60.0, 60.0, 0.0, 10.0))
        assertNull(wallpaperNeed(10.0, 0.5, 10.0, -1.0))
    }

    @Test fun sourcesKnowTheirPerimeter() {
        assertEquals(14.0, coverSource("ROOM", listOf(4.0, 3.0), 7.0, 12.0, true)!!.perimeterM!!, 1e-9)
        assertEquals(14.0, coverSource("ROOM", listOf(4.0, 3.0, 4.0, 3.0), 14.0, 12.0, false)!!.perimeterM!!, 1e-9)
        assertNull(coverSource("WALL", listOf(3.2, 2.8), 6.0, 8.96, false)!!.perimeterM)
        assertNull(coverSource("LENGTH", listOf(3.0), 3.0, null, false))
    }

    @Test fun aProjectAddsUpRoomsAndSingleWalls() {
        val all = combine(listOf(room, CoverSource(20.0, 18.0), CoverSource(9.0, null)))!!
        assertEquals(CoverSource(32.0, 32.0, 9.0), all)
        assertEquals(32.0 * 3 + 9 - DOOR_M2, netArea(all, Surface.WALLS, 3.0, 1, 0, 0.0), 1e-9)
        assertEquals(32.0, netArea(all, Surface.FLOOR, 3.0, 1, 0, 0.0), 1e-9)
        assertEquals(CoverSource(15.0, null), combine(listOf(CoverSource(9.0, null), CoverSource(6.0, null))))
        assertNull(combine(emptyList()))
    }

    @Test fun extraShapes() {
        assertEquals(Math.PI, circleArea(2.0)!!, 1e-12)
        assertEquals(10.0, trapezoidArea(4.0, 6.0, 2.0)!!, 1e-12)
        assertEquals(24.0, boxVolume(4.0, 3.0, 2.0)!!, 1e-12)
        assertNull(circleArea(0.0))
    }

    @Test fun levelFlatAndUpright() {
        assertTrue(tiltOf(0.0, 0.0, 9.81)!!.let { it.flat && it.isLevel })
        assertEquals(10.0, tiltOf(9.81 * Math.sin(Math.toRadians(10.0)), 0.0, 9.81 * Math.cos(Math.toRadians(10.0)))!!.angle, 1e-6)
        val lean = tiltOf(9.81 * Math.sin(Math.toRadians(3.0)), 9.81 * Math.cos(Math.toRadians(3.0)), 0.0)!!
        assertEquals(3.0, lean.angle, 1e-6)
        assertTrue(!lean.flat)
        // On its side the long edge is the level.
        assertEquals(0.0, tiltOf(9.81, 0.0, 0.0)!!.angle, 1e-6)
        assertNull(tiltOf(0.0, 0.0, 0.0))
    }

    @Test fun floorPlanIsNotMirrored() {
        val floor = Plane(Vec3.ZERO, Vec3.UP)
        // Seen from above with -z up the page: go right (+x), then up the page (-z).
        val o = outlineOf(listOf(Vec3(1.0, 0.0, 1.0), Vec3(5.0, 0.0, 1.0), Vec3(5.0, 0.0, -2.0)), floor)
        assertEquals(4.0, o[1].x, 1e-9); assertEquals(0.0, o[1].y, 1e-9)
        assertEquals(4.0, o[2].x, 1e-9); assertEquals(3.0, o[2].y, 1e-9)
        assertEquals(listOf(4.0, 3.0, 4.0, 3.0), assumedRectangleOutline(o).sideLengths())
    }

    @Test fun roomResultCarriesItsPlan() {
        val s = MeasureSession(Mode.ROOM)
        val floor = Plane(Vec3.ZERO, Vec3.UP)
        listOf(Vec3(0.0, 0.0, 0.0), Vec3(4.0, 0.0, 0.0), Vec3(4.0, 0.0, 3.0), Vec3(0.0, 0.0, 3.0)).forEach {
            s.onFrame(FrameInput(true, Hit(it, floor), Ray(it + Vec3.UP, -Vec3.UP), emptyList())); s.place()
        }
        val r = s.result()!!
        assertEquals(4, r.outline.size)
        r.outline.sideLengths().zip(r.segmentsM).forEach { (a, b) -> assertEquals(b, a, 1e-9) }
    }
}
