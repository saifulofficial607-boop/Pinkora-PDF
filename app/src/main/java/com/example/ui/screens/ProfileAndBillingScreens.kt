package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.PaymentConfig
import com.example.model.PaymentRequestRecord
import com.example.model.SubscriptionPlan
import com.example.ui.AuthSubscriptionUiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: AuthSubscriptionUiState,
    onBack: () -> Unit,
    onSignInGoogle: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onOpenPaymentHistory: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val user = state.currentUser
    val profile = state.userProfile
    val expiryStr = profile?.premiumUntil?.toDate()?.let {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(it)
    } ?: if (state.isPremium) "Lifetime / Active" else "N/A"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account & Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val photoUrl = profile?.photoUrl?.ifBlank { user?.photoUrl?.toString().orEmpty() }.orEmpty()
                        if (photoUrl.isNotBlank()) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.displayName?.ifBlank { user?.displayName ?: "Guest User" }
                                    ?: user?.displayName ?: "Guest User",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = profile?.email?.ifBlank { user?.email ?: "Local guest mode" }
                                    ?: user?.email ?: "Local guest mode",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = if (state.isPremium) Color(0xFF1FA971).copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (state.isPremium) "PRO • Expires: $expiryStr" else "FREE PLAN",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (state.isPremium) Color(0xFF1FA971) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (user == null) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Sign in with Google",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "You are browsing as a Guest. Sign in to unlock cloud metadata sync, manage subscriptions, and purchase Premium.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = onSignInGoogle,
                                enabled = !state.isSigningIn,
                                modifier = Modifier.fillMaxWidth().testTag("profile_google_signin")
                            ) {
                                Text(if (state.isSigningIn) "Signing in…" else "Continue with Google")
                            }
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenUpgrade,
                            modifier = Modifier.fillMaxWidth().testTag("profile_upgrade_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (state.isPremium) "Manage Subscription & Plans" else "Upgrade to Pinkora Premium")
                        }

                        OutlinedButton(
                            onClick = onOpenPaymentHistory,
                            enabled = user != null,
                            modifier = Modifier.fillMaxWidth().testTag("profile_payment_history"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Payment History (${state.paymentHistory.size})")
                        }

                        OutlinedButton(
                            onClick = onSyncCloudNow,
                            enabled = user != null && !state.isSyncingCloud,
                            modifier = Modifier.fillMaxWidth().testTag("profile_cloud_sync"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (state.isSyncingCloud) "Syncing…"
                                else "Cloud Backup Sync (${state.cloudDocs.size} synced)"
                            )
                        }
                    }
                }
            }

            if (user != null) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { showLogoutConfirm = true },
                                modifier = Modifier.fillMaxWidth().testTag("profile_logout_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Log Out")
                            }
                            TextButton(
                                onClick = { showDeleteConfirm = true },
                                enabled = !state.isDeletingAccount,
                                modifier = Modifier.fillMaxWidth().testTag("profile_delete_account")
                            ) {
                                Icon(
                                    Icons.Filled.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (state.isDeletingAccount) "Deleting Account…" else "Delete Account",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log out?") },
            text = { Text("Your local PDFs on this device will stay safe.") },
            confirmButton = {
                Button(onClick = { showLogoutConfirm = false; onSignOut() }) { Text("Log Out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = {
                Text("This removes your cloud profile, synced metadata, and account login. Local PDFs on device remain untouched.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { showDeleteConfirm = false; onDeleteAccount() }
                ) { Text("Delete Forever") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpgradeScreen(
    state: AuthSubscriptionUiState,
    onBack: () -> Unit,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    onSignInGoogle: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pinkora Premium") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("upgrade_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state.isPremium) "You have Pinkora Premium!" else "Unlock the Full PDF Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Unlimited pages, multi-language OCR, PDF encryption, digital signatures, watermarks, Magic Color & Shadow Removal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            if (state.currentUser == null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Sign in first to purchase & activate Premium on your account.", fontWeight = FontWeight.SemiBold)
                            Button(onClick = onSignInGoogle, modifier = Modifier.fillMaxWidth()) {
                                Text("Continue with Google")
                            }
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Free vs Premium", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ComparisonRow("Pages per PDF", "Up to ${state.featureConfig.freeMaxPagesPerDoc}", "Unlimited")
                        ComparisonRow("Daily Scans", "${state.featureConfig.freeMaxScansPerDay}/day", "Unlimited")
                        ComparisonRow("Merge Files", "Up to ${state.featureConfig.freeMaxMergeFiles}", "Unlimited")
                        ComparisonRow("OCR & Searchable PDF", "Locked", "Included")
                        ComparisonRow("Sign, Watermark, Lock/Unlock", "Locked", "Included")
                        ComparisonRow("Magic Color & Shadow Removal", "Locked", "Included")
                        ComparisonRow("Cloud Metadata Sync", "Locked", "Included")
                    }
                }
            }

            items(state.plans, key = { it.docId.ifBlank { it.id } }) { plan ->
                PlanCard(
                    plan = plan,
                    onChoose = { onSelectPlan(plan) }
                )
            }
        }
    }
}

