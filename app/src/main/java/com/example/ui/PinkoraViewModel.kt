package com.example.ui

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.ads.AdManager
import com.example.data.DocumentRepository
import com.example.data.PdfDocumentEntity
import com.example.data.SettingsRepository
import com.example.data.StorageStats
import com.example.engine.ImageProcessor
import com.example.engine.OcrAndBarcodeEngine
import com.example.engine.PageAnnotationOverlay
import com.example.engine.PdfAdvancedEngine
import com.example.engine.PdfCreationEngine
import com.example.engine.PdfMetadataInfo
import com.example.engine.PdfToolsEngine
import com.example.model.AppLanguage
import com.example.model.CropQuad
import com.example.model.EditablePage
import com.example.model.OcrLanguage
import com.example.model.PageSizeOption
import com.example.model.PdfGenerationSettings
import com.example.model.PdfQuality
import com.example.model.ResizePreset
import com.example.model.ScanFilter
import com.example.model.SortOrder
import com.example.model.ThemePreference
import com.example.model.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class EditorUiState(
    val pages: List<EditablePage> = emptyList(),
    val selectedPageIndex: Int = 0,
    val isCropMode: Boolean = false,
    val isGenerating: Boolean = false,
    val generationCurrent: Int = 0,
    val generationTotal: Int = 0,
    val isPreparingImages: Boolean = false,
    val isDetectingEdges: Boolean = false,
    val errorMessage: String? = null
)

data class MyFilesUiState(
    val documents: List<PdfDocumentEntity> = emptyList(),
    val folders: List<String> = listOf("All Documents"),
    val selectedFolder: String = "All Documents",
    val onlyFavorites: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val isGridView: Boolean = false,
    val staleDocPrompt: PdfDocumentEntity? = null
)

sealed interface ToolExecutionState {
    data object Idle : ToolExecutionState
    data class Running(val label: String, val current: Int = 0, val total: Int = 0) : ToolExecutionState
    data class Success(val docId: Long, val message: String, val extraText: String? = null) : ToolExecutionState
    data class TextExtracted(val text: String, val title: String) : ToolExecutionState
    data class Inspected(val doc: PdfDocumentEntity, val info: PdfMetadataInfo) : ToolExecutionState
    data class Error(val message: String) : ToolExecutionState
}

