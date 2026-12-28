package com.cammax.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.util.Size

/**
 * Reports only capabilities exposed by the active physical camera.
 * A listed capability is a hardware/API indication, not a guarantee that
 * every OEM camera HAL implementation will produce the same image quality.
 */
data class PhotoModeCapabilities(
    val cameraId: String?,
    val hdrSceneMode: Boolean,
    val nightSceneMode: Boolean,
    val maxJpegSize: Size?,
    val supports48MpJpeg: Boolean,
    val minimumFocusDistanceDiopters: Float,
    val closeFocusAvailable: Boolean
) {
    companion object {
        fun inspect(context: Context, lensFacing: Int): PhotoModeCapabilities {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val match = manager.cameraIdList.firstNotNullOfOrNull { id ->
                val characteristics = manager.getCameraCharacteristics(id)
                if (characteristics.get(CameraCharacteristics.LENS_FACING) != lensFacing) {
                    null
                } else {
                    id to characteristics
                }
            } ?: return PhotoModeCapabilities(
                cameraId = null,
                hdrSceneMode = false,
                nightSceneMode = false,
                maxJpegSize = null,
                supports48MpJpeg = false,
                minimumFocusDistanceDiopters = 0f,
                closeFocusAvailable = false
            )

            val (id, characteristics) = match
            val scenes = characteristics.get(CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES)
                ?.toSet().orEmpty()
            val jpegSizes = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(android.graphics.ImageFormat.JPEG).orEmpty()
            val largest = jpegSizes.maxByOrNull { it.width.toLong() * it.height.toLong() }
            val minimumFocus = characteristics.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f

            return PhotoModeCapabilities(
                cameraId = id,
                hdrSceneMode = scenes.contains(CaptureRequest.CONTROL_SCENE_MODE_HDR),
                nightSceneMode = scenes.contains(CaptureRequest.CONTROL_SCENE_MODE_NIGHT),
                maxJpegSize = largest,
                supports48MpJpeg = largest != null &&
                    largest.width.toLong() * largest.height.toLong() >= 40_000_000L,
                minimumFocusDistanceDiopters = minimumFocus,
                closeFocusAvailable = minimumFocus >= 5f
            )
        }
    }
}
