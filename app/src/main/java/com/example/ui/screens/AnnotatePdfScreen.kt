package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PdfDocumentEntity
import com.example.engine.ImageProcessor
import com.example.engine.OverlayToolType
import com.example.engine.PageAnnotationOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotatePdfScreen(
    document: PdfDocumentEntity?,
    savedSignatures: List<File>,
    onSaveSignatureBitmap: (Bitmap, String, (File) -> Unit) -> Unit,
    onSaveAnnotatedPdf: (PdfDocumentEntity, Map<Int, List<PageAnnotationOverlay>>, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var currentPage by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(0) }
    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    var rendererHolder by remember { mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null) }

    var activeTool by remember { mutableStateOf(OverlayToolType.PEN) }
    var activeColor by remember { mutableStateOf(Color(0xFFE83E8C)) }
    val pageOverlays = remember { mutableStateMapOf<Int, List<PageAnnotationOverlay>>() }
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    var pendingTextDialogPos by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var textInput by remember { mutableStateOf("") }
    var showStampPicker by remember { mutableStateOf(false) }
    var showSigPadDialog by remember { mutableStateOf(false) }
    var selectedSigPath by remember { mutableStateOf(savedSignatures.firstOrNull()?.absolutePath) }

    val sigImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val bmp = ImageProcessor.decodeSampledBitmapFromUri(context, uri, 600)
            if (bmp != null) {
                onSaveSignatureBitmap(bmp, "img_sig") { file ->
                    selectedSigPath = file.absolutePath
                    activeTool = OverlayToolType.SIGNATURE
                }
            }
        }
    }

    val file = remember(document?.filePath) { document?.filePath?.let { File(it) } }

    DisposableEffect(file?.absolutePath) {
        if (file == null || !file.exists()) {
            onDispose {}
        } else {
            val holder = runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val ren = PdfRenderer(pfd)
                pfd to ren
            }.getOrNull()
            rendererHolder = holder
            totalPages = holder?.second?.pageCount ?: 0
            onDispose {
                pageBmp?.recycle()
                holder?.let { (p, r) -> runCatching { r.close() }; runCatching { p.close() } }
            }
        }
    }

    LaunchedEffect(rendererHolder, currentPage) {
        val (_, ren) = rendererHolder ?: return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                ren.openPage(currentPage).use { p ->
                    val tw = 1100
                    val th = (tw * (p.height.toFloat() / p.width.coerceAtLeast(1))).roundToInt().coerceIn(200, 2000)
                    Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(AndroidColor.WHITE)
                        p.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }.getOrNull()
        }
        pageBmp?.recycle()
        pageBmp = bmp
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Annotate & Sign") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = {
                        val list = pageOverlays[currentPage].orEmpty()
                        if (list.isNotEmpty()) pageOverlays[currentPage] = list.dropLast(1)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    Button(
                        onClick = {
                            document?.let { doc ->
                                val outName = doc.displayName.removeSuffix(".pdf") + "_Annotated"
                                onSaveAnnotatedPdf(doc, pageOverlays.toMap(), outName)
                            }
                        },
                        enabled = document != null,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save PDF")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Color(0xFFE83E8C), Color(0xFF1A1619), Color(0xFF1565C0),
                            Color(0xFF1FA971), Color(0xFFFFD54F), Color(0xFFD9364F)
                        ).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (activeColor == c) 3.dp else 1.dp, Color.White, CircleShape)
                                    .clickable { activeColor = c }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = activeTool == OverlayToolType.PEN, onClick = { activeTool = OverlayToolType.PEN }, leadingIcon = { Icon(Icons.Default.Draw, null, modifier = Modifier.size(16.dp)) }, label = { Text("Pen") })
                        FilterChip(selected = activeTool == OverlayToolType.HIGHLIGHT, onClick = { activeTool = OverlayToolType.HIGHLIGHT }, leadingIcon = { Icon(Icons.Default.Highlight, null, modifier = Modifier.size(16.dp)) }, label = { Text("Highlight") })
                        FilterChip(selected = activeTool == OverlayToolType.TEXT, onClick = { activeTool = OverlayToolType.TEXT }, leadingIcon = { Icon(Icons.Default.TextFields, null, modifier = Modifier.size(16.dp)) }, label = { Text("Text/Fill") })
                        FilterChip(selected = activeTool == OverlayToolType.SIGNATURE, onClick = { showSigPadDialog = true }, leadingIcon = { Icon(Icons.Default.EditNote, null, modifier = Modifier.size(16.dp)) }, label = { Text("Signature") })
                        FilterChip(selected = activeTool == OverlayToolType.STAMP, onClick = { showStampPicker = true }, leadingIcon = { Icon(Icons.Default.Verified, null, modifier = Modifier.size(16.dp)) }, label = { Text("Stamp") })
                        FilterChip(selected = activeTool == OverlayToolType.RECTANGLE, onClick = { activeTool = OverlayToolType.RECTANGLE }, leadingIcon = { Icon(Icons.Default.CropSquare, null, modifier = Modifier.size(16.dp)) }, label = { Text("Box") })
                        FilterChip(selected = activeTool == OverlayToolType.CIRCLE, onClick = { activeTool = OverlayToolType.CIRCLE }, leadingIcon = { Icon(Icons.Default.Circle, null, modifier = Modifier.size(16.dp)) }, label = { Text("Circle") })
                    }
                    if (totalPages > 1) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (currentPage > 0) currentPage-- }, enabled = currentPage > 0) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                            }
                            Text("Page ${currentPage + 1} / $totalPages")
                            IconButton(onClick = { if (currentPage < totalPages - 1) currentPage++ }, enabled = currentPage < totalPages - 1) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background).padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = pageBmp
            if (bmp == null) {
                CircularProgressIndicator()
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val scale = minOf(constraints.maxWidth.toFloat() / bmp.width, constraints.maxHeight.toFloat() / bmp.height)
                    val dw = (bmp.width * scale)
                    val dh = (bmp.height * scale)
                    val left = (constraints.maxWidth - dw) / 2f
                    val top = (constraints.maxHeight - dh) / 2f

                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Annotate PDF page",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activeTool, activeColor, currentPage, dw, dh, selectedSigPath) {
                                detectTapGestures { tap ->
                                    val nx = ((tap.x - left) / dw).coerceIn(0.05f, 0.95f)
                                    val ny = ((tap.y - top) / dh).coerceIn(0.05f, 0.95f)
                                    when (activeTool) {
                                        OverlayToolType.TEXT -> {
                                            textInput = ""
                                            pendingTextDialogPos = nx to ny
                                        }
                                        OverlayToolType.RECTANGLE, OverlayToolType.CIRCLE -> {
                                            val item = PageAnnotationOverlay(activeTool, activeColor.toArgb(), xNorm = nx, yNorm = ny, wNorm = 0.22f, hNorm = 0.12f)
                                            pageOverlays[currentPage] = pageOverlays[currentPage].orEmpty() + item
                                        }
                                        OverlayToolType.SIGNATURE -> {
                                            val path = selectedSigPath
                                            if (path != null) {
                                                val item = PageAnnotationOverlay(OverlayToolType.SIGNATURE, activeColor.toArgb(), xNorm = nx, yNorm = ny, wNorm = 0.28f, hNorm = 0.12f, imagePath = path)
                                                pageOverlays[currentPage] = pageOverlays[currentPage].orEmpty() + item
                                            } else showSigPadDialog = true
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                            .pointerInput(activeTool, activeColor, currentPage, dw, dh) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        if (activeTool == OverlayToolType.PEN || activeTool == OverlayToolType.HIGHLIGHT) {
                                            activeStroke = listOf(((start.x - left) / dw).coerceIn(0f, 1f) to ((start.y - top) / dh).coerceIn(0f, 1f))
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        if (activeTool == OverlayToolType.PEN || activeTool == OverlayToolType.HIGHLIGHT) {
                                            change.consume()
                                            val pos = change.position
                                            activeStroke = activeStroke + (((pos.x - left) / dw).coerceIn(0f, 1f) to ((pos.y - top) / dh).coerceIn(0f, 1f))
                                        }
                                    },
                                    onDragEnd = {
                                        if (activeStroke.size >= 2) {
                                            val ov = PageAnnotationOverlay(
                                                tool = activeTool,
                                                colorInt = activeColor.toArgb(),
                                                strokeWidthNorm = if (activeTool == OverlayToolType.HIGHLIGHT) 0.025f else 0.006f,
                                                normalizedPoints = activeStroke
                                            )
                                            pageOverlays[currentPage] = pageOverlays[currentPage].orEmpty() + ov
                                        }
                                        activeStroke = emptyList()
                                    }
                                )
                            }
                    ) {
                        val list = pageOverlays[currentPage].orEmpty()
                        list.forEach { ov ->
                            when (ov.tool) {
                                OverlayToolType.PEN, OverlayToolType.HIGHLIGHT -> if (ov.normalizedPoints.size >= 2) {
                                    val p = Path()
                                    ov.normalizedPoints.forEachIndexed { idx, (nx, ny) ->
                                        val px = left + nx * dw; val py = top + ny * dh
                                        if (idx == 0) p.moveTo(px, py) else p.lineTo(px, py)
                                    }
                                    drawPath(
                                        p,
                                        color = Color(ov.colorInt).copy(alpha = if (ov.tool == OverlayToolType.HIGHLIGHT) 0.35f else 1f),
                                        style = Stroke(width = (ov.strokeWidthNorm * dw).coerceAtLeast(3f), cap = StrokeCap.Round)
                                    )
                                }
                                OverlayToolType.RECTANGLE -> {
                                    val rw = ov.wNorm * dw; val rh = ov.hNorm * dh
                                    drawRect(Color(ov.colorInt), Offset(left + ov.xNorm * dw - rw / 2, top + ov.yNorm * dh - rh / 2), Size(rw, rh), style = Stroke(3.dp.toPx()))
                                }
                                OverlayToolType.CIRCLE -> {
                                    drawCircle(Color(ov.colorInt), (ov.wNorm * dw) / 2f, Offset(left + ov.xNorm * dw, top + ov.yNorm * dh), style = Stroke(3.dp.toPx()))
                                }
                                OverlayToolType.TEXT, OverlayToolType.STAMP, OverlayToolType.SIGNATURE -> {
                                    drawCircle(Color(ov.colorInt), 8.dp.toPx(), Offset(left + ov.xNorm * dw, top + ov.yNorm * dh))
                                }
                            }
                        }
                        if (activeStroke.size >= 2) {
                            val p = Path()
                            activeStroke.forEachIndexed { idx, (nx, ny) ->
                                val px = left + nx * dw; val py = top + ny * dh
                                if (idx == 0) p.moveTo(px, py) else p.lineTo(px, py)
                            }
                            drawPath(
                                p,
                                color = activeColor.copy(alpha = if (activeTool == OverlayToolType.HIGHLIGHT) 0.35f else 1f),
                                style = Stroke(width = if (activeTool == OverlayToolType.HIGHLIGHT) 18f else 6f, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }
        }
    }

    pendingTextDialogPos?.let { (nx, ny) ->
        AlertDialog(
            onDismissRequest = { pendingTextDialogPos = null },
            title = { Text("Add Text / Form Fill") },
            text = {
                OutlinedTextField(value = textInput, onValueChange = { textInput = it }, label = { Text("Enter text") }, singleLine = false)
            },
            confirmButton = {
                Button(onClick = {
                    if (textInput.isNotBlank()) {
                        pageOverlays[currentPage] = pageOverlays[currentPage].orEmpty() +
                            PageAnnotationOverlay(OverlayToolType.TEXT, activeColor.toArgb(), text = textInput.trim(), xNorm = nx, yNorm = ny)
                    }
                    pendingTextDialogPos = null
                }) { Text("Place Text") }
            },
            dismissButton = { TextButton(onClick = { pendingTextDialogPos = null }) { Text("Cancel") } }
        )
    }

    if (showStampPicker) {
        AlertDialog(
            onDismissRequest = { showStampPicker = false },
            title = { Text("Choose Stamp") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("APPROVED", "VERIFIED", "CONFIDENTIAL", "PAID", "DRAFT").forEach { stamp ->
                        OutlinedButton(
                            onClick = {
                                pageOverlays[currentPage] = pageOverlays[currentPage].orEmpty() +
                                    PageAnnotationOverlay(OverlayToolType.STAMP, activeColor.toArgb(), text = stamp, xNorm = 0.72f, yNorm = 0.22f, wNorm = 0.34f, hNorm = 0.1f)
                                showStampPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stamp, fontWeight = FontWeight.Bold) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showStampPicker = false }) { Text("Close") } }
        )
    }

    if (showSigPadDialog) {
        SignatureCreatorDialog(
            savedSignatures = savedSignatures,
            onSelectSaved = { file ->
                selectedSigPath = file.absolutePath
                activeTool = OverlayToolType.SIGNATURE
                showSigPadDialog = false
            },
            onPickImage = {
                showSigPadDialog = false
                sigImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSaveDrawn = { bmp ->
                onSaveSignatureBitmap(bmp, "drawn_sig") { file ->
                    selectedSigPath = file.absolutePath
                    activeTool = OverlayToolType.SIGNATURE
                    showSigPadDialog = false
                }
            },
            onDismiss = { showSigPadDialog = false }
        )
    }
}

@Composable
private fun SignatureCreatorDialog(
    savedSignatures: List<File>,
    onSelectSaved: (File) -> Unit,
    onPickImage: () -> Unit,
    onSaveDrawn: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentPts by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var typedSig by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create or Pick E-Signature") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Draw below (then tap the PDF page to place):", style = MaterialTheme.typography.bodySmall)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { currentPts = listOf(it) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentPts = currentPts + change.position
                                    },
                                    onDragEnd = {
                                        if (currentPts.size >= 2) strokes.add(currentPts)
                                        currentPts = emptyList()
                                    }
                                )
                            }
                    ) {
                        val paintColor = Color(0xFF1A1619)
                        (strokes + listOf(currentPts)).forEach { line ->
                            if (line.size >= 2) {
                                val p = Path()
                                line.forEachIndexed { idx, pt -> if (idx == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y) }
                                drawPath(p, paintColor, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                            }
                        }
                    }
                }
                OutlinedTextField(value = typedSig, onValueChange = { typedSig = it }, label = { Text("Or Type Signature") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { strokes.clear() }, modifier = Modifier.weight(1f)) { Text("Clear Pad") }
                    OutlinedButton(onClick = onPickImage, modifier = Modifier.weight(1f)) { Text("Pick Image") }
                }
                if (savedSignatures.isNotEmpty()) {
                    Text("Saved Signatures (${savedSignatures.size}):", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        savedSignatures.take(5).forEachIndexed { idx, f ->
                            OutlinedButton(onClick = { onSelectSaved(f) }) { Text("Sig #${idx + 1}") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val bmp = Bitmap.createBitmap(600, 220, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bmp)
                canvas.drawColor(AndroidColor.TRANSPARENT)
                if (typedSig.isNotBlank()) {
                    val tp = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.BLACK
                        textSize = 68f
                        isFakeBoldText = true
                        textSkewX = -0.25f
                    }
                    canvas.drawText(typedSig.take(24), 28f, 140f, tp)
                } else {
                    val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.BLACK
                        style = AndroidPaint.Style.STROKE
                        strokeWidth = 7f
                        strokeCap = AndroidPaint.Cap.ROUND
                    }
                    strokes.forEach { s ->
                        val path = AndroidPath()
                        s.forEachIndexed { i, pt ->
                            val px = (pt.x * 0.9f).coerceIn(0f, 599f)
                            val py = (pt.y * 0.9f).coerceIn(0f, 219f)
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        canvas.drawPath(path, p)
                    }
                }
                onSaveDrawn(bmp)
            }, enabled = strokes.isNotEmpty() || typedSig.isNotBlank()) {
                Text("Use Signature")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
