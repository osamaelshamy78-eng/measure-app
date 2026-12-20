package app.measure.ar

import app.measure.geometry.Plane
import app.measure.geometry.Ray
import app.measure.geometry.Thresholds
import app.measure.geometry.Vec3
import app.measure.geometry.WallPlane
import app.measure.geometry.findCorners
import app.measure.geometry.levelUnderAim
import app.measure.geometry.planeUnderAim
import app.measure.geometry.plausibleEstimate
import app.measure.geometry.rayPlane
import app.measure.geometry.refineAlongSight
import app.measure.geometry.tidyNormal
import app.measure.geometry.measure.FrameInput
import app.measure.geometry.measure.Hit
import com.google.ar.core.DepthPoint
import com.google.ar.core.Frame
import com.google.ar.core.HitResult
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
    /** True while a placed point still rests on an estimated depth. */
    val approximate: Boolean = false,
)

/** Turns an ARCore frame into the plain geometry types the measuring logic uses. */
object ArFrameMapper {
    fun map(session: Session, frame: Frame, width: Int, height: Int, anchorPoints: List<Vec3>, approximate: Boolean): FrameData {
        val camera = frame.camera
        val view = FloatArray(16)
        val proj = FloatArray(16)
        camera.getViewMatrix(view, 0)
        camera.getProjectionMatrix(proj, 0, 0.05f, 100f)

        val tracking = camera.trackingState == TrackingState.TRACKING
        if (!tracking) return FrameData(FrameInput(false, null, null, emptyList()), view, proj, width, height, anchorPoints, approximate)

        val pose = camera.displayOrientedPose
        val forward = axis(pose, 2).let { Vec3(-it.x, -it.y, -it.z) }
        val ray = Ray(position(pose), forward)

        remember(frame)
        val hit = centerHit(frame, width, height, ray)
        val corners = detectCorners(session)
        val detected = floor(session, ray.origin)
        val floor = detected ?: levelUnderAim(ray, cloud())
        return FrameData(FrameInput(true, hit, ray, corners, floor, detected != null), view, proj, width, height, anchorPoints, approximate)
    }

    /**
     * What the crosshair is on. A detected surface is best, but the user should never have to wait
     * for one: believable depth, or many feature points agreeing on one flat surface at any slant, will do, marked
     * as an estimate so it can be corrected later (see [surfaceOnSight]).
     */
    private fun centerHit(frame: Frame, width: Int, height: Int, ray: Ray): Hit? {
        val cx = width / 2f
        val cy = height / 2f
        val results = frame.hitTest(cx, cy)
        val planes = results.filter { (it.trackable as? ArPlane)?.trackingState == TrackingState.TRACKING }
        val surface = planes.firstOrNull { (it.trackable as ArPlane).isPoseInPolygon(it.hitPose) }
        if (surface != null) {
            // Something standing in front of the surface, e.g. a table over the floor.
            val front = results.firstOrNull { it.trackable is DepthPoint }
                ?.takeIf { it.distance < surface.distance * 0.85f && surface.distance - it.distance > 0.10f }
            return front?.let { estimate(it, ray) }
                ?: Hit(position(surface.hitPose), toPlane(surface.trackable as ArPlane))
        }
        val guess = results.firstNotNullOfOrNull { estimate(it, ray) }
        // Just past a surface's detected edge, its plane is steadier than a raw depth reading.
        val beyond = planes.firstOrNull { it.distance < Thresholds.MAX_ESTIMATE_RANGE_M }
        if (beyond != null && (guess == null || agree(beyond.distance.toDouble(), guess.point.distanceTo(ray.origin)))) {
            return Hit(position(beyond.hitPose), toPlane(beyond.trackable as ArPlane), onSurface = false)
        }
        // Many feature points at one height beat any single reading, unless something stands in front.
        val points = cloud()
        val level = levelUnderAim(ray, points) ?: planeUnderAim(ray, points)
        val onLevel = level?.let { rayPlane(ray, it) }?.takeIf { plausibleEstimate(ray, it) }
        if (level != null && onLevel != null) {
            val levelRange = onLevel.distanceTo(ray.origin)
            val guessRange = guess?.point?.distanceTo(ray.origin)
            if (guessRange == null || guessRange > levelRange || agree(levelRange, guessRange)) {
                return Hit(onLevel, level, onSurface = false)
            }
        }
        return guess
    }

