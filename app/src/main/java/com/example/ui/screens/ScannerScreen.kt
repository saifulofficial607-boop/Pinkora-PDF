package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaActionSound
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.engine.ImageProcessor
import com.example.model.CropQuad
import com.example.model.ScanMode
import com.example.ui.theme.PinkoraPrimary
import java.io.File
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    capturedCount: Int,
    defaultAutoCapture: Boolean,
    defaultFlash: Boolean,
    shutterSoundEnabled: Boolean,
    onCapturedImageFile: (File, Boolean) -> Unit,
    onIdCardCaptured: (front: File, back: File) -> Unit,
    onBookSpreadCaptured: (File) -> Unit,
    onOpenGallery: () -> Unit,
    onFinishScanning: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    BackHandler { onClose() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var scanMode by remember { mutableStateOf(ScanMode.BATCH) }
    var flashEnabled by remember { mutableStateOf(defaultFlash) }
    var autoCaptureEnabled by remember { mutableStateOf(defaultAutoCapture) }
    var gridEnabled by remember { mutableStateOf(true) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    // ID Card two-step state
    var pendingIdFrontFile by remember { mutableStateOf<File?>(null) }

    // Real-time live document outline quad + stability counter
    var liveQuad by remember { mutableStateOf<CropQuad?>(null) }
    var stableFrames by remember { mutableIntStateOf(0) }
    var lastAutoCaptureMs by remember { mutableLongStateOf(0L) }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val shutterSound = remember { runCatching { MediaActionSound() }.getOrNull() }

    DisposableEffect(Unit) {
        shutterSound?.load(MediaActionSound.SHUTTER_CLICK)
        onDispose {
            analysisExecutor.shutdown()
            runCatching { shutterSound?.release() }
        }
    }

    fun triggerCapture() {
        val cap = imageCapture ?: return
        if (isCapturing) return
        isCapturing = true
        if (shutterSoundEnabled) runCatching { shutterSound?.play(MediaActionSound.SHUTTER_CLICK) }
        val outFile = File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
        val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
        cap.takePicture(
            opts,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    isCapturing = false
                    stableFrames = 0
                    lastAutoCaptureMs = System.currentTimeMillis()
                    when (scanMode) {
                        ScanMode.SINGLE -> {
                            onCapturedImageFile(outFile, true)
                            onFinishScanning()
                        }
                        ScanMode.BATCH -> {
                            onCapturedImageFile(outFile, true)
                        }
                        ScanMode.ID_CARD -> {
                            val front = pendingIdFrontFile
                            if (front == null) {
                                pendingIdFrontFile = outFile
                            } else {
                                pendingIdFrontFile = null
                                onIdCardCaptured(front, outFile)
                            }
                        }
                        ScanMode.BOOK -> {
                            onBookSpreadCaptured(outFile)
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    cameraError = exception.message ?: "Capture failed."
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (!hasCameraPermission) {
            CameraPermissionDeniedView(
                rationale = if (permissionRequestedOnce) {
                    stringResource(R.string.camera_permission_denied)
                } else {
                    stringResource(R.string.camera_permission_rationale)
                },
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenAppSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    runCatching { context.startActivity(intent) }
                },
                onImportGallery = onOpenGallery,
                onClose = onClose
            )
        } else {
            val previewView = remember {
                PreviewView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }

            DisposableEffect(lifecycleOwner) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val mainExec = ContextCompat.getMainExecutor(context)
                var provider: ProcessCameraProvider? = null
                var lastAnalysisMs = 0L

                cameraProviderFuture.addListener({
                    runCatching {
                        provider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .setFlashMode(if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF)
                            .build()

                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(analysisExecutor) { proxy ->
                            val now = System.currentTimeMillis()
                            if (now - lastAnalysisMs >= 140L) {
                                lastAnalysisMs = now
                                val detected = runCatching { ImageProcessor.detectQuadFromImageProxy(proxy) }.getOrNull()
                                mainExec.execute {
                                    if (detected != null && ImageProcessor.isQuadStable(liveQuad, detected)) {
                                        stableFrames++
                                    } else {
                                        stableFrames = 0
                                    }
                                    liveQuad = detected
                                    if (autoCaptureEnabled &&
                                        detected != null &&
                                        stableFrames >= 6 &&
                                        !isCapturing &&
                                        now - lastAutoCaptureMs > 2400L
                                    ) {
                                        triggerCapture()
                                    }
                                }
                            }
                            proxy.close()
                        }

                        imageCapture = capture
                        provider?.unbindAll()
                        cameraRef = provider?.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture,
                            analysis
                        )
                    }.onFailure { err ->
                        cameraError = err.message ?: "Camera preview could not start on this device."
                    }
                }, mainExec)

                onDispose {
                    runCatching { provider?.unbindAll() }
                }
            }

            LaunchedEffect(flashEnabled, imageCapture) {
                imageCapture?.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                cameraRef?.cameraControl?.enableTorch(flashEnabled)
            }

            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

            val quadStable = stableFrames >= 3 && liveQuad != null
            val outlineColor by animateColorAsState(
                targetValue = if (quadStable) Color(0xFF1FA971) else PinkoraPrimary,
                label = "quadColor"
            )

            // Live Edge Detection Quad + Optional Rule-of-Thirds Grid Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (gridEnabled) {
                    val gridColor = Color.White.copy(alpha = 0.22f)
                    drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.dp.toPx())
                    drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1.dp.toPx())
                }

                val q = liveQuad
                if (q != null) {
                    val p0 = Offset(q.topLeft.x * size.width, q.topLeft.y * size.height)
                    val p1 = Offset(q.topRight.x * size.width, q.topRight.y * size.height)
                    val p2 = Offset(q.bottomRight.x * size.width, q.bottomRight.y * size.height)
                    val p3 = Offset(q.bottomLeft.x * size.width, q.bottomLeft.y * size.height)
                    val path = Path().apply {
                        moveTo(p0.x, p0.y)
                        lineTo(p1.x, p1.y)
                        lineTo(p2.x, p2.y)
                        lineTo(p3.x, p3.y)
                        close()
                    }
                    drawPath(path, outlineColor.copy(alpha = 0.14f))
                    drawPath(path, outlineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    listOf(p0, p1, p2, p3).forEach { corner ->
                        drawCircle(Color.White, radius = 6.dp.toPx(), center = corner)
                        drawCircle(outlineColor, radius = 4.dp.toPx(), center = corner)
                    }
                } else {
                    val padX = size.width * 0.08f
                    val padY = size.height * 0.16f
                    val left = padX
                    val top = padY
                    val right = size.width - padX
                    val bottom = size.height - padY
                    val len = size.minDimension * 0.08f
                    val stroke = 3.dp.toPx()
                    drawLine(PinkoraPrimary, Offset(left, top), Offset(left + len, top), stroke, StrokeCap.Round)
                    drawLine(PinkoraPrimary, Offset(left, top), Offset(left, top + len), stroke, StrokeCap.Round)
                    drawLine(PinkoraPrimary, Offset(right - len, top), Offset(right, top), stroke, StrokeCap.Round)
                    drawLine(PinkoraPrimary, Offset(right, top), Offset(right, top + len), stroke, StrokeCap.Round)
                    drawLine(PinkoraPrimary, Offset(left, bottom), Offset(left + len, bottom), stroke, StrokeCap.Round)
                    drawLine(PinkoraPrimary, Offset(left, bottom - len), Offset(left, bottom), stroke, StrokeCap.Round)
                    drawLine(PinkoraPrimary, Offset(right - len, bottom), Offset(right, bottom), stroke, StrokeCap.Round)
                    drawLine(PinkoraPrimary, Offset(right, bottom - len), Offset(right, bottom), stroke, StrokeCap.Round)
                }
            }

            // Top Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.58f))
                        .testTag("scanner_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close scanner", tint = Color.White)
                }

                val statusLabel = when {
                    scanMode == ScanMode.ID_CARD && pendingIdFrontFile == null -> "ID Card: Capture FRONT"
                    scanMode == ScanMode.ID_CARD && pendingIdFrontFile != null -> "ID Card: Capture BACK"
                    scanMode == ScanMode.BOOK -> "Book Mode: Align 2-page spread"
                    quadStable -> "Document Locked"
                    capturedCount > 0 -> "$capturedCount ${if (capturedCount == 1) "page" else "pages"} ready"
                    else -> "Align page inside frame"
                }

                Surface(shape = RoundedCornerShape(20.dp), color = Color.Black.copy(alpha = 0.62f)) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (quadStable) Color(0xFF8FF0C4) else Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { autoCaptureEnabled = !autoCaptureEnabled },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f))
                            .testTag("scanner_auto_capture_toggle")
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Auto-capture",
                            tint = if (autoCaptureEnabled) Color(0xFF1FA971) else Color.White
                        )
                    }
                    IconButton(
                        onClick = { gridEnabled = !gridEnabled },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f))
                            .testTag("scanner_grid_toggle")
                    ) {
                        Icon(
                            if (gridEnabled) Icons.Default.GridOn else Icons.Default.GridOff,
                            contentDescription = "Grid toggle",
                            tint = if (gridEnabled) PinkoraPrimary else Color.White
                        )
                    }
                    IconButton(
                        onClick = { flashEnabled = !flashEnabled },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f))
                            .testTag("scanner_flash_toggle")
                    ) {
                        Icon(
                            if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Flash toggle",
                            tint = if (flashEnabled) PinkoraPrimary else Color.White
                        )
                    }
                }
            }

            cameraError?.let { err ->
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Camera Unavailable", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(onClick = onOpenGallery) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import from Gallery")
                        }
                    }
                }
            }

            // Bottom Capture Dock + Scan Mode Selector
            Surface(
                modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                color = Color.Black.copy(alpha = 0.78f)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp, top = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScanMode.entries.forEach { mode ->
                            FilterChip(
                                selected = scanMode == mode,
                                onClick = {
                                    scanMode = mode
                                    if (mode != ScanMode.ID_CARD) pendingIdFrontFile = null
                                },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PinkoraPrimary,
                                    selectedLabelColor = Color.White,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenGallery)
                                .padding(8.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("Gallery", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }

                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .border(4.dp, Color.White, CircleShape)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(if (isCapturing) PinkoraPrimary.copy(alpha = 0.5f) else PinkoraPrimary)
                                .clickable(enabled = !isCapturing && imageCapture != null) { triggerCapture() }
                                .testTag("scanner_capture_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            } else {
                                Icon(Icons.Default.CameraAlt, contentDescription = "Capture page", tint = Color.White)
                            }
                        }

                        if (capturedCount > 0) {
                            Button(
                                onClick = onFinishScanning,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PinkoraPrimary),
                                modifier = Modifier.height(48.dp).testTag("scanner_done_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Review ($capturedCount)")
                            }
                        } else {
                            Spacer(modifier = Modifier.width(72.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionDeniedView(
    rationale: String,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onImportGallery: () -> Unit,
    onClose: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(80.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text("Camera Access Needed", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(8.dp))
            Text(rationale, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Allow Camera")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenAppSettings, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Open App Settings")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onImportGallery,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Text("Import Photos from Gallery Instead")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Back")
            }
        }
    }
}