class PinkoraViewModel(
    private val appContext: Context,
    private val docRepo: DocumentRepository,
    private val settingsRepo: SettingsRepository,
    val adManager: AdManager
) : ViewModel() {

    val userSettings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val allDocuments: StateFlow<List<PdfDocumentEntity>> = docRepo.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedDocuments: StateFlow<List<PdfDocumentEntity>> = docRepo.trashedDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    private val _isGridView = MutableStateFlow(false)
    private val _selectedFolder = MutableStateFlow("All Documents")
    private val _onlyFavorites = MutableStateFlow(false)
    private val _staleDocPrompt = MutableStateFlow<PdfDocumentEntity?>(null)

    private val filterBundle = combine(
        _searchQuery,
        _sortOrder,
        _isGridView,
        _selectedFolder,
        _onlyFavorites
    ) { q, s, g, folder, fav -> FilterParams(q, s, g, folder, fav) }

    private data class FilterParams(
        val query: String,
        val sort: SortOrder,
        val grid: Boolean,
        val folder: String,
        val onlyFav: Boolean
    )

    val myFilesUiState: StateFlow<MyFilesUiState> = combine(
        allDocuments,
        filterBundle,
        _staleDocPrompt
    ) { docs, f, stale ->
        val folderList = (listOf("All Documents") + docs.map { it.folderName }.filter { it.isNotBlank() }).distinct()
        val filtered = docs.filter { doc ->
            val matchesQuery = f.query.isBlank() || doc.displayName.contains(f.query.trim(), ignoreCase = true)
            val matchesFolder = f.folder == "All Documents" || doc.folderName == f.folder
            val matchesFav = !f.onlyFav || doc.isFavorite
            matchesQuery && matchesFolder && matchesFav
        }
        val sorted = when (f.sort) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt }
            SortOrder.OLDEST -> filtered.sortedBy { it.createdAt }
            SortOrder.NAME -> filtered.sortedBy { it.displayName.lowercase() }
            SortOrder.SIZE -> filtered.sortedByDescending { it.fileSizeBytes }
        }
        MyFilesUiState(
            documents = sorted,
            folders = folderList,
            selectedFolder = f.folder,
            onlyFavorites = f.onlyFav,
            searchQuery = f.query,
            sortOrder = f.sort,
            isGridView = f.grid,
            staleDocPrompt = stale
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MyFilesUiState())

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _toolState = MutableStateFlow<ToolExecutionState>(ToolExecutionState.Idle)
    val toolState: StateFlow<ToolExecutionState> = _toolState.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0L, 0L, 0L, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var pdfGenerationJob: Job? = null

    fun clearToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    // --- Library & Recycle Bin Actions ---

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSortOrder(order: SortOrder) { _sortOrder.value = order }
    fun toggleGridView() { _isGridView.value = !_isGridView.value }
    fun setSelectedFolder(folder: String) { _selectedFolder.value = folder }
    fun toggleOnlyFavorites() { _onlyFavorites.value = !_onlyFavorites.value }

    fun checkDocumentAvailableOrPrompt(doc: PdfDocumentEntity): Boolean {
        return if (docRepo.isDocumentAvailable(doc)) true else {
            _staleDocPrompt.value = doc
            false
        }
    }

    fun dismissStalePrompt() { _staleDocPrompt.value = null }

    fun removeStaleRecord(doc: PdfDocumentEntity) {
        viewModelScope.launch {
            docRepo.removeStaleRecord(doc)
            _staleDocPrompt.value = null
            showToast("Removed unavailable file record.")
        }
    }

    fun renameDocument(doc: PdfDocumentEntity, newName: String) {
        viewModelScope.launch {
            docRepo.renameDocument(doc, newName)
                .onSuccess { showToast("Renamed to ${it.displayName}") }
                .onFailure { showToast(it.message ?: "Could not rename PDF.") }
        }
    }

    fun moveToTrash(doc: PdfDocumentEntity) {
        viewModelScope.launch {
            docRepo.moveToTrash(doc)
            showToast("Moved ${doc.displayName} to Recycle Bin (kept 30 days).")
        }
    }

    fun restoreFromTrash(doc: PdfDocumentEntity) {
        viewModelScope.launch {
            docRepo.restoreFromTrash(doc)
            showToast("Restored ${doc.displayName}.")
        }
    }

    fun deletePermanently(doc: PdfDocumentEntity) {
        viewModelScope.launch {
            docRepo.deletePermanently(doc)
                .onSuccess { showToast("Permanently deleted ${doc.displayName}.") }
                .onFailure { showToast(it.message ?: "Could not delete file.") }
        }
    }

    fun toggleFavorite(doc: PdfDocumentEntity) {
        viewModelScope.launch { docRepo.toggleFavorite(doc) }
    }

    fun moveToFolder(doc: PdfDocumentEntity, folder: String) {
        viewModelScope.launch {
            docRepo.moveToFolder(doc, folder)
            showToast("Moved to folder: $folder")
        }
    }

    fun duplicateDocument(doc: PdfDocumentEntity) {
        viewModelScope.launch {
            docRepo.duplicateDocument(doc)
                .onSuccess { showToast("Duplicated ${doc.displayName}.") }
                .onFailure { showToast(it.message ?: "Could not duplicate PDF.") }
        }
    }

    fun toggleBookmark(doc: PdfDocumentEntity, pageOneBased: Int) {
        viewModelScope.launch {
            val updated = docRepo.toggleBookmark(doc, pageOneBased)
            val added = pageOneBased in updated.bookmarkPages()
            showToast(if (added) "Bookmarked page $pageOneBased" else "Removed bookmark on page $pageOneBased")
        }
    }

    fun importExternalPdf(uri: Uri, onImportedId: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            docRepo.importPdfFromUri(uri, userSettings.value.defaultFolderName)
                .onSuccess { id ->
                    showToast("PDF imported to My Files.")
                    onImportedId?.invoke(id)
                }
                .onFailure { showToast(it.message ?: "Failed to import PDF.") }
        }
    }

    fun exportDocumentToUri(doc: PdfDocumentEntity, destUri: Uri) {
        viewModelScope.launch {
            docRepo.exportPdfToSafUri(doc, destUri)
                .onSuccess { showToast("PDF saved to chosen location.") }
                .onFailure { showToast(it.message ?: "Could not export PDF.") }
        }
    }

    fun printDocument(doc: PdfDocumentEntity) {
        val file = docRepo.getFileForDocument(doc)
        if (file == null) {
            showToast("PDF file unavailable.")
            return
        }
        PdfAdvancedEngine.printPdfDocument(appContext, file, doc.displayName)
    }

    // --- Scanner & Editor Session ---

    fun startNewSessionWithImages(uris: List<Uri>, fromCamera: Boolean = false) {
        if (uris.isEmpty()) return
        val defaultFilter = userSettings.value.scanDefaultFilter
        val autoCrop = userSettings.value.scanAutoCrop
        viewModelScope.launch {
            _editorState.update { it.copy(isPreparingImages = true, errorMessage = null) }
            val added = uris.mapNotNull { uri ->
                val cached = ImageProcessor.cacheOriginalImage(appContext, uri)
                if (cached != null || uri.toString().isNotBlank()) {
                    val base = EditablePage(
                        sourceUri = uri,
                        localOriginalPath = cached,
                        filter = defaultFilter,
                        fromCamera = fromCamera
                    )
                    if (fromCamera && autoCrop) {
                        base.copy(cropQuad = ImageProcessor.detectDocumentQuad(appContext, base), previewRevision = 1)
                    } else base
                } else null
            }
            _editorState.update {
                it.copy(
                    pages = added,
                    selectedPageIndex = 0,
                    isCropMode = false,
                    isPreparingImages = false,
                    errorMessage = if (added.isEmpty()) "Could not read selected images." else null
                )
            }
        }
    }

    fun appendImagesToSession(uris: List<Uri>, fromCamera: Boolean = false, autoDetectEdge: Boolean = false) {
        if (uris.isEmpty()) return
        val defaultFilter = userSettings.value.scanDefaultFilter
        viewModelScope.launch {
            _editorState.update { it.copy(isPreparingImages = true, errorMessage = null) }
            val added = uris.map { uri ->
                val cached = ImageProcessor.cacheOriginalImage(appContext, uri)
                val basePage = EditablePage(
                    sourceUri = uri,
                    localOriginalPath = cached,
                    filter = defaultFilter,
                    fromCamera = fromCamera
                )
                if (autoDetectEdge) {
                    val detected = ImageProcessor.detectDocumentQuad(appContext, basePage)
                    basePage.copy(cropQuad = detected, previewRevision = 1)
                } else basePage
            }
            _editorState.update { state ->
                val combined = state.pages + added
                state.copy(
                    pages = combined,
                    selectedPageIndex = if (state.pages.isEmpty()) 0 else combined.lastIndex,
                    isPreparingImages = false
                )
            }
        }
    }

    fun appendCapturedFileToSession(file: File, autoDetectEdge: Boolean = true) {
        appendImagesToSession(listOf(Uri.fromFile(file)), fromCamera = true, autoDetectEdge = autoDetectEdge)
    }

    fun appendIdCardSheet(frontFile: File, backFile: File) {
        viewModelScope.launch {
            _editorState.update { it.copy(isPreparingImages = true) }
            runCatching {
                ImageProcessor.composeIdCardSheet(appContext, frontFile.absolutePath, backFile.absolutePath)
            }.onSuccess { combinedFile ->
                val uri = Uri.fromFile(combinedFile)
                val page = EditablePage(
                    sourceUri = uri,
                    localOriginalPath = combinedFile.absolutePath,
                    filter = userSettings.value.scanDefaultFilter,
                    fromCamera = true
                )
                _editorState.update { s ->
                    val next = s.pages + page
                    s.copy(pages = next, selectedPageIndex = next.lastIndex, isPreparingImages = false)
                }
            }.onFailure { err ->
                _editorState.update { it.copy(isPreparingImages = false, errorMessage = err.message) }
            }
        }
    }

    fun appendBookSpreadFile(file: File) {
        viewModelScope.launch {
            _editorState.update { it.copy(isPreparingImages = true) }
            runCatching {
                ImageProcessor.splitBookSpreadFile(appContext, file.absolutePath)
            }.onSuccess { (leftFile, rightFile) ->
                val filter = userSettings.value.scanDefaultFilter
                val p1 = EditablePage(
                    sourceUri = Uri.fromFile(leftFile),
                    localOriginalPath = leftFile.absolutePath,
                    filter = filter,
                    fromCamera = true
                )
                val p2 = EditablePage(
                    sourceUri = Uri.fromFile(rightFile),
                    localOriginalPath = rightFile.absolutePath,
                    filter = filter,
                    fromCamera = true
                )
                _editorState.update { s ->
                    val next = s.pages + p1 + p2
                    s.copy(pages = next, selectedPageIndex = next.lastIndex, isPreparingImages = false)
                }
            }.onFailure { err ->
                _editorState.update { it.copy(isPreparingImages = false, errorMessage = err.message) }
            }
        }
    }

    fun clearEditorSession() {
        val active = _editorState.value.pages.mapNotNull { it.localOriginalPath }.toSet()
        _editorState.value = EditorUiState()
        viewModelScope.launch { ImageProcessor.cleanupUnusedOriginals(appContext, active) }
    }

    fun selectPage(index: Int) {
        _editorState.update { if (index in it.pages.indices) it.copy(selectedPageIndex = index, isCropMode = false) else it }
    }

    fun toggleCropMode(enabled: Boolean? = null) {
        _editorState.update { it.copy(isCropMode = enabled ?: !it.isCropMode) }
    }

    fun autoDetectCurrentPageEdges() {
        val state = _editorState.value
        val page = state.pages.getOrNull(state.selectedPageIndex) ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isDetectingEdges = true) }
            val quad = ImageProcessor.detectDocumentQuad(appContext, page)
            updateCurrentPage { it.copy(cropQuad = quad, previewRevision = it.previewRevision + 1) }
            _editorState.update { it.copy(isDetectingEdges = false, isCropMode = true) }
        }
    }

    fun updateCurrentPageCropQuad(quad: CropQuad) =
        updateCurrentPage { it.copy(cropQuad = quad, previewRevision = it.previewRevision + 1) }

    fun resetCurrentPageCrop() =
        updateCurrentPage { it.copy(cropQuad = CropQuad.full(), previewRevision = it.previewRevision + 1) }

    fun rotateCurrentPage(deltaDegrees: Int) {
        updateCurrentPage { page ->
            val next = (((page.rotationDegrees + deltaDegrees) % 360) + 360) % 360
            page.copy(rotationDegrees = next, cropQuad = CropQuad.full(), previewRevision = page.previewRevision + 1)
        }
    }

    fun applyFilterToCurrentPage(filter: ScanFilter, applyToAll: Boolean = false) {
        _editorState.update { state ->
            state.copy(
                pages = state.pages.mapIndexed { idx, page ->
                    if (applyToAll || idx == state.selectedPageIndex) {
                        page.copy(filter = filter, previewRevision = page.previewRevision + 1)
                    } else page
                }
            )
        }
    }

    fun applyBrightnessContrast(brightness: Float, contrast: Float) {
        updateCurrentPage {
            it.copy(
                brightness = brightness.coerceIn(-0.45f, 0.45f),
                contrast = contrast.coerceIn(0.6f, 1.8f),
                previewRevision = it.previewRevision + 1
            )
        }
    }

    fun applyResizeToCurrentPage(preset: ResizePreset, applyToAll: Boolean = false) {
        _editorState.update { state ->
            state.copy(
                pages = state.pages.mapIndexed { idx, page ->
                    if (applyToAll || idx == state.selectedPageIndex) {
                        page.copy(resizePreset = preset, previewRevision = page.previewRevision + 1)
                    } else page
                }
            )
        }
    }

    fun duplicateCurrentPage() {
        _editorState.update { state ->
            val page = state.pages.getOrNull(state.selectedPageIndex) ?: return@update state
            val mutable = state.pages.toMutableList()
            mutable.add(state.selectedPageIndex + 1, page.copy(id = java.util.UUID.randomUUID().toString()))
            state.copy(pages = mutable, selectedPageIndex = state.selectedPageIndex + 1)
        }
    }

    fun deletePageAt(index: Int) {
        _editorState.update { state ->
            if (index !in state.pages.indices) return@update state
            val mutable = state.pages.toMutableList().apply { removeAt(index) }
            val newSelected = if (mutable.isEmpty()) 0 else minOf(state.selectedPageIndex, mutable.lastIndex)
            state.copy(pages = mutable, selectedPageIndex = newSelected, isCropMode = false)
        }
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        _editorState.update { state ->
            if (fromIndex !in state.pages.indices || toIndex !in state.pages.indices || fromIndex == toIndex) {
                return@update state
            }
            val mutable = state.pages.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            val newSelected = if (state.selectedPageIndex == fromIndex) toIndex else {
                val selectedId = state.pages[state.selectedPageIndex].id
                mutable.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
            }
            state.copy(pages = mutable, selectedPageIndex = newSelected)
        }
    }

    private fun updateCurrentPage(transform: (EditablePage) -> EditablePage) {
        _editorState.update { state ->
            val idx = state.selectedPageIndex
            if (idx !in state.pages.indices) return@update state
            val mutable = state.pages.toMutableList()
            mutable[idx] = transform(mutable[idx])
            state.copy(pages = mutable)
        }
    }

    suspend fun loadPreviewBitmap(page: EditablePage, maxDim: Int = 1200, ignoreCrop: Boolean = false): Bitmap? {
        return if (ignoreCrop) {
            ImageProcessor.loadRotatedBase(appContext, page, maxDim)
        } else {
            ImageProcessor.renderProcessedBitmap(appContext, page, maxTargetDim = maxDim, applyResizePreset = true)
        }
    }

    fun suggestPdfFileName(): String {
        val existing = allDocuments.value.map { it.displayName }.toSet()
        return PdfCreationEngine.suggestDefaultFileName(userSettings.value.defaultFilePrefix, existing)
    }

    // --- PDF Generation (Ad-free by default unless remote flag explicitly enables ads for free users) ---

    fun requestPdfGeneration(
        activity: Activity?,
        settings: PdfGenerationSettings,
        isPremium: Boolean,
        freeMaxPages: Int,
        onRequireUpgrade: () -> Unit,
        onCreated: (Long) -> Unit
    ) {
        val pages = _editorState.value.pages
        if (pages.isEmpty()) {
            _editorState.update { it.copy(errorMessage = "Add at least one image before creating a PDF.") }
            return
        }
        if (!isPremium && pages.size > freeMaxPages) {
            onRequireUpgrade()
            return
        }
        adManager.showRewardedOrProceed(
            activity = activity,
            onProceed = { executePdfGeneration(settings, onCreated) },
            onDismissedEarly = { executePdfGeneration(settings, onCreated) }
        )
    }

    private fun executePdfGeneration(settings: PdfGenerationSettings, onCreated: (Long) -> Unit) {
        val pages = _editorState.value.pages
        if (pages.isEmpty()) return
        pdfGenerationJob?.cancel()
        pdfGenerationJob = viewModelScope.launch {
            _editorState.update {
                it.copy(isGenerating = true, generationCurrent = 0, generationTotal = pages.size, errorMessage = null)
            }
            PdfCreationEngine.createPdfFromPages(
                context = appContext,
                pages = pages,
                settings = settings,
                onProgress = { curr, total ->
                    _editorState.update { it.copy(generationCurrent = curr, generationTotal = total) }
                }
            ).onSuccess { created ->
                val docId = docRepo.recordCreatedPdf(created, folderName = userSettings.value.defaultFolderName)
                _editorState.update { it.copy(isGenerating = false) }
                clearEditorSession()
                onCreated(docId)
            }.onFailure { err ->
                if (err is CancellationException) {
                    _editorState.update { it.copy(isGenerating = false) }
                } else {
                    _editorState.update {
                        it.copy(isGenerating = false, errorMessage = err.message ?: "Failed to create PDF.")
                    }
                }
            }
        }
    }

    fun cancelPdfGeneration() {
        pdfGenerationJob?.cancel()
        pdfGenerationJob = null
        _editorState.update { it.copy(isGenerating = false) }
    }

    fun clearEditorError() { _editorState.update { it.copy(errorMessage = null) } }

    // --- PDF Tools Execution ---

    fun resetToolState() { _toolState.value = ToolExecutionState.Idle }

    private fun launchToolCreation(
        label: String,
        isLocked: Boolean = false,
        block: suspend () -> Result<com.example.engine.PdfCreationResult>
    ) {
        viewModelScope.launch {
            _toolState.value = ToolExecutionState.Running(label)
            block().onSuccess { res ->
                val id = docRepo.recordCreatedPdf(res, userSettings.value.defaultFolderName, isLocked = isLocked)
                _toolState.value = ToolExecutionState.Success(id, "Created ${res.displayName} (${res.pageCount}p)")
            }.onFailure { err ->
                _toolState.value = ToolExecutionState.Error(err.message ?: "Operation failed.")
            }
        }
    }

    fun mergeSelectedPdfs(docs: List<PdfDocumentEntity>, outputName: String) {
        val files = docs.mapNotNull { docRepo.getFileForDocument(it) }
        if (files.size < 2) {
            _toolState.value = ToolExecutionState.Error("At least 2 available PDFs are required.")
            return
        }
        launchToolCreation("Merging PDFs…") {
            PdfToolsEngine.mergePdfs(appContext, files, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Merging pages…", c, t)
            }
        }
    }

    fun splitOrExtractPdf(doc: PdfDocumentEntity, pageIndicesZeroBased: List<Int>, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Extracting pages…") {
            PdfToolsEngine.splitOrExtractPages(appContext, file, pageIndicesZeroBased, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Writing page…", c, t)
            }
        }
    }

    fun rotatePdfDocument(doc: PdfDocumentEntity, degrees: Int, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Rotating PDF…") {
            PdfToolsEngine.rotatePdf(appContext, file, degrees, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Rotating page…", c, t)
            }
        }
    }

    fun compressPdfDocument(doc: PdfDocumentEntity, quality: PdfQuality, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        val beforeBytes = file.length()
        viewModelScope.launch {
            _toolState.value = ToolExecutionState.Running("Compressing PDF…")
            PdfToolsEngine.compressPdf(appContext, file, quality, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Optimizing page…", c, t)
            }.onSuccess { res ->
                val id = docRepo.recordCreatedPdf(res, userSettings.value.defaultFolderName)
                val beforeKb = (beforeBytes / 1024).coerceAtLeast(1)
                val afterKb = (res.fileSizeBytes / 1024).coerceAtLeast(1)
                _toolState.value = ToolExecutionState.Success(id, "Compressed: ${beforeKb}KB → ${afterKb}KB")
            }.onFailure { err ->
                _toolState.value = ToolExecutionState.Error(err.message ?: "Compression failed.")
            }
        }
    }

    fun compressToTargetKb(doc: PdfDocumentEntity, targetKb: Int, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        val beforeKb = (file.length() / 1024).coerceAtLeast(1)
        viewModelScope.launch {
            _toolState.value = ToolExecutionState.Running("Optimizing to ${targetKb}KB…")
            PdfAdvancedEngine.compressToTargetKb(appContext, file, targetKb, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Tuning compression…", c, t)
            }.onSuccess { res ->
                val id = docRepo.recordCreatedPdf(res, userSettings.value.defaultFolderName)
                val afterKb = (res.fileSizeBytes / 1024).coerceAtLeast(1)
                _toolState.value = ToolExecutionState.Success(id, "Resized: ${beforeKb}KB → ${afterKb}KB")
            }.onFailure { err ->
                _toolState.value = ToolExecutionState.Error(err.message ?: "Resize failed.")
            }
        }
    }

    fun inspectPdfDocument(doc: PdfDocumentEntity) {
        viewModelScope.launch {
            val file = docRepo.getFileForDocument(doc)
                ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return@launch }
            PdfToolsEngine.inspectPdf(file)
                .onSuccess { info -> _toolState.value = ToolExecutionState.Inspected(doc, info) }
                .onFailure { _toolState.value = ToolExecutionState.Error(it.message ?: "Could not inspect PDF.") }
        }
    }

    fun lockPdf(doc: PdfDocumentEntity, password: String, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Encrypting PDF…", isLocked = true) {
            PdfAdvancedEngine.lockPdfWithPassword(appContext, file, password, outputName)
        }
    }

    fun unlockPdf(doc: PdfDocumentEntity, password: String, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Unlocking PDF…", isLocked = false) {
            PdfAdvancedEngine.unlockPdfWithPassword(appContext, file, password, outputName)
        }
    }

    fun textToPdf(title: String, body: String, outputName: String) {
        launchToolCreation("Creating Text PDF…") {
            PdfAdvancedEngine.textToPdf(appContext, title, body, outputName, userSettings.value.defaultPageSize)
        }
    }

    fun officeOrTextFileToPdf(uri: Uri, outputName: String) {
        launchToolCreation("Converting Document to PDF…") {
            PdfAdvancedEngine.officeOrTextUriToPdf(appContext, uri, outputName)
        }
    }

    fun webBitmapsToPdf(bitmaps: List<Bitmap>, outputName: String) {
        launchToolCreation("Saving Webpage as PDF…") {
            PdfAdvancedEngine.bitmapsToPdf(appContext, bitmaps, outputName)
        }
    }

    fun pdfToImages(doc: PdfDocumentEntity, asPng: Boolean) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        viewModelScope.launch {
            _toolState.value = ToolExecutionState.Running("Exporting pages…")
            PdfAdvancedEngine.pdfToImages(appContext, file, doc.displayName, asPng) { c, t ->
                _toolState.value = ToolExecutionState.Running("Saving image…", c, t)
            }.onSuccess { count ->
                _toolState.value = ToolExecutionState.TextExtracted(
                    text = "Exported $count page(s) to Pictures/PinkoraPDF.",
                    title = "PDF to Images Complete"
                )
            }.onFailure { err ->
                _toolState.value = ToolExecutionState.Error(err.message ?: "Export failed.")
            }
        }
    }

    fun extractOcrOrText(doc: PdfDocumentEntity) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        viewModelScope.launch {
            _toolState.value = ToolExecutionState.Running("Running OCR text extraction…")
            OcrAndBarcodeEngine.extractTextFromPdf(appContext, file, userSettings.value.ocrLanguage) { c, t ->
                _toolState.value = ToolExecutionState.Running("Recognizing text…", c, t)
            }.onSuccess { txt ->
                _toolState.value = ToolExecutionState.TextExtracted(txt, "Extracted Text (${doc.displayName})")
            }.onFailure { err ->
                _toolState.value = ToolExecutionState.Error(err.message ?: "OCR failed.")
            }
        }
    }

    fun makeSearchablePdf(doc: PdfDocumentEntity, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Embedding searchable OCR layer…") {
            OcrAndBarcodeEngine.createSearchablePdf(appContext, file, userSettings.value.ocrLanguage, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Scanning OCR page…", c, t)
            }
        }
    }

    fun organizeBlankAndReorder(doc: PdfDocumentEntity, pageTokens: List<Int>, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Rebuilding PDF…") {
            PdfAdvancedEngine.addBlankAndReorderPages(appContext, file, pageTokens, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Processing page…", c, t)
            }
        }
    }

    fun cropPdfPages(doc: PdfDocumentEntity, l: Float, t: Float, r: Float, b: Float, outputName: String) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Cropping PDF pages…") {
            PdfAdvancedEngine.cropPdfPages(appContext, file, l, t, r, b, outputName) { c, tot ->
                _toolState.value = ToolExecutionState.Running("Cropping page…", c, tot)
            }
        }
    }

    fun applyWatermarkHeaderFooterNumbers(
        doc: PdfDocumentEntity,
        watermark: String,
        header: String,
        footer: String,
        pageNumbers: Boolean,
        outputName: String
    ) {
        val file = docRepo.getFileForDocument(doc)
            ?: run { _toolState.value = ToolExecutionState.Error("PDF file unavailable."); return }
        launchToolCreation("Applying styling…") {
            PdfAdvancedEngine.addWatermarkHeaderFooterNumbers(
                appContext, file, watermark, header, footer, pageNumbers, outputName
            ) { c, t -> _toolState.value = ToolExecutionState.Running("Styling page…", c, t) }
        }
    }

    fun applyAnnotationsToPdf(
        doc: PdfDocumentEntity,
        overlays: Map<Int, List<PageAnnotationOverlay>>,
        outputName: String,
        onSavedDocId: (Long) -> Unit
    ) {
        val file = docRepo.getFileForDocument(doc) ?: run { showToast("PDF unavailable."); return }
        viewModelScope.launch {
            _toolState.value = ToolExecutionState.Running("Saving annotations…")
            PdfAdvancedEngine.applyAnnotationsToPdf(appContext, file, overlays, outputName) { c, t ->
                _toolState.value = ToolExecutionState.Running("Rendering page…", c, t)
            }.onSuccess { res ->
                val id = docRepo.recordCreatedPdf(res, userSettings.value.defaultFolderName)
                _toolState.value = ToolExecutionState.Idle
                showToast("Saved annotated PDF: ${res.displayName}")
                onSavedDocId(id)
            }.onFailure { err ->
                _toolState.value = ToolExecutionState.Error(err.message ?: "Failed to save annotations.")
            }
        }
    }

    // --- Signatures, Storage & Settings ---

    fun saveSignature(bitmap: Bitmap, label: String, onSaved: (File) -> Unit) {
        viewModelScope.launch {
            val file = docRepo.saveSignatureBitmap(bitmap, label)
            showToast("Signature saved.")
            onSaved(file)
        }
    }

    fun listSavedSignatures(): List<File> = docRepo.listSavedSignatures()

    fun refreshStorageStats() {
        viewModelScope.launch { _storageStats.value = docRepo.computeStorageStats() }
    }

    fun clearCache() {
        viewModelScope.launch {
            val cleared = docRepo.clearCache()
            refreshStorageStats()
            val kb = (cleared / 1024).coerceAtLeast(0)
            showToast("Cleared ${kb}KB of temporary cache.")
        }
    }

    fun setThemePreference(theme: ThemePreference) = viewModelScope.launch { settingsRepo.setThemePreference(theme) }
    fun setAppLanguage(lang: AppLanguage) = viewModelScope.launch { settingsRepo.setAppLanguage(lang) }
    fun setDefaultPageSize(size: PageSizeOption) = viewModelScope.launch { settingsRepo.setDefaultPageSize(size) }
    fun setDefaultQuality(q: PdfQuality) = viewModelScope.launch { settingsRepo.setDefaultQuality(q) }
    fun setDefaultFilePrefix(prefix: String) = viewModelScope.launch { settingsRepo.setDefaultFilePrefix(prefix) }
    fun setDefaultIncludeMargins(inc: Boolean) = viewModelScope.launch { settingsRepo.setDefaultIncludeMargins(inc) }
    fun setAutoSave(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoSaveToDevice(enabled) }
    fun setDefaultFolderName(folder: String) = viewModelScope.launch { settingsRepo.setDefaultFolderName(folder) }
    fun setScanAutoCapture(enabled: Boolean) = viewModelScope.launch { settingsRepo.setScanAutoCapture(enabled) }
    fun setScanAutoCrop(enabled: Boolean) = viewModelScope.launch { settingsRepo.setScanAutoCrop(enabled) }
    fun setScanDefaultFilter(filter: ScanFilter) = viewModelScope.launch { settingsRepo.setScanDefaultFilter(filter) }
    fun setScanDefaultFlash(enabled: Boolean) = viewModelScope.launch { settingsRepo.setScanDefaultFlash(enabled) }
    fun setScanShutterSound(enabled: Boolean) = viewModelScope.launch { settingsRepo.setScanShutterSound(enabled) }
    fun setOcrLanguage(lang: OcrLanguage) = viewModelScope.launch { settingsRepo.setOcrLanguage(lang) }
    fun setCloudBackupEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setCloudBackupEnabled(enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setNotificationsEnabled(enabled) }

    class Factory(
        private val context: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PinkoraViewModel(
                appContext = context.applicationContext,
                docRepo = container.documentRepository,
                settingsRepo = container.settingsRepository,
                adManager = container.adManager
            ) as T
        }
    }
}
