package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CropQuad
import com.example.model.EditablePage
import com.example.model.PdfGenerationSettings
import com.example.model.ResizePreset
import com.example.model.ScanFilter
import com.example.model.UserSettings
import com.example.ui.EditorUiState

private enum class EditorPanelTab { EDIT, FILTERS, ADJUST, RESIZE, PAGES }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentEditorScreen(
    state: EditorUiState,
    userSettings: UserSettings,
    isPremium: Boolean,
    suggestedFileName: () -> String,
    loadPreviewBitmap: suspend (EditablePage, Int, Boolean) -> Bitmap?,
    onSelectPage: (Int) -> Unit,
    onToggleCropMode: (Boolean) -> Unit,
    onAutoDetectEdges: () -> Unit,
    onUpdateCropQuad: (CropQuad) -> Unit,
    onResetCrop: () -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onRetakePage: () -> Unit,
    onApplyFilter: (ScanFilter, Boolean) -> Unit,
    onApplyBrightnessContrast: (Float, Float) -> Unit,
    onApplyResize: (ResizePreset, Boolean) -> Unit,
    onDuplicatePage: () -> Unit,
    onDeletePage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onAddFromCamera: () -> Unit,
    onAddFromGallery: () -> Unit,
    onRequirePremium: () -> Unit,
    onGeneratePdf: (PdfGenerationSettings) -> Unit,
    onCancelGeneration: () -> Unit,
    onClearError: () -> Unit,
    onDiscardAndExit: () -> Unit
) {
    var activeTab by remember { mutableStateOf(EditorPanelTab.EDIT) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var deletePageIndex by remember { mutableStateOf<Int?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }

    BackHandler {
        when {
            state.isGenerating -> onCancelGeneration()
            state.isCropMode -> onToggleCropMode(false)
            state.pages.isNotEmpty() -> showDiscardConfirm = true
            else -> onDiscardAndExit()
        }
    }

    val currentPage = state.pages.getOrNull(state.selectedPageIndex)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (state.isCropMode) "Crop & Perspective" else "Preview & Edit",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.pages.isNotEmpty()) {
                            Text(
                                text = "Page ${state.selectedPageIndex + 1} of ${state.pages.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            when {
                                state.isCropMode -> onToggleCropMode(false)
                                state.pages.isNotEmpty() -> showDiscardConfirm = true
                                else -> onDiscardAndExit()
                            }
                        },
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.isCropMode) {
                        TextButton(onClick = onResetCrop) { Text("Reset") }
                        Button(
                            onClick = { onToggleCropMode(false) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 8.dp).testTag("crop_done_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Apply")
                        }
                    } else {
                        IconButton(onClick = onAddFromCamera) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = "Add from Camera")
                        }
                        IconButton(onClick = onAddFromGallery) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add from Gallery")
                        }
                        Button(
                            onClick = { showExportSheet = true },
                            enabled = state.pages.isNotEmpty() && !state.isGenerating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 8.dp).testTag("editor_create_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create PDF")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (state.isPreparingImages || state.isDetectingEdges) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (currentPage == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No pages selected", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onAddFromCamera) { Text("Scan Page") }
                            Button(onClick = onAddFromGallery) { Text("Pick Photos") }
                        }
                    }
                } else {
                    val previewBitmap by produceState<Bitmap?>(
                        initialValue = null,
                        key1 = currentPage.id,
                        key2 = currentPage.previewRevision,
                        key3 = state.isCropMode
                    ) {
                        value = loadPreviewBitmap(currentPage, 1280, state.isCropMode)
                    }

                    val bmp = previewBitmap
                    if (bmp == null) {
                        CircularProgressIndicator()
                    } else if (state.isCropMode) {
                        InteractiveQuadCropView(
                            bitmap = bmp,
                            quad = currentPage.cropQuad,
                            onQuadChanged = onUpdateCropQuad,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page ${state.selectedPageIndex + 1} preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                    }
                }
            }

            if (currentPage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp)) {
                        if (state.isCropMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(onClick = onAutoDetectEdges, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Auto Detect")
                                }
                                OutlinedButton(onClick = onResetCrop, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Default.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Full Image")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EditorTabChip("Tools", activeTab == EditorPanelTab.EDIT, { activeTab = EditorPanelTab.EDIT }, Modifier.weight(1f))
                                EditorTabChip("Filters", activeTab == EditorPanelTab.FILTERS, { activeTab = EditorPanelTab.FILTERS }, Modifier.weight(1f))
                                EditorTabChip("Adjust", activeTab == EditorPanelTab.ADJUST, { activeTab = EditorPanelTab.ADJUST }, Modifier.weight(1f))
                                EditorTabChip("Resize", activeTab == EditorPanelTab.RESIZE, { activeTab = EditorPanelTab.RESIZE }, Modifier.weight(1f))
                                EditorTabChip("Pages(${state.pages.size})", activeTab == EditorPanelTab.PAGES, { activeTab = EditorPanelTab.PAGES }, Modifier.weight(1.1f))
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            when (activeTab) {
                                EditorPanelTab.EDIT -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ToolActionChip(Icons.Default.AutoFixHigh, "Auto Crop", onAutoDetectEdges, "tool_auto_crop")
                                        ToolActionChip(Icons.Default.Crop, "Crop", { onToggleCropMode(true) }, "tool_manual_crop")
                                        ToolActionChip(Icons.AutoMirrored.Filled.RotateLeft, "Rotate L", onRotateLeft, "tool_rotate_left")
                                        ToolActionChip(Icons.AutoMirrored.Filled.RotateRight, "Rotate R", onRotateRight, "tool_rotate_right")
                                        ToolActionChip(Icons.Default.CameraAlt, "Retake", onRetakePage, "tool_retake_page")
                                        ToolActionChip(Icons.Default.ContentCopy, "Duplicate", onDuplicatePage, "tool_duplicate")
                                        ToolActionChip(
                                            Icons.Default.DeleteOutline, "Delete",
                                            { deletePageIndex = state.selectedPageIndex },
                                            "tool_delete_page", tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                EditorPanelTab.FILTERS -> {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ScanFilter.entries.forEach { filter ->
                                                val locked = filter.isPremiumOnly && !isPremium
                                                FilterChip(
                                                    selected = currentPage.filter == filter,
                                                    onClick = {
                                                        if (locked) onRequirePremium() else onApplyFilter(filter, false)
                                                    },
                                                    leadingIcon = if (locked) {
                                                        { Icon(Icons.Default.Lock, contentDescription = "Premium", modifier = Modifier.size(14.dp)) }
                                                    } else null,
                                                    label = { Text(filter.label) },
                                                    modifier = Modifier.testTag("filter_chip_${filter.name}")
                                                )
                                            }
                                        }
                                        if (state.pages.size > 1) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.End) {
                                                TextButton(onClick = { onApplyFilter(currentPage.filter, true) }) {
                                                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Apply \"${currentPage.filter.label}\" to all")
                                                }
                                            }
                                        }
                                    }
                                }

                                EditorPanelTab.ADJUST -> {
                                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Brightness (${(currentPage.brightness * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                                            TextButton(onClick = { onApplyBrightnessContrast(0f, 1f) }) { Text("Reset") }
                                        }
                                        Slider(
                                            value = currentPage.brightness,
                                            onValueChange = { onApplyBrightnessContrast(it, currentPage.contrast) },
                                            valueRange = -0.35f..0.35f
                                        )
                                        Text("Contrast (${String.format("%.1fx", currentPage.contrast)})", style = MaterialTheme.typography.labelMedium)
                                        Slider(
                                            value = currentPage.contrast,
                                            onValueChange = { onApplyBrightnessContrast(currentPage.brightness, it) },
                                            valueRange = 0.6f..1.8f
                                        )
                                    }
                                }

                                EditorPanelTab.RESIZE -> {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ResizePreset.entries.forEach { preset ->
                                                FilterChip(
                                                    selected = currentPage.resizePreset == preset,
                                                    onClick = { onApplyResize(preset, false) },
                                                    leadingIcon = { Icon(Icons.Default.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                                    label = { Text(preset.label) }
                                                )
                                            }
                                        }
                                        if (state.pages.size > 1) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.End) {
                                                TextButton(onClick = { onApplyResize(currentPage.resizePreset, true) }) {
                                                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Apply resize to all")
                                                }
                                            }
                                        }
                                    }
                                }

                                EditorPanelTab.PAGES -> {
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        itemsIndexed(state.pages, key = { _, p -> p.id }) { idx, page ->
                                            PageThumbnailReorderCard(
                                                index = idx,
                                                total = state.pages.size,
                                                page = page,
                                                selected = idx == state.selectedPageIndex,
                                                loadPreview = loadPreviewBitmap,
                                                onSelect = { onSelectPage(idx) },
                                                onMoveLeft = { onMovePage(idx, idx - 1) },
                                                onMoveRight = { onMovePage(idx, idx + 1) },
                                                onDelete = { deletePageIndex = idx }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportSheet) {
        PdfExportSettingsSheet(
            suggestedName = suggestedFileName(),
            defaults = userSettings,
            pageCount = state.pages.size,
            onDismiss = { showExportSheet = false },
            onConfirmGenerate = { settings ->
                showExportSheet = false
                onGeneratePdf(settings)
            }
        )
    }

    if (state.isGenerating) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Creating PDF…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Processing page ${state.generationCurrent} of ${state.generationTotal}…", style = MaterialTheme.typography.bodyMedium)
                    val progress = if (state.generationTotal > 0) state.generationCurrent.toFloat() / state.generationTotal else 0f
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onCancelGeneration) { Text("Cancel") } }
        )
    }

    deletePageIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { deletePageIndex = null },
            title = { Text("Remove Page ${idx + 1}?") },
            text = { Text("This page will be removed from the current draft.") },
            confirmButton = {
                Button(
                    onClick = { deletePageIndex = null; onDeletePage(idx) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { deletePageIndex = null }) { Text("Cancel") } }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard Unsaved Pages?") },
            text = { Text("Leaving now will discard your current page edits.") },
            confirmButton = {
                Button(
                    onClick = { showDiscardConfirm = false; onDiscardAndExit() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep Editing") } }
        )
    }

    state.errorMessage?.let { err ->
        AlertDialog(
            onDismissRequest = onClearError,
            title = { Text("Notice") },
            text = { Text(err) },
            confirmButton = { Button(onClick = onClearError) { Text("OK") } }
        )
    }
}
