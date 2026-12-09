package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PdfDocumentEntity
import com.example.ui.theme.PinkoraDeep
import com.example.ui.theme.PinkoraPrimary
import com.example.util.FormatUtils
import java.io.File

@Composable
fun PinkoraLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(11.dp),
        color = PinkoraPrimary
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = w * 0.11f

            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.18f, h * 0.14f),
                size = Size(w * 0.64f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                style = Stroke(width = stroke)
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.30f, h * 0.44f),
                end = Offset(w * 0.70f, h * 0.44f),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.75f),
                start = Offset(w * 0.30f, h * 0.62f),
                end = Offset(w * 0.58f, h * 0.62f),
                strokeWidth = stroke * 0.85f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun ResponsiveContentBox(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 760.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth()) {
            content()
        }
    }
}

@Composable
fun EmptyDocumentsCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_documents),
                contentDescription = "No PDF documents illustration",
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(148.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onActionClick,
                modifier = Modifier.testTag("empty_create_first_pdf_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(actionLabel, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
fun DocumentListItemCard(
    document: PdfDocumentEntity,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onAnnotate: (() -> Unit)? = null,
    onPrint: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("doc_card_${document.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DocumentThumbnailBox(
                thumbnailPath = document.thumbnailPath,
                modifier = Modifier.size(width = 52.dp, height = 66.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = document.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (document.isLocked) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${document.pageCount} ${if (document.pageCount == 1) "page" else "pages"} • ${FormatUtils.formatFileSize(document.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = FormatUtils.formatDate(document.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (document.folderName != "All Documents") {
                        Text(
                            text = " • ${document.folderName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (document.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (document.isFavorite) "Remove favorite" else "Favorite",
                        tint = if (document.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("doc_menu_${document.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Document options for ${document.displayName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DocumentContextMenu(
                    expanded = menuExpanded,
                    isFavorite = document.isFavorite,
                    onDismiss = { menuExpanded = false },
                    onOpen = { menuExpanded = false; onOpen() },
                    onShare = { menuExpanded = false; onShare() },
                    onSaveCopy = { menuExpanded = false; onSaveCopy() },
                    onRename = { menuExpanded = false; onRename() },
                    onDetails = { menuExpanded = false; onDetails() },
                    onDelete = { menuExpanded = false; onDelete() },
                    onToggleFavorite = onToggleFavorite?.let { cb -> { menuExpanded = false; cb() } },
                    onDuplicate = onDuplicate?.let { cb -> { menuExpanded = false; cb() } },
                    onMoveToFolder = onMoveToFolder?.let { cb -> { menuExpanded = false; cb() } },
                    onAnnotate = onAnnotate?.let { cb -> { menuExpanded = false; cb() } },
                    onPrint = onPrint?.let { cb -> { menuExpanded = false; cb() } }
                )
            }
        }
    }
}

@Composable
fun DocumentGridItemCard(
    document: PdfDocumentEntity,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onAnnotate: (() -> Unit)? = null,
    onPrint: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                DocumentThumbnailBox(
                    thumbnailPath = document.thumbnailPath,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                ) {
                    Text(
                        text = "${document.pageCount}p",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (document.isFavorite) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Favorite",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .size(18.dp)
                    )
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                RoundedCornerShape(10.dp)
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Options",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DocumentContextMenu(
                        expanded = menuExpanded,
                        isFavorite = document.isFavorite,
                        onDismiss = { menuExpanded = false },
                        onOpen = { menuExpanded = false; onOpen() },
                        onShare = { menuExpanded = false; onShare() },
                        onSaveCopy = { menuExpanded = false; onSaveCopy() },
                        onRename = { menuExpanded = false; onRename() },
                        onDetails = { menuExpanded = false; onDetails() },
                        onDelete = { menuExpanded = false; onDelete() },
                        onToggleFavorite = onToggleFavorite?.let { cb -> { menuExpanded = false; cb() } },
                        onDuplicate = onDuplicate?.let { cb -> { menuExpanded = false; cb() } },
                        onMoveToFolder = onMoveToFolder?.let { cb -> { menuExpanded = false; cb() } },
                        onAnnotate = onAnnotate?.let { cb -> { menuExpanded = false; cb() } },
                        onPrint = onPrint?.let { cb -> { menuExpanded = false; cb() } }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = document.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${FormatUtils.formatFileSize(document.fileSizeBytes)} • ${FormatUtils.formatDate(document.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DocumentThumbnailBox(
    thumbnailPath: String?,
    modifier: Modifier = Modifier
) {
    val thumbFile = remember(thumbnailPath) {
        thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (thumbFile != null) {
            AsyncImage(
                model = thumbFile,
                contentDescription = "PDF first page preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "PDF file",
                    tint = PinkoraDeep,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun DocumentContextMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onAnnotate: (() -> Unit)? = null,
    onPrint: (() -> Unit)? = null
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Open PDF") },
            leadingIcon = { Icon(Icons.Default.Visibility, contentDescription = null) },
            onClick = onOpen
        )
        if (onAnnotate != null) {
            DropdownMenuItem(
                text = { Text("Annotate & Sign") },
                leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) },
                onClick = onAnnotate
            )
        }
        if (onToggleFavorite != null) {
            DropdownMenuItem(
                text = { Text(if (isFavorite) "Unstar Favorite" else "Add to Favorites") },
                leadingIcon = { Icon(if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = null) },
                onClick = onToggleFavorite
            )
        }
        if (onMoveToFolder != null) {
            DropdownMenuItem(
                text = { Text("Move to Folder") },
                leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null) },
                onClick = onMoveToFolder
            )
        }
        if (onDuplicate != null) {
            DropdownMenuItem(
                text = { Text("Duplicate") },
                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                onClick = onDuplicate
            )
        }
        DropdownMenuItem(
            text = { Text("Share") },
            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
            onClick = onShare
        )
        if (onPrint != null) {
            DropdownMenuItem(
                text = { Text("Print") },
                leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                onClick = onPrint
            )
        }
        DropdownMenuItem(
            text = { Text("Save Copy") },
            leadingIcon = { Icon(Icons.Default.SaveAlt, contentDescription = null) },
            onClick = onSaveCopy
        )
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
            onClick = onRename
        )
        DropdownMenuItem(
            text = { Text("Details") },
            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
            onClick = onDetails
        )
        DropdownMenuItem(
            text = { Text("Move to Recycle Bin", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = onDelete
        )
    }
}

@Composable
fun RenamePdfDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName.removeSuffix(".pdf")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename PDF") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Document name") },
                singleLine = true,
                suffix = { Text(".pdf") },
                modifier = Modifier.fillMaxWidth().testTag("rename_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.trim().isNotEmpty(),
                modifier = Modifier.testTag("rename_confirm_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoveToFolderDialog(
    existingFolders: List<String>,
    currentFolder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderInput by remember(currentFolder) { mutableStateOf(currentFolder) }
    val presets = (existingFolders + listOf("All Documents", "Work", "Receipts", "IDs", "Study"))
        .distinct()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { folder ->
                        FilterChip(
                            selected = folderInput == folder,
                            onClick = { folderInput = folder },
                            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(folder) }
                        )
                    }
                }
                OutlinedTextField(
                    value = folderInput,
                    onValueChange = { folderInput = it },
                    label = { Text("Or enter custom folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(folderInput.trim().ifBlank { "All Documents" }) }
            ) {
                Text("Move")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    documentName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Recycle Bin?") },
        text = {
            Text("\"$documentName\" will move to your Recycle Bin and can be restored anytime for 30 days.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("delete_confirm_button")
            ) {
                Text("Move to Bin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StaleDocumentDialog(
    document: PdfDocumentEntity,
    onDismiss: () -> Unit,
    onRemoveRecord: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("File Unavailable") },
        text = {
            Text("\"${document.displayName}\" was moved or deleted externally. Remove this stale record from My Files?")
        },
        confirmButton = {
            Button(onClick = onRemoveRecord) { Text("Remove Record") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePdfSourceBottomSheet(
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    onScanCamera: () -> Unit,
    onImportPdf: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Create or Import PDF",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Choose a source to start building your document",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            SourceChoiceRow(
                icon = Icons.Default.CameraAlt,
                title = "Scan with Camera",
                subtitle = "Live edge outline, auto-capture, ID & Book modes",
                onClick = { onDismiss(); onScanCamera() }
            )
            SourceChoiceRow(
                icon = Icons.Default.AddPhotoAlternate,
                title = "Select from Gallery",
                subtitle = "Combine one or multiple photos into a PDF",
                onClick = { onDismiss(); onPickGallery() }
            )
            SourceChoiceRow(
                icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                title = "Import Existing PDF",
                subtitle = "Add a PDF from device storage to My Files",
                onClick = { onDismiss(); onImportPdf() }
            )
        }
    }
}

@Composable
private fun SourceChoiceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