    private fun agree(a: Double, b: Double) = abs(a - b) <= 0.15 * b

    /** Feature points of the last few seconds by ARCore's id: many more than one frame shows. */
    private val remembered = LinkedHashMap<Int, Pair<Vec3, Int>>()
    private var frameNumber = 0

    /** Call when a new session starts; its coordinates have nothing to do with the old ones. */
    fun reset() {
        remembered.clear()
        frameNumber = 0
    }

    private fun remember(frame: Frame) {
        frameNumber++
        runCatching {
            frame.acquirePointCloud().use { pc ->
                val b = pc.points
                val ids = pc.ids
                while (b.remaining() >= 4 && ids.hasRemaining()) {
                    val p = Vec3(b.get().toDouble(), b.get().toDouble(), b.get().toDouble())
                    val id = ids.get()
                    if (b.get() >= 0.2f) remembered[id] = p to frameNumber // the fourth value is ARCore's confidence
                }
            }
        }
        remembered.values.removeAll { frameNumber - it.second > 120 }
    }

    private fun cloud(): List<Vec3> = remembered.values.map { it.first }

    /** A single depth reading or oriented feature point, if it is believable. */
    private fun estimate(r: HitResult, ray: Ray): Hit? {
        val t = r.trackable
        val usable = t is DepthPoint ||
            (t is Point && t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL)
        if (!usable || t.trackingState != TrackingState.TRACKING) return null
        // ARCore reports the nearby feature itself; keep its distance but stay under the crosshair.
        val p = ray.origin + ray.dir * (position(r.hitPose) - ray.origin).dot(ray.dir)
        if (!plausibleEstimate(ray, p)) return null
        return Hit(p, Plane(p, tidyNormal(axis(r.hitPose, 1))), onSurface = false)
    }

    /** Where a point placed on an estimate really lies, once a detected surface covers that spot. */
    fun surfaceOnSight(session: Session, eye: Vec3, estimate: Vec3, onFloor: Boolean): Vec3? =
        if (onFloor) floor(session, eye)?.let { refineAlongSight(eye, estimate, it) }
        else session.getAllTrackables(ArPlane::class.java)
            .filter { it.trackingState == TrackingState.TRACKING && it.subsumedBy == null }
            .mapNotNull { pl ->
                refineAlongSight(eye, estimate, toPlane(pl))?.takeIf {
                    pl.isPoseInPolygon(Pose.makeTranslation(it.x.toFloat(), it.y.toFloat(), it.z.toFloat()))
                }
            }
            .minByOrNull { it.distanceTo(estimate) }

    /**
     * The floor: the lowest of the large level surfaces below the camera. Size matters because
     * shiny tiles also show small false surfaces below the real floor.
     */
    private fun floor(session: Session, eye: Vec3): Plane? {
        val levels = session.getAllTrackables(ArPlane::class.java).filter {
            it.trackingState == TrackingState.TRACKING && it.subsumedBy == null &&
                it.type == ArPlane.Type.HORIZONTAL_UPWARD_FACING &&
                eye.y - it.centerPose.ty() in Thresholds.MIN_CAMERA_HEIGHT_M..Thresholds.MAX_CAMERA_HEIGHT_M
        }
        val largest = levels.maxOfOrNull { it.extentX * it.extentZ } ?: return null
        return levels.filter { it.extentX * it.extentZ >= largest * 0.4f }
            .minByOrNull { it.centerPose.ty() }?.let { Plane(position(it.centerPose), Vec3.UP) }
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
