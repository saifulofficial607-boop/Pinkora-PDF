package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.PdfDocumentEntity
import com.example.model.PdfQuality
import com.example.ui.ToolExecutionState
import com.example.ui.components.ResponsiveContentBox
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PdfToolWorkspaceScreen(
    toolId: String,
    documents: List<PdfDocumentEntity>,
    toolState: ToolExecutionState,
    isPremium: Boolean,
    freeMaxMergeFiles: Int,
    onImportPdf: () -> Unit,
    onMerge: (List<PdfDocumentEntity>, String) -> Unit,
    onSplitOrExtract: (PdfDocumentEntity, List<Int>, String) -> Unit,
    onRotate: (PdfDocumentEntity, Int, String) -> Unit,
    onCompress: (PdfDocumentEntity, PdfQuality, String) -> Unit,
    onCompressTargetKb: (PdfDocumentEntity, Int, String) -> Unit,
    onLockPdf: (PdfDocumentEntity, String, String) -> Unit,
    onUnlockPdf: (PdfDocumentEntity, String, String) -> Unit,
    onTextToPdf: (String, String, String) -> Unit,
    onOfficeUriToPdf: (Uri, String) -> Unit,
    onWebBitmapsToPdf: (List<Bitmap>, String) -> Unit,
    onPdfToImages: (PdfDocumentEntity, Boolean) -> Unit,
    onOcrExtract: (PdfDocumentEntity) -> Unit,
    onMakeSearchablePdf: (PdfDocumentEntity, String) -> Unit,
    onOrganizePages: (PdfDocumentEntity, List<Int>, String) -> Unit,
    onCropPages: (PdfDocumentEntity, Float, Float, Float, Float, String) -> Unit,
    onWatermarkHfNumbers: (PdfDocumentEntity, String, String, String, Boolean, String) -> Unit,
    onInspect: (PdfDocumentEntity) -> Unit,
    onRequirePremium: () -> Unit,
    onOpenResultViewer: (Long) -> Unit,
    onResetToolState: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(toolId) { onResetToolState() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val title = when (toolId) {
        "merge" -> "Merge PDFs"
        "split" -> "Split PDF by Range"
        "extract" -> "Extract PDF Pages"
        "rotate" -> "Rotate PDF Pages"
        "compress" -> "Compress PDF"
        "resize_kb" -> "Resize to Target KB"
        "lock" -> "Lock PDF with Password"
        "unlock" -> "Unlock PDF"
        "text_to_pdf" -> "Text to PDF"
        "office_to_pdf" -> "Word / Docs to PDF"
        "web_to_pdf" -> "Web URL to PDF"
        "pdf_to_images" -> "PDF to Images"
        "ocr_extract" -> "OCR Text Extractor"
        "searchable_pdf" -> "Make Searchable PDF"
        "organize_pages" -> "Reorder & Blank Pages"
        "crop_pages" -> "Crop PDF Margins"
        "watermark_hf_numbers" -> "Watermark, Header & Nos."
        else -> "PDF Information"
    }

    val needsDocumentList = toolId !in setOf("text_to_pdf", "office_to_pdf", "web_to_pdf")

    val selectedIds = remember { mutableStateListOf<Long>() }
    var singleSelectedId by remember { mutableStateOf<Long?>(null) }
    var outputName by remember(toolId) { mutableStateOf("Pinkora_${toolId}_${System.currentTimeMillis() / 1000}") }
    var startPageText by remember { mutableStateOf("1") }
    var endPageText by remember { mutableStateOf("1") }
    val extractedPages = remember { mutableStateListOf<Int>() }
    var rotateDegrees by remember { mutableIntStateOf(90) }
    var compressQuality by remember { mutableStateOf(PdfQuality.BALANCED) }
    var targetKbText by remember { mutableStateOf("350") }
    var passwordText by remember { mutableStateOf("") }

    // Text to PDF
    var textTitle by remember { mutableStateOf("") }
    var textBody by remember { mutableStateOf("") }

    // Office file
    var pickedOfficeUri by remember { mutableStateOf<Uri?>(null) }
    val officePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedOfficeUri = uri
    }

    // Web to PDF
    var webUrl by remember { mutableStateOf("https://example.com") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webLoadedUrl by remember { mutableStateOf<String?>(null) }
    var webPageReady by remember { mutableStateOf(false) }

    // PDF to Images
    var exportAsPng by remember { mutableStateOf(false) }

    // Organize pages tokens (>=0 page index, -1 blank)
    val pageTokens = remember { mutableStateListOf<Int>() }

    // Crop PDF margins
    var cropMarginNorm by remember { mutableFloatStateOf(0.06f) }

    // Watermark + Header/Footer + Page Numbers
    var wmText by remember { mutableStateOf("CONFIDENTIAL") }
    var headerText by remember { mutableStateOf("") }
    var footerText by remember { mutableStateOf("") }
    var includePageNos by remember { mutableStateOf(true) }

    // Export TXT launcher for extracted OCR/PDF text
    var pendingSaveText by remember { mutableStateOf<String?>(null) }
    val saveTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { dest ->
        val content = pendingSaveText
        pendingSaveText = null
        if (dest != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(dest)?.use { it.write(content.toByteArray()) }
            }
        }
    }

    val selectedDoc = documents.firstOrNull { it.id == singleSelectedId }

    LaunchedEffect(selectedDoc?.id) {
        selectedDoc?.let { doc ->
            startPageText = "1"
            endPageText = doc.pageCount.toString()
            extractedPages.clear()
            pageTokens.clear()
            for (i in 0 until doc.pageCount) pageTokens.add(i)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (needsDocumentList) {
                        IconButton(onClick = onImportPdf) {
                            Icon(Icons.Default.FileOpen, contentDescription = "Import PDF")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        ResponsiveContentBox(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (toolState) {
                    is ToolExecutionState.Running -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(toolState.label, style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(8.dp))
                                if (toolState.total > 0) {
                                    LinearProgressIndicator(progress = { toolState.current.toFloat() / toolState.total }, modifier = Modifier.fillMaxWidth())
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

                    is ToolExecutionState.Success -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(toolState.message, style = MaterialTheme.typography.titleSmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onOpenResultViewer(toolState.docId) }) { Text("Open Result PDF") }
                                    OutlinedButton(onClick = onResetToolState) { Text("Done") }
                                }
                            }
                        }
                    }

                    is ToolExecutionState.TextExtracted -> {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(toolState.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(toolState.text, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { clipboard.setText(AnnotatedString(toolState.text)) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy Text")
                                    }
                                    OutlinedButton(onClick = {
                                        pendingSaveText = toolState.text
                                        saveTxtLauncher.launch("Pinkora_Extracted.txt")
                                    }) {
                                        Icon(Icons.Default.SaveAlt, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export .TXT")
                                    }
                                }
                            }
                        }
                    }

                    is ToolExecutionState.Inspected -> {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(toolState.doc.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Page Count: ${toolState.info.pageCount}")
                                Text("File Size: ${FormatUtils.formatFileSize(toolState.info.fileSizeBytes)}")
                                Text("Dimensions: ${toolState.info.firstPageWidthPt} × ${toolState.info.firstPageHeightPt} pt")
                                Text("Folder: ${toolState.doc.folderName}")
                                Text("Created: ${FormatUtils.formatDateTime(toolState.doc.createdAt)}")
                            }
                        }
                    }

                    is ToolExecutionState.Error -> {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(toolState.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
                        }
                    }

                    ToolExecutionState.Idle -> Unit
                }

                // Standalone converters
                if (toolId == "text_to_pdf") {
                    OutlinedTextField(value = textTitle, onValueChange = { textTitle = it }, label = { Text("Document Title (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = textBody,
                        onValueChange = { textBody = it },
                        label = { Text("Paste or write text…") },
                        minLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = outputName, onValueChange = { outputName = it }, label = { Text("Output PDF Name") }, suffix = { Text(".pdf") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onTextToPdf(textTitle, textBody, outputName) },
                        enabled = textBody.isNotBlank() && toolState !is ToolExecutionState.Running,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text("Generate PDF from Text") }
                } else if (toolId == "office_to_pdf") {
                    Text("Supports DOCX, XLSX, PPTX, TXT, CSV, HTML, and Markdown files cleanly on-device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = {
                            officePicker.launch(arrayOf("text/*", "application/vnd.openxmlformats-officedocument.*"))
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (pickedOfficeUri != null) "Document Selected ✓ (Change)" else "Pick Word / Excel / Text File")
                    }
                    OutlinedTextField(value = outputName, onValueChange = { outputName = it }, label = { Text("Output PDF Name") }, suffix = { Text(".pdf") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { pickedOfficeUri?.let { onOfficeUriToPdf(it, outputName) } },
                        enabled = pickedOfficeUri != null && toolState !is ToolExecutionState.Running,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text("Convert to PDF") }
                } else if (toolId == "web_to_pdf") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = webUrl,
                            onValueChange = { webUrl = it },
                            label = { Text("Web URL") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val clean = if (webUrl.startsWith("http")) webUrl else "https://$webUrl"
                            webPageReady = false
                            webLoadedUrl = clean
                        }) { Text("Load") }
                    }
                    if (webLoadedUrl != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().height(300.dp)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                webPageReady = true
                                            }
                                        }
                                        loadUrl(webLoadedUrl!!)
                                        webViewRef = this
                                    }
                                },
                                update = { view ->
                                    if (view.url != webLoadedUrl) view.loadUrl(webLoadedUrl!!)
                                }
                            )
                        }
                        OutlinedTextField(value = outputName, onValueChange = { outputName = it }, label = { Text("Output PDF Name") }, suffix = { Text(".pdf") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val wv = webViewRef ?: return@Button
                                val w = wv.width.coerceAtLeast(800)
                                val h = wv.height.coerceAtLeast(1100)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                val c = Canvas(bmp)
                                wv.draw(c)
                                onWebBitmapsToPdf(listOf(bmp), outputName)
                            },
                            enabled = webPageReady && toolState !is ToolExecutionState.Running,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) { Text(if (webPageReady) "Capture & Save Webpage PDF" else "Loading Webpage…") }
                    }
                } else if (documents.isEmpty()) {
                    Surface(shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No PDFs in Library", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(onClick = onImportPdf) { Text("Import PDF") }
                        }
                    }
                } else {
                    Text(
                        text = if (toolId == "merge") "Select 2+ PDFs (${if (!isPremium) "Free limit: max $freeMaxMergeFiles" else "Unlimited"}):" else "Select a PDF:",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        documents.forEach { doc ->
                            val isSelected = if (toolId == "merge") doc.id in selectedIds else singleSelectedId == doc.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (toolId == "merge") {
                                            if (doc.id in selectedIds) {
                                                selectedIds.remove(doc.id)
                                            } else if (!isPremium && selectedIds.size >= freeMaxMergeFiles) {
                                                onRequirePremium()
                                            } else {
                                                selectedIds.add(doc.id)
                                            }
                                        } else {
                                            singleSelectedId = doc.id
                                            if (toolId == "info") onInspect(doc)
                                        }
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (toolId == "merge") {
                                        Checkbox(checked = isSelected, onCheckedChange = { checked ->
                                            if (checked) {
                                                if (!isPremium && selectedIds.size >= freeMaxMergeFiles) onRequirePremium() else selectedIds.add(doc.id)
                                            } else selectedIds.remove(doc.id)
                                        })
                                    } else {
                                        RadioButton(selected = isSelected, onClick = {
                                            singleSelectedId = doc.id
                                            if (toolId == "info") onInspect(doc)
                                        })
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${doc.pageCount} pages • ${FormatUtils.formatFileSize(doc.fileSizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (toolId != "info" && selectedDoc != null || (toolId == "merge" && selectedIds.size >= 2)) {
                        when (toolId) {
                            "split" -> selectedDoc?.let { doc ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(value = startPageText, onValueChange = { startPageText = it.filter(Char::isDigit) }, label = { Text("From") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = endPageText, onValueChange = { endPageText = it.filter(Char::isDigit) }, label = { Text("To (max ${doc.pageCount})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                }
                            }
                            "extract" -> selectedDoc?.let { doc ->
                                Text("Tap pages to extract:", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (p in 0 until doc.pageCount) {
                                        FilterChip(selected = p in extractedPages, onClick = { if (p in extractedPages) extractedPages.remove(p) else extractedPages.add(p) }, label = { Text("Page ${p + 1}") })
                                    }
                                }
                            }
                            "organize_pages" -> {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Pages Order (${pageTokens.size})", style = MaterialTheme.typography.labelLarge)
                                    OutlinedButton(onClick = { pageTokens.add(-1) }) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Blank Page")
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pageTokens.forEachIndexed { idx, tok ->
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                if (idx < pageTokens.lastIndex) {
                                                    val tmp = pageTokens[idx]; pageTokens[idx] = pageTokens[idx + 1]; pageTokens[idx + 1] = tmp
                                                }
                                            },
                                            label = { Text(if (tok == -1) "Blank" else "P${tok + 1}") },
                                            trailingIcon = {
                                                if (pageTokens.size > 1) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.clickable { pageTokens.removeAt(idx) })
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            "rotate" -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(90 to "90° Right", 180 to "180°", 270 to "90° Left").forEach { (deg, lbl) ->
                                    FilterChip(selected = rotateDegrees == deg, onClick = { rotateDegrees = deg }, label = { Text(lbl) })
                                }
                            }
                            "compress" -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PdfQuality.entries.forEach { q ->
                                    FilterChip(selected = compressQuality == q, onClick = { compressQuality = q }, label = { Text(q.label) })
                                }
                            }
                            "resize_kb" -> OutlinedTextField(
                                value = targetKbText,
                                onValueChange = { targetKbText = it.filter(Char::isDigit) },
                                label = { Text("Target Maximum Size (KB)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            "crop_pages" -> Column {
                                Text("Trim Margins: ${(cropMarginNorm * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                                Slider(value = cropMarginNorm, onValueChange = { cropMarginNorm = it }, valueRange = 0.02f..0.25f)
                            }
                            "lock", "unlock" -> OutlinedTextField(
                                value = passwordText,
                                onValueChange = { passwordText = it },
                                label = { Text(if (toolId == "lock") "Set PDF Password (4+ chars)" else "Enter Current PDF Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            "pdf_to_images" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Export Format: ${if (exportAsPng) "PNG (Lossless)" else "JPG"}", style = MaterialTheme.typography.labelLarge)
                                Switch(checked = exportAsPng, onCheckedChange = { exportAsPng = it })
                            }
                            "watermark_hf_numbers" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = wmText, onValueChange = { wmText = it }, label = { Text("Diagonal Watermark Text") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = headerText, onValueChange = { headerText = it }, label = { Text("Header Text (optional)") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = footerText, onValueChange = { footerText = it }, label = { Text("Footer Text (optional)") }, modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Add Page Numbers (Page 1 of N)")
                                    Switch(checked = includePageNos, onCheckedChange = { includePageNos = it })
                                }
                            }
                        }

                        if (toolId !in setOf("pdf_to_images", "ocr_extract")) {
                            OutlinedTextField(
                                value = outputName,
                                onValueChange = { outputName = it },
                                label = { Text("Output File Name") },
                                suffix = { Text(".pdf") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                when (toolId) {
                                    "merge" -> onMerge(selectedIds.mapNotNull { id -> documents.firstOrNull { it.id == id } }, outputName)
                                    "split" -> selectedDoc?.let { doc ->
                                        val s = (startPageText.toIntOrNull() ?: 1).coerceIn(1, doc.pageCount)
                                        val e = (endPageText.toIntOrNull() ?: doc.pageCount).coerceIn(s, doc.pageCount)
                                        onSplitOrExtract(doc, (s - 1 until e).toList(), outputName)
                                    }
                                    "extract" -> selectedDoc?.let { doc -> onSplitOrExtract(doc, extractedPages.sorted(), outputName) }
                                    "organize_pages" -> selectedDoc?.let { doc -> onOrganizePages(doc, pageTokens.toList(), outputName) }
                                    "rotate" -> selectedDoc?.let { doc -> onRotate(doc, rotateDegrees, outputName) }
                                    "compress" -> selectedDoc?.let { doc -> onCompress(doc, compressQuality, outputName) }
                                    "resize_kb" -> selectedDoc?.let { doc -> onCompressTargetKb(doc, targetKbText.toIntOrNull() ?: 350, outputName) }
                                    "crop_pages" -> selectedDoc?.let { doc -> onCropPages(doc, cropMarginNorm, cropMarginNorm, cropMarginNorm, cropMarginNorm, outputName) }
                                    "lock" -> selectedDoc?.let { doc -> onLockPdf(doc, passwordText, outputName) }
                                    "unlock" -> selectedDoc?.let { doc -> onUnlockPdf(doc, passwordText, outputName) }
                                    "pdf_to_images" -> selectedDoc?.let { doc -> onPdfToImages(doc, exportAsPng) }
                                    "ocr_extract" -> selectedDoc?.let { doc -> onOcrExtract(doc) }
                                    "searchable_pdf" -> selectedDoc?.let { doc -> onMakeSearchablePdf(doc, outputName) }
                                    "watermark_hf_numbers" -> selectedDoc?.let { doc -> onWatermarkHfNumbers(doc, wmText, headerText, footerText, includePageNos, outputName) }
                                }
                            },
                            enabled = toolState !is ToolExecutionState.Running && when (toolId) {
                                "merge" -> selectedIds.size >= 2
                                "extract" -> selectedDoc != null && extractedPages.isNotEmpty()
                                "lock" -> selectedDoc != null && passwordText.length >= 4
                                "unlock" -> selectedDoc != null && passwordText.isNotEmpty()
                                else -> selectedDoc != null
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Run $title") }
                    }
                }
            }
        }
    }
}
