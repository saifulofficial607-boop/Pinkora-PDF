package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PdfDocumentEntity
import com.example.engine.OcrAndBarcodeEngine
import com.example.engine.PdfAdvancedEngine
import com.example.model.OcrLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    document: PdfDocumentEntity?,
    ocrLanguage: OcrLanguage,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onAnnotate: () -> Unit,
    onToggleBookmark: (Int) -> Unit,
    onOpenExternal: () -> Unit,
    onSaveCopy: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentPage by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var renderedPageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(true) }
    var nightMode by remember { mutableStateOf(false) }

    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMatches by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isSpeaking by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
            }
        }
        instance
    }

    val file = remember(document?.filePath) { document?.filePath?.let { File(it) } }
    var rendererHolder by remember { mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { tts.stop(); tts.shutdown() }
        }
    }

    DisposableEffect(file?.absolutePath) {
        renderedPageBitmap = null
        errorMessage = null
        isRendering = true

        if (document == null || file == null || !file.exists() || file.length() <= 0L) {
            errorMessage = "PDF file could not be opened because it is missing or empty."
            isRendering = false
            onDispose {}
        } else {
            val opened = runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) {
                    renderer.close(); pfd.close(); throw IllegalStateException("PDF contains 0 pages.")
                }
                pfd to renderer
            }
            opened.onSuccess { pair ->
                rendererHolder = pair
                totalPages = pair.second.pageCount
                currentPage = currentPage.coerceIn(0, pair.second.pageCount - 1)
            }.onFailure { err ->
                errorMessage = if (document.isLocked) {
                    "This PDF is password protected. Use Tools -> Unlock PDF to open it."
                } else {
                    err.message ?: "Unable to render this PDF file."
                }
                isRendering = false
            }

            onDispose {
                renderedPageBitmap?.recycle()
                renderedPageBitmap = null
                rendererHolder?.let { (pfd, ren) -> runCatching { ren.close() }; runCatching { pfd.close() } }
                rendererHolder = null
            }
        }
    }

    LaunchedEffect(rendererHolder, currentPage) {
        val (_, renderer) = rendererHolder ?: return@LaunchedEffect
        isRendering = true
        scale = 1f
        offset = Offset.Zero
        val result = withContext(Dispatchers.IO) {
            runCatching {
                renderer.openPage(currentPage).use { page ->
                    val targetW = 1440
                    val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    val targetH = (targetW * aspect).roundToInt().coerceIn(300, 2800)
                    Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(AndroidColor.WHITE)
                        page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
        result.onSuccess { bmp ->
            renderedPageBitmap?.recycle()
            renderedPageBitmap = bmp
            isRendering = false
        }.onFailure { err ->
            errorMessage = err.message ?: "Failed to render page ${currentPage + 1}."
            isRendering = false
        }
    }

    val isBookmarked = document?.bookmarkPages()?.contains(currentPage + 1) == true
    val nightFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = document?.displayName ?: "PDF Viewer",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (totalPages > 0) {
                                Text(
                                    text = "Page ${currentPage + 1} of $totalPages (tap to jump)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("viewer_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (errorMessage == null && document != null) {
                            IconButton(onClick = { showSearchBar = !showSearchBar }) {
                                Icon(Icons.Default.Search, contentDescription = "Search text")
                            }
                            IconButton(onClick = { nightMode = !nightMode }) {
                                Icon(if (nightMode) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "Night reading mode")
                            }
                            IconButton(onClick = { onToggleBookmark(currentPage + 1) }) {
                                Icon(
                                    if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Bookmark page",
                                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(onClick = onAnnotate) {
                                Icon(Icons.Default.Draw, contentDescription = "Annotate PDF")
                            }
                            IconButton(onClick = {
                                if (isSpeaking) {
                                    tts.stop(); isSpeaking = false
                                } else {
                                    val bmp = renderedPageBitmap ?: return@IconButton
                                    isSpeaking = true
                                    scope.launch {
                                        val txt = OcrAndBarcodeEngine.extractTextFromBitmap(bmp, ocrLanguage).getOrDefault("")
                                        if (txt.isNotBlank()) {
                                            tts.speak(txt.take(3500), TextToSpeech.QUEUE_FLUSH, null, "pdf_tts")
                                        } else {
                                            isSpeaking = false
                                        }
                                    }
                                }
                            }) {
                                Icon(if (isSpeaking) Icons.Default.Stop else Icons.Default.RecordVoiceOver, contentDescription = "Read aloud")
                            }
                        }
                    }
                )
                if (showSearchBar && file != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search text in PDF") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            scope.launch {
                                val pages = PdfAdvancedEngine.searchPdfTextPages(file, searchQuery)
                                searchMatches = pages
                                if (pages.isNotEmpty()) currentPage = (pages.first() - 1).coerceIn(0, totalPages - 1)
                            }
                        }) { Text("Find") }
                    }
                    if (searchMatches.isNotEmpty()) {
                        Text(
                            "Matches on pages: ${searchMatches.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (totalPages > 0 && errorMessage == null) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, shadowElevation = 6.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (currentPage > 0) currentPage-- }, enabled = currentPage > 0, modifier = Modifier.testTag("viewer_prev_page")) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                            }
                            TextButton(onClick = { jumpInput = "${currentPage + 1}"; showJumpDialog = true }) {
                                Text("${currentPage + 1} / $totalPages")
                            }
                            IconButton(onClick = { if (currentPage < totalPages - 1) currentPage++ }, enabled = currentPage < totalPages - 1, modifier = Modifier.testTag("viewer_next_page")) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { scale = (scale - 0.5f).coerceAtLeast(1f); if (scale == 1f) offset = Offset.Zero }) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
                            }
                            IconButton(onClick = { scale = (scale + 0.5f).coerceAtMost(4f) }) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
                            }
                            IconButton(onClick = onPrint) { Icon(Icons.Default.Print, contentDescription = "Print") }
                            IconButton(onClick = onSaveCopy) { Icon(Icons.Default.SaveAlt, contentDescription = "Save Copy") }
                            IconButton(onClick = onShare, modifier = Modifier.testTag("viewer_share_button")) { Icon(Icons.Default.Share, contentDescription = "Share") }
                            IconButton(onClick = onOpenExternal) { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "External") }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(if (nightMode) Color(0xFF121216) else MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            when {
                errorMessage != null -> {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.height(48.dp).width(48.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Cannot Open PDF", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onBack) { Text("Back to My Files") }
                    }
                }

                isRendering && renderedPageBitmap == null -> CircularProgressIndicator()

                renderedPageBitmap != null -> {
                    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + panChange else Offset.Zero
                    }
                    Surface(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (nightMode) Color.Black else Color.White,
                        shadowElevation = 3.dp
                    ) {
                        Image(
                            bitmap = renderedPageBitmap!!.asImageBitmap(),
                            contentDescription = "PDF page ${currentPage + 1}",
                            contentScale = ContentScale.Fit,
                            colorFilter = if (nightMode) nightFilter else null,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(onDoubleTap = {
                                        if (scale > 1.2f) { scale = 1f; offset = Offset.Zero } else { scale = 2.2f }
                                    })
                                }
                                .transformable(state = transformState)
                                .graphicsLayer {
                                    scaleX = scale; scaleY = scale
                                    translationX = offset.x; translationY = offset.y
                                }
                        )
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Jump to Page (1..$totalPages)") },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { jumpInput = it.filter(Char::isDigit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val p = (jumpInput.toIntOrNull() ?: 1).coerceIn(1, totalPages)
                    currentPage = p - 1
                    showJumpDialog = false
                }) { Text("Go") }
            },
            dismissButton = { TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") } }
        )
    }
}
