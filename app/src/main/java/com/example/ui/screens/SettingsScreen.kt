package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PdfDocumentEntity
import com.example.data.StorageStats
import com.example.model.AppLanguage
import com.example.model.OcrLanguage
import com.example.model.PageSizeOption
import com.example.model.PdfQuality
import com.example.model.ScanFilter
import com.example.model.ThemePreference
import com.example.model.UserSettings
import com.example.ui.AuthSubscriptionUiState
import com.example.ui.components.PinkoraLogoMark
import com.example.ui.components.ResponsiveContentBox
import com.example.util.FormatUtils
import com.example.util.LocalAppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    documents: List<PdfDocumentEntity>,
    storageStats: StorageStats,
    authState: AuthSubscriptionUiState,
    onRefreshStorage: () -> Unit,
    onClearCache: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onPageSizeChange: (PageSizeOption) -> Unit,
    onQualityChange: (PdfQuality) -> Unit,
    onPrefixSave: (String) -> Unit,
    onMarginsToggle: (Boolean) -> Unit,
    onAutoSaveToggle: (Boolean) -> Unit,
    onDefaultFolderSave: (String) -> Unit,
    onScanAutoCaptureToggle: (Boolean) -> Unit,
    onScanAutoCropToggle: (Boolean) -> Unit,
    onScanDefaultFilterChange: (ScanFilter) -> Unit,
    onScanDefaultFlashToggle: (Boolean) -> Unit,
    onScanShutterSoundToggle: (Boolean) -> Unit,
    onOcrLanguageChange: (OcrLanguage) -> Unit,
    onCloudBackupToggle: (Boolean) -> Unit,
    onSyncCloudNow: () -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onRestorePurchase: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) { onRefreshStorage() }
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    var prefixInput by remember(settings.defaultFilePrefix) { mutableStateOf(settings.defaultFilePrefix) }
    var folderInput by remember(settings.defaultFolderName) { mutableStateOf(settings.defaultFolderName) }
    var showAboutDialog by remember { mutableStateOf(false) }

    ResponsiveContentBox(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = strings.settings,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Account & Subscription
            item {
                SettingsSectionCard(
                    icon = Icons.Default.WorkspacePremium,
                    title = "Account & Subscription",
                    subtitle = if (authState.isPremium) strings.premiumPlan else strings.freePlan
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenProfile, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.AccountCircle, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.profile)
                        }
                        Button(onClick = onOpenUpgrade, modifier = Modifier.weight(1f)) {
                            Text(if (authState.isPremium) "Manage Plan" else "Upgrade")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = onRestorePurchase, modifier = Modifier.weight(1f)) {
                            Text("Restore / Sync Plan")
                        }
                        if (authState.currentUser != null) {
                            TextButton(onClick = onSignOut, modifier = Modifier.weight(1f)) {
                                Icon(Icons.AutoMirrored.Filled.Logout, null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Log Out")
                            }
                        }
                    }
                }
            }

            // Appearance & App Language
            item {
                SettingsSectionCard(
                    icon = Icons.Default.Palette,
                    title = strings.appearance,
                    subtitle = "Light, Dark or System theme"
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themePreference == mode,
                                onClick = { onThemeChange(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.language, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.appLanguage == lang,
                                onClick = { onLanguageChange(lang) },
                                label = { Text("${lang.nativeLabel} (${lang.label})") },
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }
                }
            }

            // PDF Defaults & Save Location
            item {
                SettingsSectionCard(
                    icon = Icons.Default.PictureAsPdf,
                    title = "PDF Export & Storage Defaults",
                    subtitle = "Page size, quality, prefix & save folder"
                ) {
                    Text("Default Page Size", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PageSizeOption.entries.forEach { size ->
                            FilterChip(
                                selected = settings.defaultPageSize == size,
                                onClick = { onPageSizeChange(size) },
                                label = { Text(size.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Default Quality", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PdfQuality.entries.forEach { q ->
                            FilterChip(
                                selected = settings.defaultQuality == q,
                                onClick = { onQualityChange(q) },
                                label = { Text(q.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Include White Margins",
                        subtitle = "Clean padding around PDF pages",
                        checked = settings.defaultIncludeMargins,
                        onCheckedChange = onMarginsToggle
                    )
                    SettingsSwitchRow(
                        title = "Auto-Save Created PDFs",
                        subtitle = "Automatically save scans into My Files",
                        checked = settings.autoSaveToDevice,
                        onCheckedChange = onAutoSaveToggle
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = prefixInput,
                            onValueChange = { prefixInput = it },
                            label = { Text("Filename Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onPrefixSave(prefixInput) }, enabled = prefixInput.trim().isNotEmpty()) {
                            Text("Save")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = folderInput,
                            onValueChange = { folderInput = it },
                            label = { Text("Default Save Folder") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onDefaultFolderSave(folderInput) }, enabled = folderInput.trim().isNotEmpty()) {
                            Text("Save")
                        }
                    }
                }
            }

            // Scanner Settings
            item {
                SettingsSectionCard(
                    icon = Icons.Default.DocumentScanner,
                    title = "Scanner Settings",
                    subtitle = "Auto-capture, auto-crop, flash & sound"
                ) {
                    SettingsSwitchRow(
                        title = "Auto-Capture Stable Pages",
                        subtitle = "Automatically shoot when edges lock green",
                        checked = settings.scanAutoCapture,
                        onCheckedChange = onScanAutoCaptureToggle
                    )
                    SettingsSwitchRow(
                        title = "Auto-Crop After Capture",
                        subtitle = "Run off-thread perspective edge detection",
                        checked = settings.scanAutoCrop,
                        onCheckedChange = onScanAutoCropToggle
                    )
                    SettingsSwitchRow(
                        title = "Default Camera Flash",
                        subtitle = "Enable torch when opening scanner",
                        checked = settings.scanDefaultFlash,
                        onCheckedChange = onScanDefaultFlashToggle
                    )
                    SettingsSwitchRow(
                        title = "Shutter Sound",
                        subtitle = "Play camera shutter audio on capture",
                        checked = settings.scanShutterSound,
                        onCheckedChange = onScanShutterSoundToggle
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Default Scan Filter", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScanFilter.entries.forEach { f ->
                            FilterChip(
                                selected = settings.scanDefaultFilter == f,
                                onClick = { onScanDefaultFilterChange(f) },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }
            }

            // OCR & Cloud Backup & Notifications
            item {
                SettingsSectionCard(
                    icon = Icons.Default.Translate,
                    title = "OCR, Cloud Sync & Alerts",
                    subtitle = "Text recognition language & cloud metadata sync"
                ) {
                    Text("OCR Recognition Language", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OcrLanguage.entries.forEach { ocr ->
                            FilterChip(
                                selected = settings.ocrLanguage == ocr,
                                onClick = { onOcrLanguageChange(ocr) },
                                label = { Text(ocr.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Cloud Metadata Backup",
                        subtitle = "Sync document index & bookmarks (Premium)",
                        checked = settings.cloudBackupEnabled,
                        onCheckedChange = onCloudBackupToggle
                    )
                    if (settings.cloudBackupEnabled) {
                        OutlinedButton(
                            onClick = onSyncCloudNow,
                            enabled = !authState.isSyncingCloud,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.CloudUpload, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (authState.isSyncingCloud) "Syncing…" else "Sync Metadata Now")
                        }
                    }
                    SettingsSwitchRow(
                        title = "App Notifications",
                        subtitle = "Billing approval & backup status alerts",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = onNotificationsToggle
                    )
                }
            }

            // Storage & Clear Cache
            item {
                SettingsSectionCard(
                    icon = Icons.Default.Storage,
                    title = "Storage & Cache",
                    subtitle = "All PDFs stored privately in app storage"
                ) {
                    Text(
                        text = "${documents.size} active PDFs • ${FormatUtils.formatFileSize(storageStats.pdfBytes)} PDFs • ${FormatUtils.formatFileSize(storageStats.cacheBytes)} Cache",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onClearCache,
                        modifier = Modifier.fillMaxWidth().testTag("settings_clear_cache_button")
                    ) {
                        Text("Clear Temporary Cache (${FormatUtils.formatFileSize(storageStats.cacheBytes)})")
                    }
                }
            }

            // Support, Rate, Share & Legal
            item {
                SettingsSectionCard(
                    icon = Icons.Default.Policy,
                    title = "Support & Legal",
                    subtitle = "Help, feedback, policies & app info"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    val pkg = context.packageName
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
                                    }.onFailure {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Star, null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rate App")
                            }
                            OutlinedButton(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Check out Pinkora PDF — Scan, Create, Save & Share PDFs effortlessly!")
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, "Share Pinkora PDF")) }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share App")
                            }
                        }

                        Button(
                            onClick = onOpenSupport,
                            modifier = Modifier.fillMaxWidth().testTag("settings_support_button")
                        ) {
                            Icon(Icons.Default.SupportAgent, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Feedback & Contact Support")
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = onOpenPrivacy, modifier = Modifier.weight(1f)) {
                                Text("Privacy Policy")
                            }
                            TextButton(onClick = onOpenTerms, modifier = Modifier.weight(1f)) {
                                Text("Terms of Use")
                            }
                            TextButton(onClick = { showAboutDialog = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Info, null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("About")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PinkoraLogoMark(size = 34.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Pinkora PDF", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Version 1.1.0 • Scan. Create. Save. Share.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Pinkora PDF") },
            text = {
                Text(
                    "Pinkora PDF v1.1.0\n\nA fast, offline-capable document scanner, editor, OCR reader, signer, and PDF converter built natively for Android."
                )
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
