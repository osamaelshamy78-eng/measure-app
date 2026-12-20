package app.measure.geometry.measure

import app.measure.geometry.Plane
import app.measure.geometry.Ray
import app.measure.geometry.Vec3
import app.measure.geometry.assertVec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasureSessionTest {
    private val floor = Plane(Vec3.ZERO, Vec3.UP)
    private val wall = Plane(Vec3.ZERO, Vec3(0.0, 0.0, 1.0))

    private fun frame(p: Vec3, plane: Plane = floor, tracking: Boolean = true, corners: List<Vec3> = emptyList()) =
        FrameInput(tracking, Hit(p, plane), Ray(p + plane.normal, -plane.normal), corners)

    private fun MeasureSession.at(x: Double, z: Double, corners: List<Vec3> = emptyList()): Preview =
        onFrame(frame(Vec3(x, 0.0, z), corners = corners))

    private fun MeasureSession.placeAt(x: Double, z: Double): PlaceResult {
        at(x, z)
        return place()
    }

    @Test fun shakyHandStillMeasuresAStraightSide() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        s.at(0.3, 0.0)
        s.at(1.0, 0.06)
        s.at(2.0, -0.05)
        assertEquals(PlaceResult.ADDED, s.place())
        // The end is where the crosshair is: a 5 cm sideways wobble at 2 m adds < 1 mm.
        assertEquals(2.0, s.result()!!.segmentsM.single(), 1e-3)
    }

    @Test fun liveLengthIsSmoothed() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        assertEquals(1.0, s.at(1.0, 0.0).liveLengthM!!, 1e-9)
        val p = s.at(2.0, 0.0)
        assertTrue(p.liveLengthM!! > 1.0 && p.liveLengthM!! < 2.0)
    }

    @Test fun lostTrackingBlocksPlacingButKeepsPoints() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        val p = s.onFrame(frame(Vec3(1.0, 0.0, 0.0), tracking = false))
        assertFalse(p.canPlace)
        assertEquals(Hint.TRACKING_POOR, p.hint)
        assertEquals(PlaceResult.BLOCKED, s.place())
        assertEquals(1, s.points.size)
        assertEquals(PlaceResult.ADDED, s.placeAt(1.0, 0.0))
        assertEquals(1.0, s.result()!!.totalM, 1e-9)
    }

    @Test fun noSurfaceAsksToMoveSlowly() {
        val p = MeasureSession(Mode.LENGTH).onFrame(FrameInput(true, null, null, emptyList()))
        assertEquals(Hint.MOVE_SLOWLY_TO_FIND_SURFACE, p.hint)
        assertFalse(p.canPlace)
    }

    @Test fun pointTooCloseIsRejected() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        assertEquals(PlaceResult.TOO_CLOSE, s.placeAt(0.005, 0.0))
        assertNull(s.result())
    }

    @Test fun snapsToNearbyCorner() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        val corner = Vec3(4.0, 0.0, 0.0)
        val p = s.at(3.95, 0.0, corners = listOf(corner))
        assertTrue(p.snappedToCorner)
        s.place()
        assertVec(corner, s.points.last())
    }

    @Test fun snapsToCornerTheUserAimsAtEvenWhenTheLockedLineIsSlightlyOff() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        s.at(0.3, 0.02) // the hand drifted 2 cm just as the direction locked
        val corner = Vec3(3.0, 0.0, 0.0)
        val p = s.at(3.0, 0.01, corners = listOf(corner))
        assertTrue(p.snappedToCorner)
        s.place()
        assertVec(corner, s.points.last())
    }

    @Test fun roomWithTwoSidesAssumesRectangle() {
        val s = MeasureSession(Mode.ROOM)
        s.placeAt(0.0, 0.0); s.placeAt(4.0, 0.0); s.placeAt(4.0, 3.0)
        val r = s.result()!!
        assertEquals(12.0, r.areaM2!!, 1e-9)
        assertTrue(r.assumedRectangle)
    }

    @Test fun closedLShapedRoomUsesTrueArea() {
        val s = MeasureSession(Mode.ROOM)
        listOf(0.0 to 0.0, 4.0 to 0.0, 4.0 to 2.0, 2.0 to 2.0, 2.0 to 3.0, 0.0 to 3.0).forEach { (x, z) -> s.placeAt(x, z) }
        val p = s.at(0.0, 0.05)
        assertTrue(p.closing)
        assertEquals(PlaceResult.CLOSED, s.place())
        assertTrue(s.isClosed)
        val r = s.result()!!
        assertEquals(10.0, r.areaM2!!, 1e-9)
        assertFalse(r.assumedRectangle)
        assertEquals(6, r.segmentsM.size)
        assertEquals(14.0, r.totalM, 1e-9)
        assertNull(r.warning)
    }

    @Test fun roomStopsAcceptingPointsOnceClosed() {
        val s = MeasureSession(Mode.ROOM)
        listOf(0.0 to 0.0, 4.0 to 0.0, 4.0 to 3.0).forEach { (x, z) -> s.placeAt(x, z) }
        s.at(0.0, 0.05); s.place()
        assertFalse(s.at(2.0, 2.0).canPlace)
    }

    @Test fun bowTieRoomIsFlagged() {
        val s = MeasureSession(Mode.ROOM)
        listOf(0.0 to 0.0, 4.0 to 3.0, 4.0 to 0.0, 0.0 to 3.0).forEach { (x, z) -> s.placeAt(x, z) }
        s.at(0.0, 0.05); s.place()
        assertEquals(Warning.SELF_INTERSECTING, s.result()!!.warning)
    }

    private val camera = Vec3(1.5, 1.2, 2.5)

    /** Aims from [camera] at [p] with nothing detected there: only the floor is known, as with a plain white wall. */
    private fun MeasureSession.blind(p: Vec3, from: Vec3 = camera): Preview =
        onFrame(FrameInput(true, null, Ray(from, (p - from).normalized()), emptyList(), floor, true))

    @Test fun whiteWallIsMeasuredFromTheFloorWidthFirst() {
        val s = MeasureSession(Mode.WALL)
        s.blind(Vec3(0.0, 0.0, 0.0)); assertEquals(PlaceResult.ADDED, s.place())
        s.blind(Vec3(3.2, 0.0, 0.0)); assertEquals(PlaceResult.ADDED, s.place())
        assertTrue(s.hasWidth && !s.hasHeight)
        // Anywhere along the top of the wall gives its height.
        s.blind(Vec3(2.0, 2.8, 0.0)); assertEquals(PlaceResult.COMPLETE, s.place())
        val r = s.result()!!
        assertEquals(listOf(3.2, 2.8), r.segmentsM.map { Math.round(it * 1e6) / 1e6 })
        assertEquals(8.96, r.areaM2!!, 1e-6)
        assertEquals(listOf(0 to 1, 1 to 2), s.links)
    }

    // Regression (owner's video): after the first corner the user went straight up, not along.
    @Test fun whiteWallIsMeasuredFromTheFloorHeightFirst() {
        val s = MeasureSession(Mode.WALL)
        s.blind(Vec3.ZERO); s.place()
        s.blind(Vec3(0.05, 2.8, 0.0)); s.place() // a slightly crooked aim still goes straight up
        assertTrue(s.hasHeight && !s.hasWidth)
        assertNull(s.lastPlacedEstimateEye)
        assertEquals(2.8, s.points.last().y, 0.05)
        assertNull(s.result())
        s.blind(Vec3(3.2, 0.0, 0.0)); assertEquals(PlaceResult.COMPLETE, s.place())
        val r = s.result()!!
        assertEquals(3.2, r.segmentsM[0], 1e-6) // width always comes first
        assertEquals(2.8, r.segmentsM[1], 0.05)
        assertEquals(listOf(0 to 2, 0 to 1), s.links)
    }

    @Test fun heightFollowsWhenTheFootIsCorrected() {
        val s = MeasureSession(Mode.WALL)
        // The floor was first thought to be 10 % too near; the real foot is at the origin.
        val wrong = camera * 0.1
        s.onFrame(FrameInput(true, null, Ray(camera, (-camera).normalized()), emptyList(), Plane(wrong, Vec3.UP), false)); s.place()
        s.blind(Vec3(0.0, 2.8, 0.0)); s.place()
        s.updatePoints(listOf(Vec3.ZERO, s.points[1]))
        assertVec(Vec3(0.0, 2.8, 0.0), s.points[1], 1e-6)
    }

    @Test fun aHeightIsNeverPulledDownToTheFloor() {
        val s = MeasureSession(Mode.WALL)
        s.onFrame(FrameInput(true, null, Ray(camera, (-camera).normalized()), emptyList(), floor, false)); s.place()
        assertEquals(camera, s.lastPlacedEstimateEye)
        assertEquals(Vec3.UP, s.lastPlacedNormal)
        s.blind(Vec3(0.0, 2.0, 0.0)); s.place()
        assertNull(s.lastPlacedEstimateEye)
        assertNull(s.lastPlacedNormal)
    }

    @Test fun undoingTheHeightAsksForItAgain() {
        val s = MeasureSession(Mode.WALL)
        s.blind(Vec3.ZERO); s.place(); s.blind(Vec3(0.0, 2.0, 0.0)); s.place()
        s.undo()
        assertFalse(s.hasHeight)
        assertTrue(s.links.isEmpty())
    }

    @Test fun lengthGoesStraightUpAPlainWall() {
        val s = MeasureSession(Mode.LENGTH)
        s.onFrame(aim(camera, Vec3.ZERO, floor)); s.place()
        s.blind(Vec3(0.02, 1.9, 0.0)); s.place()
        assertEquals(1.9, s.result()!!.totalM, 0.03)
        assertEquals(0.0, s.points.last().x, 1e-9)
    }

    @Test fun aRoomCornerBeyondTheDetectedFloorStillCounts() {
        val s = MeasureSession(Mode.ROOM)
        assertTrue(s.blind(Vec3(0.0, 0.0, -1.0)).canPlace)
        s.place()
        assertVec(Vec3(0.0, 0.0, -1.0), s.points.single())
        assertNull(s.lastPlacedEstimateEye)
    }

    @Test fun undoReopensClosedRoom() {
        val s = MeasureSession(Mode.ROOM)
        listOf(0.0 to 0.0, 4.0 to 0.0, 4.0 to 3.0).forEach { (x, z) -> s.placeAt(x, z) }
        s.at(0.0, 0.05); s.place()
        s.undo()
        assertFalse(s.isClosed)
        val r = s.result()!!
        assertTrue(r.assumedRectangle)
        assertEquals(2, r.segmentsM.size)
        s.undo()
        assertEquals(2, s.points.size)
        assertNull(s.result()!!.areaM2)
    }

    @Test fun wallModeStartsAtTheFootOfTheWall() {
        val s = MeasureSession(Mode.WALL)
        val p = s.onFrame(frame(Vec3(0.0, 0.5, 0.0), wall))
        assertFalse(p.canPlace)
        assertEquals(Hint.AIM_AT_FLOOR, p.hint)
        assertEquals(PlaceResult.BLOCKED, s.place())
        assertTrue(s.onFrame(frame(Vec3.ZERO, floor)).canPlace)
    }

    @Test fun roomModeWillNotStartOnAWall() {
        val s = MeasureSession(Mode.ROOM)
        val p = s.onFrame(frame(Vec3(0.0, 0.5, 0.0), wall))
        assertFalse(p.canPlace)
        assertEquals(Hint.AIM_AT_FLOOR, p.hint)
        assertEquals(PlaceResult.BLOCKED, s.place())
    }

    @Test fun lengthModeStartsOnAnySurface() {
        val s = MeasureSession(Mode.LENGTH)
        assertTrue(s.onFrame(frame(Vec3(0.0, 0.5, 0.0), wall)).canPlace)
    }

    // Regression (owner's video): the first 20 cm of crosshair movement went the wrong way,
    // the old hard lock fixed that direction, and the reading went up and down or showed 0.00 m.
    @Test fun lineFollowsTheAimEvenIfTheFirstMovementWentTheOtherWay() {
        val s = MeasureSession(Mode.ROOM)
        s.placeAt(0.0, 0.0)
        s.at(0.0, -0.3)
        assertVec(Vec3(1.0, 0.0, 0.0), s.at(1.0, 0.0).livePoint!!)
        assertVec(Vec3(2.0, 0.0, 0.0), s.at(2.0, 0.0).livePoint!!)
        s.at(3.0, 0.0)
        s.place()
        assertEquals(3.0, s.result()!!.segmentsM.single(), 1e-9)
    }

    @Test fun walkingAwayMakesTheReadingGrowSteadily() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        s.at(0.0, 0.3) // turning the phone first
        var previous = 0.0
        for (i in 1..30) {
            val wobble = if (i % 2 == 0) 0.02 else -0.02
            val shown = s.at(i * 0.1, wobble).liveLengthM!!
            // From 40 cm on the user is walking away from both the start and the turning point.
            if (i >= 4) assertTrue("reading went down at step $i: $shown < $previous", shown >= previous)
            previous = shown
        }
    }

    @Test fun placedPointAveragesTheLastSteadyAims() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        s.at(2.01, 0.0); s.at(1.99, 0.01); s.at(2.0, -0.01)
        s.at(2.01, 0.01) // the hand twitches as the button is pressed
        s.place()
        val placed = s.points.last()
        assertTrue("placed $placed is not near (2,0,0)", placed.distanceTo(Vec3(2.0, 0.0, 0.0)) < 0.005)
    }

    @Test fun movingToANewSpotStartsTheAverageAgain() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        repeat(5) { s.at(1.0, 0.0) }
        s.at(2.0, 0.0)
        s.place()
        assertVec(Vec3(2.0, 0.0, 0.0), s.points.last())
    }

    @Test fun snappedCornerIsNotBlurredByTheAverage() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        val corner = Vec3(3.0, 0.0, 0.0)
        s.at(2.98, 0.01, corners = listOf(corner))
        s.at(3.01, -0.01, corners = listOf(corner))
        s.place()
        assertVec(corner, s.points.last())
    }

    // ARCore refines its map as the user moves; anchored points report their corrected positions.
    @Test fun anchoredPointsFollowTrackingCorrections() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0); s.placeAt(2.0, 0.0)
        assertTrue(s.updatePoints(listOf(Vec3(0.0, 0.0, 0.01), Vec3(2.02, 0.0, 0.01))))
        assertVec(Vec3(2.02, 0.0, 0.01), s.points.last())
        assertEquals(2.02, s.result()!!.segmentsM.single(), 1e-9)
    }

    @Test fun correctionsForADifferentNumberOfPointsAreIgnored() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0); s.placeAt(2.0, 0.0)
        assertFalse(s.updatePoints(listOf(Vec3(9.0, 0.0, 0.0))))
        assertEquals(2.0, s.result()!!.segmentsM.single(), 1e-9)
    }

    private fun aim(eye: Vec3, p: Vec3, plane: Plane, onSurface: Boolean = true) =
        FrameInput(true, Hit(p, plane, onSurface), Ray(eye, (p - eye).normalized()), emptyList())

    // Regression (owner's report): waiting for a detected surface made placing slow and fiddly.
    @Test fun anEstimatedDepthCanBePlacedAtOnce() {
        val s = MeasureSession(Mode.LENGTH)
        val eye = Vec3(0.0, 1.4, 1.0)
        assertTrue(s.onFrame(aim(eye, Vec3.ZERO, floor, onSurface = false)).canPlace)
        assertEquals(PlaceResult.ADDED, s.place())
        assertEquals(eye, s.lastPlacedEstimateEye)
    }

    @Test fun aDetectedSurfaceNeedsNoCorrection() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        assertNull(s.lastPlacedEstimateEye)
    }

    @Test fun lengthGoesFromAnySurfaceToAnyOther() {
        val s = MeasureSession(Mode.LENGTH)
        val eye = Vec3(0.0, 1.5, 2.0)
        s.onFrame(aim(eye, Vec3.ZERO, floor)); s.place()
        val tableTop = Vec3(0.0, 0.75, 0.0)
        s.onFrame(aim(eye, tableTop, Plane(tableTop, Vec3.UP))); s.place()
        assertVec(tableTop, s.points.last())
        assertEquals(0.75, s.result()!!.totalM, 1e-9)
        s.undo()
        s.onFrame(aim(eye, Vec3(1.0, 0.0, 0.0), floor)); s.place()
        assertEquals(1.0, s.result()!!.totalM, 1e-9)
    }

    @Test fun roomStaysOnTheFloorEvenWhenSomethingIsInTheWay() {
        val s = MeasureSession(Mode.ROOM)
        val eye = Vec3(0.0, 1.5, 2.0)
        s.onFrame(aim(eye, Vec3.ZERO, floor)); s.place()
        val box = Vec3(0.5, 0.5, 1.0)
        assertEquals(0.0, s.onFrame(aim(eye, box, Plane(box, Vec3.UP))).livePoint!!.y, 1e-9)
    }

    @Test fun aSlantedEstimateIsLevelledForARoom() {
        val slanted = Plane(Vec3.ZERO, Vec3(0.0, 0.6, 0.8))
        val eye = Vec3(0.0, 1.4, 1.0)
        val room = MeasureSession(Mode.ROOM)
        assertTrue(room.onFrame(aim(eye, Vec3.ZERO, slanted, onSurface = false)).canPlace)
        room.place()
        assertEquals(0.0, room.onFrame(aim(eye, Vec3(1.0, 0.0, 0.0), floor)).livePoint!!.y, 1e-9)
    }

    @Test fun aShallowAimDoesNotLandMetresAway() {
        val s = MeasureSession(Mode.LENGTH)
        val eye = Vec3(0.0, 1.4, 1.0)
        s.onFrame(aim(eye, Vec3.ZERO, floor)); s.place()
        assertFalse(s.onFrame(FrameInput(true, null, Ray(eye, Vec3(1.0, -0.1, -1.0).normalized()), emptyList())).canPlace)
    }

    @Test fun aFlickeringSurfaceDoesNotBlockTheButton() {
        val s = MeasureSession(Mode.LENGTH)
        val seen = aim(Vec3(0.0, 1.4, 1.0), Vec3.ZERO, floor)
        s.onFrame(seen)
        val gone = seen.copy(hit = null)
        assertTrue(s.onFrame(gone).canPlace)
        repeat(20) { s.onFrame(gone) }
        assertFalse(s.onFrame(gone).canPlace)
    }

    @Test fun turningAwayDropsTheHeldAim() {
        val s = MeasureSession(Mode.LENGTH)
        s.onFrame(aim(Vec3(0.0, 1.4, 1.0), Vec3.ZERO, floor))
        assertFalse(s.onFrame(FrameInput(true, null, Ray(Vec3(0.0, 1.4, 1.0), Vec3(1.0, 0.0, 0.0)), emptyList())).canPlace)
    }

    @Test fun slowSweepDoesNotDragTheTargetBehindTheCrosshair() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        var p: Preview? = null
        for (i in 1..50) p = s.at(i * 0.04, 0.0)
        assertTrue(p!!.livePoint!!.distanceTo(Vec3(2.0, 0.0, 0.0)) <= 0.025)
    }

    @Test fun measuringSurfaceFollowsTheAnchors() {
        val s = MeasureSession(Mode.LENGTH)
        s.placeAt(0.0, 0.0)
        s.updatePoints(listOf(Vec3(0.0, -0.05, 0.0)))
        assertVec(Vec3(2.0, -0.05, 0.0), s.at(2.0, 0.0).livePoint!!)
    }
}
