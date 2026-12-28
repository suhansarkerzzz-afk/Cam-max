package com.cammax.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.DngCreator
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.view.Surface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One-shot Camera2 RAW_SENSOR capture. CameraX must be unbound before calling
 * this controller and rebound by the caller from either callback.
 */
object RawDngCapture {
    fun isRawSupported(context: Context, lensFacing: Int): Boolean {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return manager.cameraIdList.any { id ->
            val c = manager.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.LENS_FACING) == lensFacing &&
                c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                    ?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true &&
                c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                    ?.getOutputSizes(ImageFormat.RAW_SENSOR)?.isNotEmpty() == true
        }
    }

    fun capture(
        context: Context,
        lensFacing: Int,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            val c = manager.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.LENS_FACING) == lensFacing &&
                c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                    ?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true
        } ?: run {
            onError("RAW_SENSOR is not supported by this camera")
            return
        }
        val characteristics = manager.getCameraCharacteristics(cameraId)
        val rawSize = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.RAW_SENSOR)?.maxByOrNull { it.width.toLong() * it.height }
            ?: run {
                onError("No RAW output size is available")
                return
            }

        val thread = HandlerThread("CamMaxRawCapture").apply { start() }
        val handler = Handler(thread.looper)
        var reader: ImageReader? = null
        var device: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var result: TotalCaptureResult? = null
        var image: Image? = null
        var completed = false
        var pendingMediaUri: android.net.Uri? = null

        fun cleanup() {
            try { image?.close() } catch (_: Exception) {}
            try { session?.close() } catch (_: Exception) {}
            try { device?.close() } catch (_: Exception) {}
            try { reader?.close() } catch (_: Exception) {}
            thread.quitSafely()
        }

        fun fail(message: String) {
            if (completed) return
            completed = true
            cleanup()
            onError(message)
        }

        fun saveIfReady() {
            if (completed || result == null || image == null) return
            completed = true
            try {
                val fileName = "CAM_MAX_RAW_" +
                    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".dng"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/x-adobe-dng")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Cam Max")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create DNG media entry")
                pendingMediaUri = uri
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    DngCreator(characteristics, result!!).use { creator ->
                        creator.writeImage(output, image!!)
                    }
                } ?: throw IllegalStateException("Could not open DNG output stream")
                pendingMediaUri = null
                cleanup()
                onSuccess(fileName)
            } catch (error: Exception) {
                pendingMediaUri?.let { uri ->
                    try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                }
                pendingMediaUri = null
                cleanup()
                onError(error.localizedMessage ?: "DNG save failed")
            }
        }

        try {
            reader = ImageReader.newInstance(rawSize.width, rawSize.height, ImageFormat.RAW_SENSOR, 2)
            reader!!.setOnImageAvailableListener({ source ->
                try {
                    image?.close()
                    image = source.acquireNextImage()
                    saveIfReady()
                } catch (error: Exception) {
                    fail(error.localizedMessage ?: "Could not read RAW image")
                }
            }, handler)

            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(opened: CameraDevice) {
                    device = opened
                    try {
                        opened.createCaptureSession(
                            listOf(reader!!.surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(configured: CameraCaptureSession) {
                                    session = configured
                                    try {
                                        val request = opened.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                            addTarget(reader!!.surface)
                                            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                        }.build()
                                        configured.capture(request, object : CameraCaptureSession.CaptureCallback() {
                                            override fun onCaptureCompleted(
                                                session: CameraCaptureSession,
                                                request: CaptureRequest,
                                                captureResult: TotalCaptureResult
                                            ) {
                                                result = captureResult
                                                saveIfReady()
                                            }
                                        }, handler)
                                    } catch (error: Exception) {
                                        fail(error.localizedMessage ?: "RAW capture request failed")
                                    }
                                }

                                override fun onConfigureFailed(configured: CameraCaptureSession) {
                                    fail("Camera could not configure RAW output")
                                }
                            },
                            handler
                        )
                    } catch (error: Exception) {
                        fail(error.localizedMessage ?: "Could not create RAW capture session")
                    }
                }

                override fun onDisconnected(disconnected: CameraDevice) {
                    fail("Camera disconnected during RAW capture")
                }

                override fun onError(failed: CameraDevice, error: Int) {
                    fail("Camera2 open failed (code $error)")
                }
            }, handler)
        } catch (error: SecurityException) {
            fail("Camera permission is required")
        } catch (error: Exception) {
            fail(error.localizedMessage ?: "RAW capture could not start")
        }
    }
}
