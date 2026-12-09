package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CropQuad
import com.example.model.EditablePage
import com.example.model.ImageFitMode
import com.example.model.NormalizedPoint
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.PdfGenerationSettings
import com.example.model.PdfQuality
import com.example.model.UserSettings
import com.example.ui.theme.PinkoraPrimary
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun InteractiveQuadCropView(
    bitmap: Bitmap,
    quad: CropQuad,
    onQuadChanged: (CropQuad) -> Unit,
    modifier: Modifier = Modifier
) {
    var localQuad by remember(quad) { mutableStateOf(quad) }
    var activeHandle by remember { mutableIntStateOf(-1) }
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 40.dp.toPx() }
    val handleRadiusPx = with(density) { 12.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1619))
    ) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val pad = with(density) { 18.dp.toPx() }
        val availW = (boxW - pad * 2).coerceAtLeast(1f)
        val availH = (boxH - pad * 2).coerceAtLeast(1f)
        val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
        val imgW = bitmap.width * scale
        val imgH = bitmap.height * scale
        val imgLeft = (boxW - imgW) / 2f
        val imgTop = (boxH - imgH) / 2f

        fun toScreen(pt: NormalizedPoint): Offset =
            Offset(imgLeft + pt.x * imgW, imgTop + pt.y * imgH)

        fun toNorm(off: Offset): NormalizedPoint = NormalizedPoint(
            x = ((off.x - imgLeft) / imgW).coerceIn(0f, 1f),
            y = ((off.y - imgTop) / imgH).coerceIn(0f, 1f)
        )

        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Crop document",
            modifier = Modifier.fillMaxSize().padding(18.dp),
            contentScale = ContentScale.Fit
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(imgW, imgH, imgLeft, imgTop) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val pts = listOf(
                                toScreen(localQuad.topLeft),
                                toScreen(localQuad.topRight),
                                toScreen(localQuad.bottomRight),
                                toScreen(localQuad.bottomLeft)
                            )
                            var bestIdx = -1
                            var bestDist = hitRadiusPx
                            pts.forEachIndexed { i, p ->
                                val d = hypot(start.x - p.x, start.y - p.y)
                                if (d < bestDist) {
                                    bestDist = d
                                    bestIdx = i
                                }
                            }
                            activeHandle = bestIdx
                        },
                        onDragEnd = {
                            if (activeHandle != -1) {
                                onQuadChanged(localQuad)
                            }
                            activeHandle = -1
                        },
                        onDragCancel = { activeHandle = -1 },
                        onDrag = { change, dragAmount ->
                            if (activeHandle == -1) return@detectDragGestures
                            change.consume()
                            val currentNorm = when (activeHandle) {
                                0 -> localQuad.topLeft
                                1 -> localQuad.topRight
                                2 -> localQuad.bottomRight
                                else -> localQuad.bottomLeft
                            }
                            val moved = toNorm(toScreen(currentNorm) + dragAmount)
                            localQuad = when (activeHandle) {
                                0 -> localQuad.copy(
                                    topLeft = NormalizedPoint(
                                        moved.x.coerceAtMost(localQuad.topRight.x - 0.08f),
                                        moved.y.coerceAtMost(localQuad.bottomLeft.y - 0.08f)
                                    )
                                )
                                1 -> localQuad.copy(
                                    topRight = NormalizedPoint(
                                        moved.x.coerceAtLeast(localQuad.topLeft.x + 0.08f),
                                        moved.y.coerceAtMost(localQuad.bottomRight.y - 0.08f)
                                    )
                                )
                                2 -> localQuad.copy(
                                    bottomRight = NormalizedPoint(
                                        moved.x.coerceAtLeast(localQuad.bottomLeft.x + 0.08f),
                                        moved.y.coerceAtLeast(localQuad.topRight.y + 0.08f)
                                    )
                                )
                                else -> localQuad.copy(
                                    bottomLeft = NormalizedPoint(
                                        moved.x.coerceAtMost(localQuad.bottomRight.x - 0.08f),
                                        moved.y.coerceAtLeast(localQuad.topLeft.y + 0.08f)
                                    )
                                )
                            }
                        }
                    )
                }
        ) {
            val tl = toScreen(localQuad.topLeft)
            val tr = toScreen(localQuad.topRight)
            val br = toScreen(localQuad.bottomRight)
            val bl = toScreen(localQuad.bottomLeft)

            val quadPath = Path().apply {
                moveTo(tl.x, tl.y); lineTo(tr.x, tr.y); lineTo(br.x, br.y); lineTo(bl.x, bl.y); close()
            }
            drawPath(path = quadPath, color = PinkoraPrimary.copy(alpha = 0.14f))
            drawPath(path = quadPath, color = PinkoraPrimary, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))

            listOf(tl, tr, br, bl).forEachIndexed { idx, pt ->
                val radius = if (idx == activeHandle) handleRadiusPx * 1.25f else handleRadiusPx
                drawCircle(color = Color.White, radius = radius + 2.dp.toPx(), center = pt)
                drawCircle(color = PinkoraPrimary, radius = radius, center = pt)
            }
        }
    }
}

