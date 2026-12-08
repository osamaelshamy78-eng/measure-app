package app.measure.ar

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.view.Surface
import android.view.WindowManager
import com.google.ar.core.Session
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.SessionPausedException
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Camera preview surface. Each rendered frame is reported through [onFrame] (on the GL thread). */
class ArGlView(
    context: Context,
    private val sessionProvider: () -> Session?,
    private val onFrame: (FrameData) -> Unit,
) : GLSurfaceView(context) {

    private val background = BackgroundRenderer()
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
                onFrame(ArFrameMapper.map(session, frame, width, height))
            }
        })
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int =
        (display ?: (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay)?.rotation
            ?: Surface.ROTATION_0
}
