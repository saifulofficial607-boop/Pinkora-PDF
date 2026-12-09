package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ads.PinkoraNativeAdCard
import com.example.data.PdfDocumentEntity
import com.example.model.RemoteAnnouncement
import com.example.model.UserProfile
import com.example.ui.components.DocumentListItemCard
import com.example.ui.components.EmptyDocumentsCard
import com.example.ui.components.PinkoraLogoMark
import com.example.ui.components.ResponsiveContentBox
import com.example.util.LocalAppStrings

@Composable
fun HomeScreen(
    recentDocuments: List<PdfDocumentEntity>,
    userProfile: UserProfile?,
    userPhotoFallback: String?,
    isPremium: Boolean,
    showAds: Boolean,
    announcement: RemoteAnnouncement?,
    onScanDocument: () -> Unit,
    onGalleryToPdf: () -> Unit,
    onCreatePdfOptions: () -> Unit,
    onOpenMyPdfs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenUpgrade: () -> Unit,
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
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val strings = LocalAppStrings.current
    val favCount = remember(recentDocuments) { recentDocuments.count { it.isFavorite } }
    val photoUrl = userProfile?.photoUrl?.ifBlank { userPhotoFallback.orEmpty() } ?: userPhotoFallback.orEmpty()

    ResponsiveContentBox(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PinkoraLogoMark(size = 40.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        onClick = onOpenUpgrade,
                        shape = RoundedCornerShape(50),
                        color = if (isPremium) Color(0xFF1FA971).copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("home_plan_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = null,
                                tint = if (isPremium) Color(0xFF1FA971) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPremium) "PRO" else "Upgrade",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isPremium) Color(0xFF1FA971) else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("home_profile_button")
                    ) {
                        if (photoUrl.isNotBlank()) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = strings.profile,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(30.dp).clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = strings.profile,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Open Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (announcement != null && announcement.enabled && (announcement.title.isNotBlank() || announcement.message.isNotBlank())) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (announcement.title.isNotBlank()) {
                                    Text(announcement.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                if (announcement.message.isNotBlank()) {
                                    Text(announcement.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            // Hero Card
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn() + slideInVertically { it / 8 }
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.surface
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.hero_heading),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.hero_subtitle),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                Button(
                                    onClick = onScanDocument,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("hero_scan_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DocumentScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.scanDocument)
                                }
                            }
                        }
                    }
                }
            }

            // 4 Main Action Cards
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 600.dp
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ActionTileCard(
                                icon = Icons.Default.Collections,
                                title = strings.galleryToPdf,
                                description = "Turn photos into a PDF.",
                                onClick = onGalleryToPdf,
                                testTag = "action_gallery_to_pdf",
                                modifier = Modifier.weight(1f)
                            )
                            ActionTileCard(
                                icon = Icons.Default.DocumentScanner,
                                title = strings.scanDocument,
                                description = "Live edge & batch scan.",
                                onClick = onScanDocument,
                                testTag = "action_scan_document",
                                modifier = Modifier.weight(1f)
                            )
                            ActionTileCard(
                                icon = Icons.Default.NoteAdd,
                                title = strings.createPdf,
                                description = "Scan, photos or import PDF.",
                                onClick = onCreatePdfOptions,
                                testTag = "action_create_pdf",
                                modifier = Modifier.weight(1f)
                            )
                            ActionTileCard(
                                icon = Icons.Default.FolderOpen,
                                title = strings.myPdfs,
                                description = "${recentDocuments.size} saved • $favCount starred",
                                onClick = onOpenMyPdfs,
                                testTag = "action_my_pdfs",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ActionTileCard(
                                    icon = Icons.Default.Collections,
                                    title = strings.galleryToPdf,
                                    description = "Turn photos into a PDF.",
                                    onClick = onGalleryToPdf,
                                    testTag = "action_gallery_to_pdf",
                                    modifier = Modifier.weight(1f)
                                )
                                ActionTileCard(
                                    icon = Icons.Default.DocumentScanner,
                                    title = strings.scanDocument,
                                    description = "Live edge & batch scan.",
                                    onClick = onScanDocument,
                                    testTag = "action_scan_document",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ActionTileCard(
                                    icon = Icons.Default.NoteAdd,
                                    title = strings.createPdf,
                                    description = "Scan, photos or import PDF.",
                                    onClick = onCreatePdfOptions,
                                    testTag = "action_create_pdf",
                                    modifier = Modifier.weight(1f)
                                )
                                ActionTileCard(
                                    icon = Icons.Default.FolderOpen,
                                    title = strings.myPdfs,
                                    description = "${recentDocuments.size} saved • $favCount starred",
                                    onClick = onOpenMyPdfs,
                                    testTag = "action_my_pdfs",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (showAds) {
                item {
                    PinkoraNativeAdCard(enabled = true)
                }
            }

            // Recent Documents Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.recentFiles,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (favCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("$favCount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    if (recentDocuments.isNotEmpty()) {
                        TextButton(onClick = onOpenMyPdfs) {
                            Text("See All")
                        }
                    }
                }
            }

            if (recentDocuments.isEmpty()) {
                item {
                    EmptyDocumentsCard(
                        title = stringResource(R.string.empty_recent_title),
                        subtitle = stringResource(R.string.empty_recent_subtitle),
                        actionLabel = stringResource(R.string.create_first_pdf),
                        onActionClick = onCreatePdfOptions
                    )
                }
            } else {
                items(recentDocuments.take(5), key = { it.id }) { doc ->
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
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun ActionTileCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2
            )
        }
    }
}