@Composable
private fun ComparisonRow(label: String, freeVal: String, proVal: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
        Text(freeVal, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(proVal, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@Composable
private fun PlanCard(
    plan: SubscriptionPlan,
    onChoose: () -> Unit
) {
    val isHighlighted = plan.badge.isNotBlank()
    Card(
        shape = RoundedCornerShape(20.dp),
        border = if (isHighlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onChoose)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (plan.badge.isNotBlank()) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50)) {
                        Text(
                            plan.badge,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${plan.currency} ${plan.price.toInt()}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (plan.originalPrice > plan.price) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${plan.currency} ${plan.originalPrice.toInt()}",
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = TextDecoration.LineThrough,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            plan.features.forEach { feat ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF1FA971),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(feat, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onChoose,
                modifier = Modifier.fillMaxWidth().testTag("choose_plan_${plan.id}"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Select ${plan.name}")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    plan: SubscriptionPlan,
    paymentConfig: PaymentConfig,
    isSubmitting: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSubmitPayment: (utr: String, payerName: String, payerPhone: String, screenshotUri: Uri?) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var utr by remember { mutableStateOf("") }
    var payerName by remember { mutableStateOf("") }
    var payerPhone by remember { mutableStateOf("") }
    var screenshotUri by remember { mutableStateOf<Uri?>(null) }

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) screenshotUri = uri }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("UPI Checkout") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${plan.durationDays} days validity", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "${plan.currency} ${plan.price.toInt()}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (!paymentConfig.paymentEnabled) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            "Manual UPI payments are temporarily paused by admin. Please try again shortly.",
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            } else {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Pay via QR Code or UPI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (paymentConfig.qrImageUrl.isNotBlank()) {
                                AsyncImage(
                                    model = paymentConfig.qrImageUrl,
                                    contentDescription = "UPI Payment QR Code",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(210.dp).clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(160.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = "UPI QR", modifier = Modifier.size(96.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(
                                    if (paymentConfig.upiId.isBlank()) "Admin UPI ID not configured yet in Web Admin Panel." else "Use UPI ID below or tap Pay with UPI App",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (paymentConfig.upiId.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("UPI ID (${paymentConfig.payeeName})", style = MaterialTheme.typography.labelSmall)
                                            Text(paymentConfig.upiId, fontWeight = FontWeight.Bold)
                                        }
                                        IconButton(onClick = {
                                            clipboard.setText(AnnotatedString(paymentConfig.upiId))
                                        }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UPI ID")
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val uri = Uri.parse(
                                            "upi://pay?pa=${Uri.encode(paymentConfig.upiId)}&pn=${Uri.encode(paymentConfig.payeeName)}&am=${plan.price}&cu=${plan.currency}&tn=${Uri.encode("Pinkora ${plan.name}")}"
                                        )
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("pay_with_upi_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Pay with UPI App")
                                }
                            }

                            Text(
                                paymentConfig.instructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Submit Payment Proof", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = utr,
                                onValueChange = { utr = it },
                                label = { Text("UPI Transaction ID / UTR *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("checkout_utr_input")
                            )
                            OutlinedTextField(
                                value = payerName,
                                onValueChange = { payerName = it },
                                label = { Text("Your Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = payerPhone,
                                onValueChange = { payerPhone = it },
                                label = { Text("Phone / WhatsApp (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedButton(
                                onClick = {
                                    screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (screenshotUri != null) "Screenshot Attached ✓ (Change)" else "Attach Payment Screenshot (Optional)")
                            }

                            if (!errorMessage.isNullOrBlank()) {
                                Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Button(
                                onClick = { onSubmitPayment(utr, payerName, payerPhone, screenshotUri) },
                                enabled = !isSubmitting && utr.trim().length >= 6,
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_payment_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("Submit Payment Request")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentHistoryScreen(
    records: List<PaymentRequestRecord>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payment History") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (records.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No payment submissions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(records, key = { it.docId.ifBlank { it.id } }) { rec ->
                    val statusColor = when (rec.status.lowercase()) {
                        "approved" -> Color(0xFF1FA971)
                        "rejected" -> Color(0xFFD9364F)
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val dateStr = rec.createdAt?.toDate()?.let {
                        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(it)
                    } ?: "Just now"

                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(rec.planName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
                                    Text(
                                        rec.status.uppercase(Locale.US),
                                        color = statusColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text("Amount: ${rec.currency} ${rec.amount.toInt()} • UTR: ${rec.utr}", style = MaterialTheme.typography.bodyMedium)
                            Text("Submitted: $dateStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (rec.adminNote.isNotBlank()) {
                                Text("Note: ${rec.adminNote}", style = MaterialTheme.typography.bodySmall, color = statusColor)
                            }
                        }
                    }
                }
            }
        }
    }
}
