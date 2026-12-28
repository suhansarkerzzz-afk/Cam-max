package com.cammax.camera

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.hardware.camera2.CaptureRequest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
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
import androidx.compose.foundation.layout.width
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    @androidx.camera.camera2.interop.ExperimentalCamera2Interop
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFD21F), secondary = Color(0xFFFFD21F))) { CamMaxCamera() }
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
    var timerSeconds by remember { mutableStateOf(0) }
    var burstCount by remember { mutableStateOf(1) }
    var captureCountdown by remember { mutableStateOf(0) }
    var captureBusy by remember { mutableStateOf(false) }
    var selectedPhotoMode by remember { mutableStateOf("PHOTO") }
    var showModes by remember { mutableStateOf(false) }
    var availableModes by remember { mutableStateOf(setOf("PHOTO", "TIMER", "BURST")) }
    var photoModeStatus by remember { mutableStateOf("Standard photo mode") }
    var extensionsManager by remember { mutableStateOf<ExtensionsManager?>(null) }
    var photoCapabilities by remember { mutableStateOf<PhotoModeCapabilities?>(null) }

    val shutterTimes = listOf(1L to 30L, 1L to 60L, 1L to 125L, 1L to 250L, 1L to 500L, 1L to 1000L)
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val imageCapture = remember(photoCapabilities?.maxJpegSize, selectedPhotoMode) {
        val builder = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        val maxJpeg = photoCapabilities?.maxJpegSize
        if (selectedPhotoMode == "48MP" && photoCapabilities?.supports48MpJpeg == true && maxJpeg != null) {
            val selector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        maxJpeg,
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()
            builder.setResolutionSelector(selector)
        }
        builder.build()
    }

    LaunchedEffect(hasCameraPermission, lensFacing, previewView, rawRebindKey, selectedPhotoMode, imageCapture) {
        if (!hasCameraPermission) return@LaunchedEffect
        cameraError = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val baseSelector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                val extensionFuture = ExtensionsManager.getInstanceAsync(context, provider)
                extensionFuture.addListener({
                    try {
                        val manager = extensionFuture.get()
                        extensionsManager = manager
                        val hdrAvailable = manager.isExtensionAvailable(baseSelector, ExtensionMode.HDR)
                        val nightAvailable = manager.isExtensionAvailable(baseSelector, ExtensionMode.NIGHT)
                        val portraitAvailable = manager.isExtensionAvailable(baseSelector, ExtensionMode.BOKEH)
                        val caps = PhotoModeCapabilities.inspect(context, lensFacing)
                        photoCapabilities = caps
                        availableModes = buildSet {
                            add("PHOTO"); add("TIMER"); add("BURST")
                            if (hdrAvailable) add("HDR")
                            if (nightAvailable) add("NIGHT")
                            if (portraitAvailable) add("PORTRAIT")
                            if (caps.closeFocusAvailable) add("MACRO")
                            if (caps.supports48MpJpeg) add("48MP")
                        }
                        val extensionMode = when (selectedPhotoMode) {
                            "HDR" -> ExtensionMode.HDR
                            "NIGHT" -> ExtensionMode.NIGHT
                            "PORTRAIT" -> ExtensionMode.BOKEH
                            else -> ExtensionMode.NONE
                        }
                        val chosenSelector = if (extensionMode != ExtensionMode.NONE &&
                            manager.isExtensionAvailable(baseSelector, extensionMode)) {
                            manager.getExtensionEnabledCameraSelector(baseSelector, extensionMode)
                        } else {
                            if (selectedPhotoMode in setOf("HDR", "NIGHT", "PORTRAIT")) {
                                photoModeStatus = "$selectedPhotoMode is not supported by this camera"
                                selectedPhotoMode = "PHOTO"
                            }
                            baseSelector
                        }
                        provider.unbindAll()
                        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                        camera = provider.bindToLifecycle(lifecycleOwner, chosenSelector, preview, imageCapture)
                        imageCapture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                        zoomRatio = 1f
                        camera?.cameraControl?.setZoomRatio(zoomRatio)
                        if (selectedPhotoMode == "MACRO" && caps.closeFocusAvailable) {
                            val point = previewView.meteringPointFactory.createPoint(
                                previewView.width.coerceAtLeast(1) / 2f,
                                previewView.height.coerceAtLeast(1) / 2f
                            )
                            val action = FocusMeteringAction.Builder(point)
                                .setAutoCancelDuration(5, TimeUnit.SECONDS).build()
                            camera?.cameraControl?.startFocusAndMetering(action)
                            photoModeStatus = "Macro close-focus AF enabled • lens support dependent"
                        } else if (selectedPhotoMode == "48MP") {
                            photoModeStatus = "48MP-class output detected: ${caps.maxJpegSize?.width}×${caps.maxJpegSize?.height}; capture size verification pending"
                        } else {
                            photoModeStatus = when (selectedPhotoMode) {
                                "HDR" -> "CameraX HDR extension active"
                                "NIGHT" -> "CameraX Night extension active"
                                "PORTRAIT" -> "CameraX Bokeh extension active"
                                else -> "Standard photo mode"
                            }
                        }
                        proStatus = "Camera connected • $selectedPhotoMode"
                        rawSupported = RawDngCapture.isRawSupported(context, lensFacing)
                        rawMessage = if (rawSupported) "RAW/DNG available on this lens" else "RAW/DNG not supported on this lens"
                    } catch (error: Exception) {
                        cameraError = error.localizedMessage ?: "Camera extension could not be started."
                    }
                }, ContextCompat.getMainExecutor(context))
            } catch (error: Exception) {
                cameraError = error.localizedMessage ?: "Camera could not be started."
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose { cameraProvider?.unbindAll() }
    }

    fun savePhoto(onComplete: (Boolean) -> Unit = {}) {
        val name = "CAM_MAX_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date()) + ".jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Cam Max")
        }
        val output = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ).build()
        imageCapture.takePicture(output, ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                    if (selectedPhotoMode == "48MP" && results.savedUri != null) {
                        try {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            context.contentResolver.openInputStream(results.savedUri!!)?.use {
                                BitmapFactory.decodeStream(it, null, bounds)
                            }
                            photoModeStatus = "Saved JPEG: ${bounds.outWidth}×${bounds.outHeight}"
                        } catch (_: Exception) {
                            photoModeStatus = "48MP capture saved; image dimensions could not be read"
                        }
                    }
                    onComplete(true)
                    Toast.makeText(context, "Photo saved", Toast.LENGTH_SHORT).show()
                }
                override fun onError(exception: ImageCaptureException) {
                    captureBusy = false
                    onComplete(false)
                    Toast.makeText(context, "Capture failed: ${exception.message}", Toast.LENGTH_LONG).show()
                }
            })
    }

    fun startBurst(remaining: Int) {
        if (remaining <= 0) {
            captureBusy = false
            return
        }
        savePhoto { success ->
            if (!success) {
                captureBusy = false
            } else if (remaining > 1) {
                Handler(Looper.getMainLooper()).postDelayed(
                    { startBurst(remaining - 1) }, 180L
                )
            } else {
                captureBusy = false
            }
        }
    }

    fun startPhotoCapture() {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        if (captureBusy) return
        captureBusy = true
        fun countdownAndCapture(left: Int) {
            captureCountdown = left
            if (left <= 0) {
                captureCountdown = 0
                if (burstCount > 1) startBurst(burstCount) else savePhoto { _ -> captureBusy = false }
            } else {
                Handler(Looper.getMainLooper()).postDelayed({ countdownAndCapture(left - 1) }, 1000L)
            }
        }
        countdownAndCapture(timerSeconds)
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

    Surface(Modifier.fillMaxSize(), color = Color.Black) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
                .padding(top = 8.dp)
                .background(Color.Black),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Camera-style top control strip
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraTopAction(if (flashEnabled) "⚡" else "ϟ", "FLASH") {
                    flashEnabled = !flashEnabled
                    imageCapture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                }
                CameraTopAction(if (lensFacing == CameraSelector.LENS_FACING_BACK) "◎" else "◉", "FLIP") {
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                }
                CameraTopAction("48", "MP") { proStatus = "Photo resolution depends on camera support" }
                CameraTopAction("●", "PRO") { showPro = !showPro }
                CameraTopAction("☰", "MENU") { showModes = !showModes; showPro = false }
            }

            // Edge-to-edge live preview, like the reference camera UI
            Box(
                Modifier.weight(1f).fillMaxWidth().background(Color(0xFF111111)),
                contentAlignment = Alignment.Center
            ) {
                if (hasCameraPermission) {
                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    cameraError?.let {
                        Text(it, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter)
                            .padding(12.dp).background(Color(0xAA000000), RoundedCornerShape(8.dp)).padding(10.dp))
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Camera permission needed", color = Color.White)
                        CameraPill("ALLOW CAMERA", true) { permissionLauncher.launch(Manifest.permission.CAMERA) }
                    }
                }
                Text("ⓘ", color = Color.White, fontSize = 20.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(16.dp))
            }

            if (showModes) {
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF111111)).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("PHOTO MODES", color = Color(0xFFFFD21F), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    val modes = listOf("PHOTO", "HDR", "NIGHT", "PORTRAIT", "MACRO", "48MP", "PANORAMA", "TIMER", "BURST")
                    modes.chunked(3).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            group.forEach { mode ->
                                val enabled = mode in availableModes
                                CameraPill(mode, selectedPhotoMode == mode, onClick = {
                                    if (enabled) {
                                        when (mode) {
                                            "TIMER" -> { timerSeconds = 3; selectedPhotoMode = "PHOTO" }
                                            "BURST" -> { burstCount = 3; selectedPhotoMode = "PHOTO" }
                                            else -> selectedPhotoMode = mode
                                        }
                                        showModes = false
                                    } else {
                                        photoModeStatus = when (mode) {
                                            "PANORAMA" -> "Panorama stitching is not implemented yet"
                                            "48MP" -> "This camera does not expose a 48MP-class JPEG stream"
                                            "MACRO" -> "Close-focus capability is not reported by this lens"
                                            else -> "$mode is not supported by this camera"
                                        }
                                    }
                                })
                            }
                        }
                    }
                    Text(photoModeStatus, color = Color.LightGray, fontSize = 10.sp)
                    photoCapabilities?.let { caps ->
                        Text("Max JPEG: ${caps.maxJpegSize?.width ?: 0}×${caps.maxJpegSize?.height ?: 0}",
                            color = Color.Gray, fontSize = 10.sp)
                    }
                }
            }

            // Quick manual readouts
            Row(
                Modifier.fillMaxWidth().background(Color.Black).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickCameraValue("WB", when (whiteBalance) {
                    CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT -> "DAY"
                    CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT -> "CLOUD"
                    CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT -> "TUNG"
                    else -> "AUTO"
                }) { showPro = true }
                QuickCameraValue("F", if (afLocked) "LOCK" else "AUTO") { showPro = true }
                QuickCameraValue("S", shutterLabel(shutterIndex.toInt()).removeSuffix(" s")) { showPro = true }
                QuickCameraValue("ISO", if (iso == 200f) "AUTO" else iso.toInt().toString(), true) { showPro = true }
                QuickCameraValue("EV", String.format(Locale.US, "%.0f", exposureCompensation)) { showPro = true }
            }

            // M5: real self-timer and sequential burst capture settings
            Row(
                Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TIMER", color = Color.LightGray, fontSize = 10.sp)
                listOf(0, 3, 5, 10).forEach { seconds ->
                    CameraPill(if (timerSeconds == seconds) if (seconds == 0) "OFF" else "${seconds}s" else if (seconds == 0) "OFF" else "${seconds}s",
                        timerSeconds == seconds) { timerSeconds = seconds }
                }
                Spacer(Modifier.width(4.dp))
                Text("BURST", color = Color.LightGray, fontSize = 10.sp)
                listOf(1, 3, 5).forEach { count ->
                    CameraPill("${count}x", burstCount == count) { burstCount = count }
                }
            }
            if (captureCountdown > 0) {
                Text(
                    captureCountdown.toString(),
                    color = Color(0xFFFFD21F),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().background(Color.Black).padding(8.dp)
                )
            }

            Text(photoModeStatus, color = Color.LightGray, fontSize = 9.sp, modifier = Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 12.dp, vertical = 3.dp))

            // Yellow exposure / zoom-style control scale
            Row(
                Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 28.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFFFD21F))
                    .clickable { showPro = !showPro }, contentAlignment = Alignment.Center) {
                    Text("A", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 17.sp)
                }
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        repeat(19) {
                            Box(Modifier.width(2.dp).height(if (it % 3 == 0) 19.dp else 12.dp)
                                .background(Color(0xFF777777)))
                        }
                    }
                    Slider(
                        value = exposureCompensation.coerceIn(-2f, 2f),
                        onValueChange = { exposureCompensation = it },
                        valueRange = -2f..2f,
                        modifier = Modifier.height(28.dp)
                    )
                }
            }

            if (showPro) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState())
                        .background(Color(0xFF101010)).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("PRO CONTROLS", color = Color(0xFFFFD21F), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        CameraPill("APPLY", true, ::applyManualSettings)
                    }
                    ProSlider("ISO", iso.toInt().toString(), iso, 100f..3200f) { iso = it }
                    ProSlider("SHUTTER", shutterLabel(shutterIndex.toInt()), shutterIndex, 0f..5f) { shutterIndex = it }
                    ProSlider("FOCUS", String.format(Locale.US, "%.1f D", focusDistance), focusDistance, 0f..10f) { focusDistance = it }
                    Text("WHITE BALANCE", color = Color.LightGray, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        CameraPill("AUTO", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_AUTO) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_AUTO }
                        CameraPill("DAY", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT }
                        CameraPill("CLOUD", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT }
                        CameraPill("TUNG", whiteBalance == CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT) { whiteBalance = CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT }
                    }
                    CameraPill(if (aeLocked) "AE LOCK ON" else "AE LOCK", aeLocked) { aeLocked = !aeLocked }
                    Text(proStatus, color = Color.LightGray, fontSize = 10.sp)
                    CameraPill(if (rawSupported) "CAPTURE RAW DNG" else "RAW NOT SUPPORTED", rawSupported, onClick = {
                        if (!rawSupported || cameraProvider == null) {
                            rawMessage = "RAW capture is unavailable for this camera"
                        } else {
                            rawMessage = "Capturing RAW…"
                            cameraProvider?.unbindAll()
                            RawDngCapture.capture(context, lensFacing,
                                onSuccess = { fileName -> rawMessage = "Saved $fileName"; rawRebindKey += 1 },
                                onError = { message -> rawMessage = message; rawRebindKey += 1 })
                        }
                    })
                    Text(rawMessage, color = Color.LightGray, fontSize = 10.sp)
                }
            }

            // Capture controls
            Row(
                Modifier.fillMaxWidth().background(Color.Black).height(112.dp).padding(horizontal = 38.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(Color(0xFF242424))
                    .clickable { Toast.makeText(context, "Recent photo preview", Toast.LENGTH_SHORT).show() },
                    contentAlignment = Alignment.Center) { Text("▧", color = Color.White, fontSize = 25.sp) }

                Box(
                    Modifier.size(82.dp).clip(CircleShape).background(Color(0xFF292929)).padding(7.dp)
                        .clip(CircleShape).background(if (captureBusy) Color(0xFFFFD21F) else Color.White)
                        .clickable { startPhotoCapture() },
                    contentAlignment = Alignment.Center
                ) {
                    if (captureBusy) Text("…", color = Color.Black, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }

                Box(Modifier.size(54.dp).clip(CircleShape).background(Color(0xFF242424))
                    .clickable { Toast.makeText(context, "Video mode is planned for the video milestone", Toast.LENGTH_SHORT).show() },
                    contentAlignment = Alignment.Center) { Text("▣", color = Color.White, fontSize = 24.sp) }
            }
        }
    }
}

private fun shutterLabel(index: Int): String {
    val values = listOf("1/30", "1/60", "1/125", "1/250", "1/500", "1/1000")
    return values[index.coerceIn(values.indices)] + " s"
}


@Composable
private fun CameraTopAction(symbol: String, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 3.dp, vertical = 5.dp)) {
        Text(symbol, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color(0xFFBDBDBD), fontSize = 8.sp, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun QuickCameraValue(label: String, value: String, selected: Boolean = false, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 3.dp, vertical = 5.dp)) {
        Text(label, color = if (selected) Color(0xFFFFD21F) else Color.White,
            fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(value, color = if (selected) Color(0xFFFFD21F) else Color.White,
            fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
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
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Color(0xFFFFD21F) else Color(0xFF252B35))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp)
    )
}
