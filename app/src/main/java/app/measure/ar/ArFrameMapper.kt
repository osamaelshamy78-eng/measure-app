package app.measure.ar

import app.measure.geometry.Plane
import app.measure.geometry.Ray
import app.measure.geometry.Vec3
import app.measure.geometry.WallPlane
import app.measure.geometry.findCorners
import app.measure.geometry.measure.FrameInput
import app.measure.geometry.measure.Hit
import com.google.ar.core.DepthPoint
import com.google.ar.core.Frame
import com.google.ar.core.Point
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import kotlin.math.abs
import com.google.ar.core.Plane as ArPlane

/** One frame's worth of data for the measuring screen. */
class FrameData(
    val input: FrameInput,
    val view: FloatArray,
    val projection: FloatArray,
    val width: Int,
    val height: Int,
    /** Current positions of the placed points' anchors, in placing order. */
    val anchorPoints: List<Vec3> = emptyList(),
)

/** Turns an ARCore frame into the plain geometry types the measuring logic uses. */
object ArFrameMapper {
    fun map(session: Session, frame: Frame, width: Int, height: Int, anchorPoints: List<Vec3>): FrameData {
        val camera = frame.camera
        val view = FloatArray(16)
        val proj = FloatArray(16)
        camera.getViewMatrix(view, 0)
        camera.getProjectionMatrix(proj, 0, 0.05f, 100f)

        val tracking = camera.trackingState == TrackingState.TRACKING
        if (!tracking) return FrameData(FrameInput(false, null, null, emptyList()), view, proj, width, height, anchorPoints)

        val pose = camera.displayOrientedPose
        val forward = axis(pose, 2).let { Vec3(-it.x, -it.y, -it.z) }
        val ray = Ray(position(pose), forward)

        val hit = centerHit(frame, width, height)
        val corners = detectCorners(session)
        return FrameData(FrameInput(true, hit, ray, corners), view, proj, width, height, anchorPoints)
    }

    private fun centerHit(frame: Frame, width: Int, height: Int): Hit? {
        val results = frame.hitTest(width / 2f, height / 2f)
        // Prefer a detected surface; fall back to a depth point.
        for (r in results) {
            val t = r.trackable
            if (t is ArPlane && t.trackingState == TrackingState.TRACKING && t.isPoseInPolygon(r.hitPose)) {
                return Hit(position(r.hitPose), toPlane(t))
            }
        }
        for (r in results) {
            val t = r.trackable
            val usable = (t is DepthPoint && t.trackingState == TrackingState.TRACKING) ||
                (t is Point && t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL)
            if (usable) {
                val p = position(r.hitPose)
                return Hit(p, Plane(p, axis(r.hitPose, 1)), onSurface = false)
            }
        }
        return null
    }

    private fun detectCorners(session: Session): List<Vec3> {
        val planes = session.getAllTrackables(ArPlane::class.java)
            .filter { it.trackingState == TrackingState.TRACKING && it.subsumedBy == null }
        val floor = planes.filter { it.type == ArPlane.Type.HORIZONTAL_UPWARD_FACING }
            .minByOrNull { it.centerPose.ty() } ?: return emptyList()
        val walls = planes.filter { it.type == ArPlane.Type.VERTICAL }.map { w ->
            val c = w.centerPose
            val x = axis(c, 0)
            val z = axis(c, 2)
            // The plane's horizontal in-plane axis is the one with the smaller vertical part.
            val halfWidth = if (abs(x.y) < abs(z.y)) w.extentX / 2.0 else w.extentZ / 2.0
            WallPlane(toPlane(w), position(c), halfWidth)
        }
        if (walls.size < 2) return emptyList()
        return findCorners(toPlane(floor), walls)
    }

    private fun toPlane(p: ArPlane): Plane = Plane(position(p.centerPose), axis(p.centerPose, 1))

    fun position(p: Pose) = Vec3(p.tx().toDouble(), p.ty().toDouble(), p.tz().toDouble())

    private fun axis(p: Pose, i: Int): Vec3 {
        val a = when (i) { 0 -> p.xAxis; 1 -> p.yAxis; else -> p.zAxis }
        return Vec3(a[0].toDouble(), a[1].toDouble(), a[2].toDouble())
    }
}
