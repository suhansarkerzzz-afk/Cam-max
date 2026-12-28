package com.cammax.camera

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.hardware.camera2.CaptureRequest
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = darkColorScheme()) { CamMaxCamera() }
        }
    }
}

@androidx.camera.camera2.interop.ExperimentalCamera2Interop
@Composable
private fun CamMaxCamera() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCameraPermission = it }

    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashEnabled by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var zoomRatio by remember { mutableStateOf(1f) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var showPro by remember { mutableStateOf(false) }
    var iso by remember { mutableStateOf(200f) }
    var shutterIndex by remember { mutableStateOf(2f) }
    var focusDistance by remember { mutableStateOf(0f) }
    var whiteBalance by remember { mutableStateOf(0) }
    var aeLocked by remember { mutableStateOf(false) }
    var afLocked by remember { mutableStateOf(false) }
    var exposureCompensation by remember { mutableStateOf(0f) }
    var proStatus by remember { mutableStateOf("AUTO controls active") }
    var rawRebindKey by remember { mutableStateOf(0) }
    var rawMessage by remember { mutableStateOf("Checking RAW support…") }
    var rawSupported by remember { mutableStateOf(false) }

    val shutterTimes = listOf(1L to 30L, 1L to 60L, 1L to 125L, 1L to 250L, 1L to 500L, 1L to 1000L)
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }

    LaunchedEffect(hasCameraPermission, lensFacing, previewView, rawRebindKey) {
        if (!hasCameraPermission) return@LaunchedEffect
        cameraError = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                provider.unbindAll()
                camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                imageCapture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                zoomRatio = 1f
                camera?.cameraControl?.setZoomRatio(zoomRatio)
                proStatus = "Camera connected • AUTO"
                rawSupported = RawDngCapture.isRawSupported(context, lensFacing)
                rawMessage = if (rawSupported) "RAW/DNG available on this lens" else "RAW/DNG not supported on this lens"
            } catch (error: Exception) {
                cameraError = error.localizedMessage ?: "Camera could not be started."
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose { cameraProvider?.unbindAll() }
    }

    fun applyManualSettings() {
        val activeCamera = camera ?: run {
            proStatus = "Camera is not ready"
            return
        }
        try {
            val shutter = shutterTimes[shutterIndex.toInt().coerceIn(shutterTimes.indices)]
            val exposureNs = TimeUnit.SECONDS.toNanos(shutter.first) / shutter.second
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso.toInt())
                .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureNs)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focusDistance)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, whiteBalance)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, aeLocked)
                .build()
            Camera2CameraControl.from(activeCamera.cameraControl).setCaptureRequestOptions(options)
            proStatus = "Manual settings sent • device support varies"
        } catch (error: Exception) {
            proStatus = "Manual controls unavailable: ${error.localizedMessage ?: "unsupported"}"
        }
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFF080A0D)) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("CAM MAX", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(if (showPro) "PRO CAMERA" else "PHOTO", color = Color(0xFFB7C0CC), fontSize = 10.sp, letterSpacing = 3.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CameraPill(if (flashEnabled) "FLASH ON" else "FLASH OFF", flashEnabled) {
                        flashEnabled = !flashEnabled
                        imageCapture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                    }
                    CameraPill("FLIP") {
                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                    }
                }
            }

            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF171B22)),
                contentAlignment = Alignment.Center
            ) {
                if (hasCameraPermission) {
                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    cameraError?.let {
                        Text(it, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp).background(Color(0xAA000000), RoundedCornerShape(12.dp)).padding(12.dp))
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Camera permission needed", color = Color.White)
                        CameraPill("ALLOW CAMERA", true) { permissionLauncher.launch(Manifest.permission.CAMERA) }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CameraPill("1×", zoomRatio < 1.5f) { zoomRatio = 1f; camera?.cameraControl?.setZoomRatio(zoomRatio) }
                Spacer(Modifier.size(8.dp))
                CameraPill("2×", zoomRatio >= 1.5f) {
                    val maxZoom = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 4f
                    zoomRatio = 2f.coerceAtMost(maxZoom)
                    camera?.cameraControl?.setZoomRatio(zoomRatio)
                }
                Spacer(Modifier.size(8.dp))
                CameraPill(if (showPro) "PRO ON" else "PRO", showPro) { showPro = !showPro }
            }

            if (showPro) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(18.dp)).background(Color(0xFF171B22)).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("MANUAL CONTROLS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        CameraPill("APPLY", true, ::applyManualSettings)
                    }
                    ProSlider("ISO", iso.toInt().toString(), iso, 100f..3200f) { iso = it }
                    ProSlider("SHUTTER", shutterLabel(shutterIndex.toInt()), shutterIndex, 0f..5f) { shutterIndex = it }
                    ProSlider("FOCUS", String.format(Locale.US, "%.1f D", focusDistance), focusDistance, 0f..10f) { focusDistance = it }
                    Text("WHITE BALANCE", color = Color(0xFFB7C0CC), fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        CameraPill("AUTO", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_AUTO) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_AUTO }
                        CameraPill("DAY", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT }
                        CameraPill("CLOUD", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT }
                        CameraPill("TUNG", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT }
                    }
                    Text("EXPOSURE COMPENSATION", color = Color(0xFFB7C0CC), fontSize = 10.sp)
                    ProSlider("EV", String.format(Locale.US, "%.1f", exposureCompensation), exposureCompensation, -2f..2f) { exposureCompensation = it }
                    CameraPill("APPLY EV (AUTO)", onClick = {
                        camera?.let { active ->
                            try {
                                Camera2CameraControl.from(active.cameraControl).clearCaptureRequestOptions()
                                val state = active.cameraInfo.exposureState
                                val step = state.exposureCompensationStep.toFloat().coerceAtLeast(0.01f)
                                val index = (exposureCompensation / step).toInt().coerceIn(state.exposureCompensationRange.lower, state.exposureCompensationRange.upper)
                                active.cameraControl.setExposureCompensationIndex(index)
                                proStatus = "Exposure compensation applied in AUTO mode"
                            } catch (error: Exception) {
                                proStatus = "EV unavailable: ${error.localizedMessage ?: "unsupported"}"
                            }
                        }
                    })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CameraPill(if (aeLocked) "AE LOCK ON" else "AE LOCK", aeLocked) { aeLocked = !aeLocked }
                        CameraPill(if (afLocked) "AF LOCK ON" else "AF LOCK", afLocked) {
                            val active = camera
                            if (active != null) {
                                if (afLocked) {
                                    active.cameraControl.cancelFocusAndMetering()
                                    afLocked = false
                                } else {
                                    val point = previewView.meteringPointFactory.createPoint(previewView.width / 2f, previewView.height / 2f)
                                    active.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).disableAutoCancel().build())
                                    afLocked = true
                                }
                            }
                        }
                        CameraPill("AUTO RESET") {
                            camera?.let { active -> Camera2CameraControl.from(active.cameraControl).clearCaptureRequestOptions() }
                            camera?.cameraControl?.setExposureCompensationIndex(0)
                            aeLocked = false
                            afLocked = false
                            whiteBalance = CaptureRequest.CONTROL_AWB_MODE_AUTO
                            exposureCompensation = 0f
                            proStatus = "AUTO controls restored"
                        }
                    }
                    Text(proStatus, color = Color(0xFFB7C0CC), fontSize = 10.sp)
                    CameraPill(if (rawSupported) "CAPTURE RAW DNG" else "RAW NOT SUPPORTED", rawSupported, onClick = {
                        if (!rawSupported || cameraProvider == null) {
                            rawMessage = "RAW capture is unavailable for this camera"
                        } else {
                            rawMessage = "Capturing RAW…"
                            cameraProvider?.unbindAll()
                            RawDngCapture.capture(
                                context = context,
                                lensFacing = lensFacing,
                                onSuccess = { fileName ->
                                    rawMessage = "Saved $fileName"
                                    rawRebindKey += 1
                                },
                                onError = { message ->
                                    rawMessage = message
                                    rawRebindKey += 1
                                }
                            )
                        }
                    })
                    Text(rawMessage, color = if (rawSupported) Color(0xFFB7C0CC) else Color(0xFFFFC46B), fontSize = 10.sp)
                }
            }

            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Color.White).padding(6.dp).clip(CircleShape)
                        .background(Color(0xFF101318)).clickable {
                            if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
                            else {
                                val name = "CAM_MAX_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".jpg"
                                val values = ContentValues().apply {
                                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Cam Max")
                                }
                                val output = ImageCapture.OutputFileOptions.Builder(context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build()
                                imageCapture.takePicture(output, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                                        Toast.makeText(context, "Photo saved", Toast.LENGTH_SHORT).show()
                                    }
                                    override fun onError(exception: ImageCaptureException) {
                                        Toast.makeText(context, "Capture failed: ${exception.message}", Toast.LENGTH_LONG).show()
                                    }
                                })
                            }
                        },
                    contentAlignment = Alignment.Center
                ) { Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White)) }
            }
            Text("Photos saved to Pictures/Cam Max", color = Color(0xFF8F9AA8), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

private fun shutterLabel(index: Int): String {
    val values = listOf("1/30", "1/60", "1/125", "1/250", "1/500", "1/1000")
    return values[index.coerceIn(values.indices)] + " s"
}

@Composable
private fun ProSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFB7C0CC), fontSize = 10.sp)
            Text(valueText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun CameraPill(text: String, selected: Boolean = false, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (selected) Color(0xFF101318) else Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Color(0xFFE8F0FF) else Color(0xFF252B35))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp)
    )
}
