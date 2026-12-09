package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.ResponsiveContentBox

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SupportFeedbackScreen(
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (category: String, subject: String, message: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val categories = listOf(
        "bug" to "Bug Report",
        "feature" to "Feature Request",
        "billing" to "Payment / Plan",
        "other" to "Other Feedback"
    )
    var category by remember { mutableStateOf("bug") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Feedback & Support") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("support_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        ResponsiveContentBox(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Need help, found an issue, or verifying a payment? Send us a message directly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { (id, label) ->
                        FilterChip(
                            selected = category == id,
                            onClick = { category = id },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("support_subject_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Describe your feedback or issue *") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("support_message_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Button(
                    onClick = { onSubmit(category, subject, message) },
                    enabled = !isSubmitting && message.trim().length >= 5,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("support_submit_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Send Feedback")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyTermsScreen(
    docType: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isPrivacy = docType.equals("privacy", ignoreCase = true)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(if (isPrivacy) "Privacy Policy" else "Terms of Service") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("legal_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        ResponsiveContentBox(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isPrivacy) "Pinkora PDF Privacy Policy" else "Pinkora PDF Terms of Service",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (isPrivacy) {
                            LegalParagraph(
                                "1. On-Device Document Processing",
                                "All document scanning, edge detection, cropping, image filtering, PDF creation, compression, encryption, signing, and OCR happen locally on your Android device."
                            )
                            LegalParagraph(
                                "2. Optional Account & Cloud Metadata",
                                "If you sign in with Google, Pinkora PDF stores your basic profile (name, email, photo URL), subscription status, payment verification records, support tickets, and optional document metadata (titles, folders, bookmarks) in Firebase Firestore."
                            )
                            LegalParagraph(
                                "3. Zero-Permission Photo Access",
                                "Pinkora PDF uses the Android Photo Picker and Storage Access Framework so you explicitly select only the images or PDFs you want to import."
                            )
                            LegalParagraph(
                                "4. Account Deletion",
                                "You can permanently delete your cloud account and associated records anytime from the Profile screen."
                            )
                        } else {
                            LegalParagraph(
                                "1. Acceptance of Terms",
                                "By using Pinkora PDF, you agree to use its scanning, PDF editing, and security tools responsibly for lawful documents you own or are authorized to process."
                            )
                            LegalParagraph(
                                "2. Subscriptions & Manual UPI Verification",
                                "Premium plans unlock unlimited pages, multi-language OCR, PDF locking/unlocking, annotations, signatures, and filters. Manual UPI payments are verified via submitted UTR/transaction IDs before Premium activation."
                            )
                            LegalParagraph(
                                "3. Passwords & Encryption",
                                "When locking a PDF with a password, keep your password safe. Pinkora PDF does not store your PDF encryption passwords."
                            )
                            LegalParagraph(
                                "4. Contact Support",
                                "For billing assistance or bug reports, use Settings → Feedback & Support inside the app."
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalParagraph(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(2.dp))
    }
}
