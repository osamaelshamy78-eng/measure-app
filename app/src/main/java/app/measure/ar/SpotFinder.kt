package app.measure.ar

import app.measure.geometry.CameraView
import app.measure.geometry.PatchDepth
import app.measure.geometry.Vec3
import com.google.ar.core.Frame

/**
 * Feeds camera pictures to [PatchDepth]. It keeps the last few pictures taken from different
 * places, so the way the user moved while aiming already helps the moment a point is placed.
 */
class SpotFinder {
    private val recent = ArrayDeque<CameraView>()

    fun reset() = recent.clear()

    /** Call once per tracked frame; returns a picture when the phone has moved enough to be worth one. */
    fun onFrame(frame: Frame): CameraView? {
        val pose = frame.camera.pose
        val here = Vec3(pose.tx().toDouble(), pose.ty().toDouble(), pose.tz().toDouble())
        val last = recent.lastOrNull()
        if (last != null && last.origin.distanceTo(here) < 0.015) return null
        val view = picture(frame) ?: return null
        recent.addLast(view)
        while (recent.size > KEEP) recent.removeFirst()
        return view
    }

    /** Starts looking for the real distance of a point just placed at [p]. */
    fun start(frame: Frame, p: Vec3, normal: Vec3): PatchDepth? {
        val key = picture(frame) ?: return null
        val depth = PatchDepth(key, p, normal)
        if (!depth.hasDetail) return null
        recent.forEach(depth::add)
        return depth
    }

    private fun picture(frame: Frame): CameraView? = runCatching {
        frame.acquireCameraImage().use { image ->
            val plane = image.planes[0]
            val w = image.width
            val h = image.height
            val gray = ByteArray(w * h)
            val from = plane.buffer.duplicate()
            for (y in 0 until h) {
                from.position(y * plane.rowStride)
                from.get(gray, y * w, w)
            }
            val lens = frame.camera.imageIntrinsics
            val pose = frame.camera.pose
            fun axis(a: FloatArray) = Vec3(a[0].toDouble(), a[1].toDouble(), a[2].toDouble())
            CameraView(
                gray, w, h,
                lens.focalLength[0].toDouble(), lens.focalLength[1].toDouble(),
                lens.principalPoint[0].toDouble(), lens.principalPoint[1].toDouble(),
                Vec3(pose.tx().toDouble(), pose.ty().toDouble(), pose.tz().toDouble()),
                axis(pose.xAxis), axis(pose.yAxis), axis(pose.zAxis),
            )
        }
    }.getOrNull() // the picture is not ready on some frames; the next one will do

    private companion object { const val KEEP = 12 }
}
