package io.github.danielyatacoblas.volumetra.frames

import android.content.Context
import android.os.Build
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session

/** What this phone can do; drives the mode choice on the home screen. */
data class DeviceCapabilities(
    val arCore: ArSupport,
    val depthSupported: Boolean,
    val rawDepthSupported: Boolean,
    val socManufacturer: String,
    val socModel: String,
    val sdkInt: Int
) {
    enum class ArSupport { SUPPORTED_INSTALLED, SUPPORTED_NOT_INSTALLED, UNSUPPORTED, UNKNOWN }

    /** Best available mode. */
    val bestKind: FrameSourceKind
        get() = when {
            arCore == ArSupport.SUPPORTED_INSTALLED && depthSupported -> FrameSourceKind.ARCORE_DEPTH
            arCore == ArSupport.SUPPORTED_INSTALLED -> FrameSourceKind.ARCORE_PLANE
            else -> FrameSourceKind.CAMERAX
        }

    companion object {
        /** Checks ARCore and Depth. Opens a short ARCore session; call off the main thread. */
        fun probe(context: Context): DeviceCapabilities {
            val availability = runCatching { ArCoreApk.getInstance().checkAvailability(context) }.getOrNull()
            val ar = when {
                availability == null -> ArSupport.UNKNOWN
                availability == ArCoreApk.Availability.SUPPORTED_INSTALLED -> ArSupport.SUPPORTED_INSTALLED
                availability.isSupported -> ArSupport.SUPPORTED_NOT_INSTALLED
                availability.isUnknown -> ArSupport.UNKNOWN
                else -> ArSupport.UNSUPPORTED
            }
            var depth = false
            var rawDepth = false
            if (ar == ArSupport.SUPPORTED_INSTALLED) {
                runCatching {
                    val session = Session(context)
                    depth = session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
                    rawDepth = session.isDepthModeSupported(Config.DepthMode.RAW_DEPTH_ONLY)
                    session.close()
                }
            }
            return DeviceCapabilities(
                arCore = ar,
                depthSupported = depth,
                rawDepthSupported = rawDepth,
                socManufacturer = Build.SOC_MANUFACTURER,
                socModel = Build.SOC_MODEL,
                sdkInt = Build.VERSION.SDK_INT
            )
        }
    }
}