@Composable
fun EditorTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ToolActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun PageThumbnailReorderCard(
    index: Int,
    total: Int,
    page: EditablePage,
    selected: Boolean,
    loadPreview: suspend (EditablePage, Int, Boolean) -> Bitmap?,
    onSelect: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = page.id, key2 = page.previewRevision) {
        value = loadPreview(page, 240, false)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(86.dp)) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 96.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(12.dp)
                )
                .background(Color.White)
                .clickable(onClick = onSelect)
        ) {
            thumb?.let {
                Image(bitmap = it.asImageBitmap(), contentDescription = "Page ${index + 1}", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Surface(modifier = Modifier.align(Alignment.TopStart).padding(4.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                Text("${index + 1}", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
            }
            if (total > 1) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp).clip(CircleShape).clickable(onClick = onDelete),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.88f)
                ) {
                    Box(contentAlignment = Alignment.Center) { Text("×", color = Color.White, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
        if (total > 1) {
            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveLeft, enabled = index > 0, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move left", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMoveRight, enabled = index < total - 1, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move right", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PdfExportSettingsSheet(
    suggestedName: String,
    defaults: UserSettings,
    pageCount: Int,
    onDismiss: () -> Unit,
    onConfirmGenerate: (PdfGenerationSettings) -> Unit
) {
    var fileName by remember(suggestedName) { mutableStateOf(suggestedName) }
    var pageSize by remember { mutableStateOf(defaults.defaultPageSize) }
    var orientation by remember { mutableStateOf(PageOrientation.PORTRAIT) }
    var fitMode by remember { mutableStateOf(ImageFitMode.FIT_TO_PAGE) }
    var includeMargins by remember { mutableStateOf(defaults.defaultIncludeMargins) }
    var quality by remember { mutableStateOf(defaults.defaultQuality) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("PDF Settings ($pageCount ${if (pageCount == 1) "Page" else "Pages"})", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("PDF File Name") },
                suffix = { Text(".pdf") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("export_filename_input")
            )
            Text("Page Size", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageSizeOption.entries.forEach { opt ->
                    FilterChip(selected = pageSize == opt, onClick = { pageSize = opt }, label = { Text(opt.label) })
                }
            }
            Text("Orientation", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageOrientation.entries.forEach { opt ->
                    FilterChip(selected = orientation == opt, onClick = { orientation = opt }, label = { Text(opt.label) })
                }
            }
            Text("Image Fit", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImageFitMode.entries.forEach { opt ->
                    FilterChip(selected = fitMode == opt, onClick = { fitMode = opt }, label = { Text(opt.label) })
                }
            }
            Text("PDF Quality & Compression", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PdfQuality.entries.forEach { opt ->
                    FilterChip(selected = quality == opt, onClick = { quality = opt }, label = { Text(opt.label) })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("White Page Margins", style = MaterialTheme.typography.labelLarge)
                Switch(checked = includeMargins, onCheckedChange = { includeMargins = it })
            }
            Button(
                onClick = {
                    onConfirmGenerate(
                        PdfGenerationSettings(
                            fileName = fileName.trim().ifBlank { suggestedName },
                            pageSize = pageSize,
                            orientation = orientation,
                            fitMode = fitMode,
                            includeMargins = includeMargins,
                            quality = quality
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_generate_pdf_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate PDF")
            }
        }
    }
}
