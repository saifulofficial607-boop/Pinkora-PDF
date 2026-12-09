package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PdfDocumentEntity
import com.example.ui.components.DocumentThumbnailBox
import com.example.ui.components.ResponsiveContentBox
import com.example.util.FormatUtils

private data class PdfUtilityTile(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val isPremiumOnly: Boolean = false
)

private val pdfUtilities = listOf(
    PdfUtilityTile("scan_camera", "Scan to PDF", "Live edge camera scanner", Icons.Default.DocumentScanner),
    PdfUtilityTile("images_to_pdf", "Images to PDF", "Convert photos into PDF", Icons.Default.Collections),
    PdfUtilityTile("text_to_pdf", "Text to PDF", "Write or paste text into PDF", Icons.Default.TextFields),
    PdfUtilityTile("office_to_pdf", "Word/Docs to PDF", "Convert DOCX, XLSX, PPTX, TXT", Icons.Default.Description),
    PdfUtilityTile("web_to_pdf", "Web URL to PDF", "Capture webpage as PDF", Icons.Default.Language),
    PdfUtilityTile("pdf_to_images", "PDF to Images", "Export pages as JPG or PNG", Icons.Default.Image, isPremiumOnly = true),

    PdfUtilityTile("annotate_pick", "Annotate & Sign", "Draw, highlight, stamps, e-sign", Icons.Default.Draw, isPremiumOnly = true),
    PdfUtilityTile("merge", "Merge PDFs", "Combine multiple PDFs", Icons.AutoMirrored.Filled.CallMerge),
    PdfUtilityTile("split", "Split by Range", "Save page range as PDF", Icons.Default.ContentCut),
    PdfUtilityTile("extract", "Extract Pages", "Pick specific pages", Icons.Default.FilterNone),
    PdfUtilityTile("organize_pages", "Reorder / Blank", "Reorder, delete, add blank page", Icons.Default.Reorder),
    PdfUtilityTile("rotate", "Rotate PDF", "Rotate 90°, 180°, 270°", Icons.AutoMirrored.Filled.RotateRight),
    PdfUtilityTile("crop_pages", "Crop PDF Pages", "Trim white margins cleanly", Icons.Default.Crop),
    PdfUtilityTile("watermark_hf_numbers", "Watermark & Nos.", "Watermark, header, footer, #", Icons.Default.WaterDrop, isPremiumOnly = true),

    PdfUtilityTile("compress", "Compress PDF", "Low/Medium/High size presets", Icons.Default.Compress),
    PdfUtilityTile("resize_kb", "Resize to Target KB", "Hit exact KB target size", Icons.Default.FormatListNumbered),
    PdfUtilityTile("lock", "Lock PDF", "Encrypt with password", Icons.Default.Lock, isPremiumOnly = true),
    PdfUtilityTile("unlock", "Unlock PDF", "Remove PDF password", Icons.Default.LockOpen, isPremiumOnly = true),

    PdfUtilityTile("ocr_extract", "OCR Extract Text", "English, Hindi & mixed text", Icons.Default.Translate, isPremiumOnly = true),
    PdfUtilityTile("searchable_pdf", "Searchable PDF", "Embed invisible OCR text layer", Icons.Default.Description, isPremiumOnly = true),
    PdfUtilityTile("qr_scanner", "QR / Barcode", "Scan QR & barcodes instantly", Icons.Default.QrCodeScanner),
    PdfUtilityTile("compare_pdf", "Compare PDFs", "Side-by-side visual compare", Icons.AutoMirrored.Filled.CompareArrows),
    PdfUtilityTile("print", "Print PDF", "Send to system printer", Icons.Default.Print),
    PdfUtilityTile("rename", "Rename PDF", "Rename any saved PDF", Icons.Default.DriveFileRenameOutline),
    PdfUtilityTile("share", "Share PDF", "Send via any Android app", Icons.Default.Share),
    PdfUtilityTile("info", "PDF Info", "Pages, dimensions, size", Icons.Default.Info)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    documents: List<PdfDocumentEntity>,
    isPremium: Boolean,
    onImagesToPdf: () -> Unit,
    onScanToPdf: () -> Unit,
    onOpenToolWorkspace: (String) -> Unit,
    onOpenAnnotateDoc: (Long) -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenComparePdf: () -> Unit,
    onRequirePremium: () -> Unit,
    onQuickRename: (PdfDocumentEntity) -> Unit,
    onQuickShare: (PdfDocumentEntity) -> Unit,
    onQuickPrint: (PdfDocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var quickPickMode by remember { mutableStateOf<String?>(null) }

    ResponsiveContentBox(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    Text(
                        text = "PDF Tools Suite",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Convert, scan, organize, sign, OCR & secure privately",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(pdfUtilities, key = { it.id }) { tool ->
                val locked = tool.isPremiumOnly && !isPremium
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            if (locked) {
                                onRequirePremium()
                            } else {
                                when (tool.id) {
                                    "scan_camera" -> onScanToPdf()
                                    "images_to_pdf" -> onImagesToPdf()
                                    "qr_scanner" -> onOpenQrScanner()
                                    "compare_pdf" -> onOpenComparePdf()
                                    "annotate_pick", "rename", "share", "print" -> quickPickMode = tool.id
                                    else -> onOpenToolWorkspace(tool.id)
                                }
                            }
                        }
                        .testTag("tool_card_${tool.id}"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(tool.icon, contentDescription = tool.title, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (locked) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Lock,
                                            contentDescription = "Premium",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("PRO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            tool.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    quickPickMode?.let { mode ->
        ModalBottomSheet(onDismissRequest = { quickPickMode = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                val heading = when (mode) {
                    "annotate_pick" -> "Select PDF to Annotate / Sign"
                    "rename" -> "Select PDF to Rename"
                    "print" -> "Select PDF to Print"
                    else -> "Select PDF to Share"
                }
                Text(heading, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                if (documents.isEmpty()) {
                    Text(
                        "No saved PDFs yet. Create or import a PDF first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(320.dp)
                    ) {
                        items(documents, key = { it.id }) { doc ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        quickPickMode = null
                                        when (mode) {
                                            "annotate_pick" -> onOpenAnnotateDoc(doc.id)
                                            "rename" -> onQuickRename(doc)
                                            "print" -> onQuickPrint(doc)
                                            else -> onQuickShare(doc)
                                        }
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    DocumentThumbnailBox(thumbnailPath = doc.thumbnailPath, modifier = Modifier.size(width = 40.dp, height = 52.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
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
                }
            }
        }
    }
}
