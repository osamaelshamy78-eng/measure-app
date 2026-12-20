package app.measure.ar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.view.Surface
import android.view.WindowManager
import app.measure.geometry.PatchDepth
import app.measure.geometry.Thresholds
import app.measure.geometry.Vec3
import com.google.ar.core.Anchor
import com.google.ar.core.Frame
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.SessionPausedException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Camera preview surface. Each rendered frame is reported through [onFrame] (on the GL thread). */
class ArGlView(
    context: Context,
    private val sessionProvider: () -> Session?,
    private val onFrame: (FrameData) -> Unit,
) : GLSurfaceView(context) {

    private val background = BackgroundRenderer()
    private val markers = MarkerRenderer()

    /** Anchors of the placed points. Only touched on the GL thread. */
    private val anchors = ArrayList<Placed>()

    /** A placed point; [eye] is where it was aimed from while its depth is only an estimate. */
    private class Placed(var anchor: Anchor, var eye: Vec3?, val depth: PatchDepth?)

    private val finder = SpotFinder()
    private var lastFrame: Frame? = null

    @Volatile private var capture: ((Bitmap?, FrameData?) -> Unit)? = null

    /** Set from the UI: which points are joined by a side. */
    @Volatile var links: List<Pair<Int, Int>> = emptyList()

    /** True when every point lies on the floor, as in a room or at the foot of a wall. */
    @Volatile var onFloor = false
    @Volatile private var width = 0
    @Volatile private var height = 0
    private var geometryChanged = true
    private var textureSession: Session? = null

    init {
        preserveEGLContextOnPause = true
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(object : Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                GLES20.glClearColor(0f, 0f, 0f, 1f)
                background.create()
                markers.create()
                textureSession = null
            }

            override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
                GLES20.glViewport(0, 0, w, h)
                width = w
                height = h
                geometryChanged = true
            }

            override fun onDrawFrame(gl: GL10?) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
                val session = sessionProvider() ?: return
                if (width == 0 || height == 0) return
                if (textureSession !== session) {
                    anchors.clear()
                    ArFrameMapper.reset()
                    finder.reset()
                    lastFrame = null
                    session.setCameraTextureName(background.textureId)
                    textureSession = session
                    geometryChanged = true
                }
                if (geometryChanged) {
                    session.setDisplayGeometry(displayRotation(), width, height)
                    geometryChanged = false
                }
                val frame = try {
                    session.update()
                } catch (e: CameraNotAvailableException) {
                    return
                } catch (e: SessionPausedException) {
                    return
                }
                background.draw(frame)
                if (frame.camera.trackingState == TrackingState.TRACKING) {
                    lastFrame = frame
                    val view = finder.onFrame(frame)
                    anchors.forEach { placed ->
                        if (view != null && placed.depth?.add(view) == true) settle(session, placed)
                        refine(session, placed)
                    }
                }
                val placed = anchors.map { ArFrameMapper.position(it.anchor.pose) }
                val data = ArFrameMapper.map(session, frame, width, height, placed, anchors.any { it.eye != null })
                // Without tracking the camera pose is frozen while the image keeps moving, so the
                // points would travel with the phone. Hide them until tracking is back.
                if (data.input.tracking) markers.draw(placed, links, data.view, data.projection, width, height)
                capture?.let { done ->
                    capture = null
                    if (data.input.tracking) done(readScreen(), data) else done(null, null)
                }
                onFrame(data)
            }
        })
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    /** Anchors a newly placed point so it follows ARCore's map corrections. */
    fun addAnchor(p: Vec3, estimateEye: Vec3?, normal: Vec3?) = queueEvent {
        val session = sessionProvider() ?: return@queueEvent
        val anchor = anchorAt(session, p) ?: return@queueEvent
        // A null normal marks a point in the air, such as the top of a wall: nothing to look for.
        val depth = if (normal == null) null else lastFrame?.let { finder.start(it, p, normal) }
        val placed = Placed(anchor, estimateEye, depth)
        anchors += placed
        settle(session, placed)
    }

    /** Moves a point to where several views agree it is; this beats any guess or detected surface. */
    private fun settle(session: Session, placed: Placed) {
        val spot = placed.depth?.spot() ?: return
        placed.eye = null
        if (spot.distanceTo(ArFrameMapper.position(placed.anchor.pose)) <= Thresholds.REFINE_MIN_M) return
        val better = anchorAt(session, spot) ?: return
        placed.anchor.detach()
        placed.anchor = better
    }

    private fun anchorAt(session: Session, p: Vec3): Anchor? =
        runCatching { session.createAnchor(Pose.makeTranslation(p.x.toFloat(), p.y.toFloat(), p.z.toFloat())) }.getOrNull()

    /** Moves an estimated point onto the real surface as soon as ARCore has found it. */
    private fun refine(session: Session, placed: Placed) {
        val eye = placed.eye ?: return
        val now = ArFrameMapper.position(placed.anchor.pose)
        val real = ArFrameMapper.surfaceOnSight(session, eye, now, onFloor) ?: return
        if (real.distanceTo(now) > Thresholds.REFINE_MIN_M) {
            val better = anchorAt(session, real) ?: return
            placed.anchor.detach()
            placed.anchor = better
        }
        placed.eye = null
    }

    fun removeLastAnchor() = queueEvent {
        anchors.removeLastOrNull()?.anchor?.detach()
    }

    /** Takes the next frame as a picture: the camera image with the points and sides on it. */
    fun capture(done: (Bitmap?, FrameData?) -> Unit) {
        capture = done
    }

    private fun readScreen(): Bitmap? = runCatching {
        val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        GLES20.glPixelStorei(GLES20.GL_PACK_ALIGNMENT, 1)
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        pixels.rewind()
        val raw = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(pixels)
        // GL rows run bottom to top.
        val flip = Matrix().apply { postScale(1f, -1f) }
        Bitmap.createBitmap(raw, 0, 0, width, height, flip, false).copy(Bitmap.Config.ARGB_8888, true)
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int =
        (display ?: (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay)?.rotation
            ?: Surface.ROTATION_0
}
