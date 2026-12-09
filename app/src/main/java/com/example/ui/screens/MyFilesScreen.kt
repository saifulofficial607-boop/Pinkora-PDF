package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ads.PinkoraNativeAdCard
import com.example.data.PdfDocumentEntity
import com.example.model.SortOrder
import com.example.ui.MyFilesUiState
import com.example.ui.components.DocumentGridItemCard
import com.example.ui.components.DocumentListItemCard
import com.example.ui.components.EmptyDocumentsCard
import com.example.ui.components.ResponsiveContentBox
import com.example.util.LocalAppStrings

@Composable
fun MyFilesScreen(
    state: MyFilesUiState,
    showAds: Boolean,
    trashedCount: Int,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onSelectFolder: (String) -> Unit,
    onToggleOnlyFavorites: () -> Unit,
    onToggleGridView: () -> Unit,
    onImportPdf: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onRefresh: () -> Unit,
    onCreateNew: () -> Unit,
    onOpenDocument: (PdfDocumentEntity) -> Unit,
    onShareDocument: (PdfDocumentEntity) -> Unit,
    onSaveCopyDocument: (PdfDocumentEntity) -> Unit,
    onRenameDocument: (PdfDocumentEntity) -> Unit,
    onDetailsDocument: (PdfDocumentEntity) -> Unit,
    onDeleteDocument: (PdfDocumentEntity) -> Unit,
    onToggleFavorite: (PdfDocumentEntity) -> Unit,
    onDuplicateDocument: (PdfDocumentEntity) -> Unit,
    onMoveToFolder: (PdfDocumentEntity) -> Unit,
    onAnnotateDocument: (PdfDocumentEntity) -> Unit,
    onPrintDocument: (PdfDocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val strings = LocalAppStrings.current

    ResponsiveContentBox(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.navMyFiles,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.documents.size} ${if (state.documents.size == 1) "document" else "documents"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onImportPdf,
                    modifier = Modifier.testTag("my_files_import_button")
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = "Import PDF")
                }
                IconButton(
                    onClick = onOpenRecycleBin,
                    modifier = Modifier.testTag("my_files_trash_button")
                ) {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = "${strings.recycleBin} ($trashedCount)",
                        tint = if (trashedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("my_files_refresh_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh list")
                }
                Box {
                    IconButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.testTag("my_files_sort_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort files")
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = order.label,
                                        color = if (order == state.sortOrder) {
                                            MaterialTheme.colorScheme.primary
                                        } else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortChange(order)
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleGridView,
                    modifier = Modifier.testTag("my_files_view_toggle")
                ) {
                    Icon(
                        imageVector = if (state.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = if (state.isGridView) "Switch to list view" else "Switch to grid view"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("my_files_search_input"),
                placeholder = { Text("Search PDFs by name…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Folder + Favorites chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.onlyFavorites,
                    onClick = onToggleOnlyFavorites,
                    leadingIcon = {
                        Icon(
                            if (state.onlyFavorites) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(strings.favorites) },
                    modifier = Modifier.testTag("filter_favorites_chip")
                )
                state.folders.forEach { folder ->
                    FilterChip(
                        selected = state.selectedFolder == folder,
                        onClick = { onSelectFolder(folder) },
                        leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(folder) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (state.documents.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    val isFiltered = state.searchQuery.isNotBlank() || state.onlyFavorites || state.selectedFolder != "All Documents"
                    EmptyDocumentsCard(
                        title = if (!isFiltered) "Your PDF library is empty" else "No matching PDFs",
                        subtitle = if (!isFiltered) {
                            "Scan a document or convert gallery photos to save your first PDF here."
                        } else {
                            "Try another search term, folder, or clear filters."
                        },
                        actionLabel = if (!isFiltered) "Create your first PDF" else "Reset Filters",
                        onActionClick = {
                            if (!isFiltered) {
                                onCreateNew()
                            } else {
                                onSearchChange("")
                                onSelectFolder("All Documents")
                                if (state.onlyFavorites) onToggleOnlyFavorites()
                            }
                        },
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            } else if (state.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.documents, key = { it.id }) { doc ->
                        DocumentGridItemCard(
                            document = doc,
                            onOpen = { onOpenDocument(doc) },
                            onShare = { onShareDocument(doc) },
                            onSaveCopy = { onSaveCopyDocument(doc) },
                            onRename = { onRenameDocument(doc) },
                            onDetails = { onDetailsDocument(doc) },
                            onDelete = { onDeleteDocument(doc) },
                            onToggleFavorite = { onToggleFavorite(doc) },
                            onDuplicate = { onDuplicateDocument(doc) },
                            onMoveToFolder = { onMoveToFolder(doc) },
                            onAnnotate = { onAnnotateDocument(doc) },
                            onPrint = { onPrintDocument(doc) }
                        )
                    }
                    if (showAds && state.documents.size >= 2) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PinkoraNativeAdCard(enabled = true, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(state.documents, key = { _, doc -> doc.id }) { index, doc ->
                        DocumentListItemCard(
                            document = doc,
                            onOpen = { onOpenDocument(doc) },
                            onShare = { onShareDocument(doc) },
                            onSaveCopy = { onSaveCopyDocument(doc) },
                            onRename = { onRenameDocument(doc) },
                            onDetails = { onDetailsDocument(doc) },
                            onDelete = { onDeleteDocument(doc) },
                            onToggleFavorite = { onToggleFavorite(doc) },
                            onDuplicate = { onDuplicateDocument(doc) },
                            onMoveToFolder = { onMoveToFolder(doc) },
                            onAnnotate = { onAnnotateDocument(doc) },
                            onPrint = { onPrintDocument(doc) }
                        )
                        if (showAds && (index + 1) % 4 == 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            PinkoraNativeAdCard(enabled = true)
                        }
                    }
                    if (showAds && state.documents.size in 2..3) {
                        item {
                            PinkoraNativeAdCard(enabled = true, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}
