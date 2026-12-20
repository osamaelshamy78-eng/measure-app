package app.measure.ar

import android.app.Activity
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableException
import com.google.ar.core.exceptions.UnavailableSdkTooOldException

sealed interface ArState {
    data object Checking : ArState
    data object Unsupported : ArState
    data object NeedsUpdate : ArState
    data object CameraUnavailable : ArState
    data object Ready : ArState
}

/** Owns the ARCore session: install check, configuration, resume/pause/close. */
class ArSessionHolder(private val activity: Activity) {
    @Volatile var session: Session? = null
        private set
    private var installRequested = false

    fun resume(): ArState {
        if (session == null) {
            try {
                if (ArCoreApk.getInstance().requestInstall(activity, !installRequested) ==
                    ArCoreApk.InstallStatus.INSTALL_REQUESTED
                ) {
                    installRequested = true
                    return ArState.Checking
                }
                session = Session(activity).also(::configure)
            } catch (e: UnavailableDeviceNotCompatibleException) {
                return ArState.Unsupported
            } catch (e: UnavailableSdkTooOldException) {
                return ArState.Unsupported
            } catch (e: UnavailableException) {
                return ArState.NeedsUpdate
            }
        }
        return try {
            session!!.resume()
            ArState.Ready
        } catch (e: CameraNotAvailableException) {
            ArState.CameraUnavailable
        }
    }

    /** Turns the phone's light on or off; false when this phone cannot do it while measuring. */
    fun setTorch(on: Boolean): Boolean {
        val s = session ?: return false
        return runCatching {
            val config = s.config
            config.flashMode = if (on) Config.FlashMode.TORCH else Config.FlashMode.OFF
            s.configure(config)
        }.isSuccess
    }

    fun pause() {
        session?.pause()
    }

    fun close() {
        session?.close()
        session = null
    }

    private fun configure(s: Session) {
        val config = Config(s).apply {
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
            updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
            // focusMode is left at the session default: ARCore tracks best with it. AUTO refocuses
            // while the user walks, which shifts the image and the placed points with it.
            depthMode = if (s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
                Config.DepthMode.AUTOMATIC
            } else {
                Config.DepthMode.DISABLED
            }
        }
        s.configure(config)
    }
}
