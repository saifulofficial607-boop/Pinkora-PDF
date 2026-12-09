package com.example.data

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.example.model.CloudDocMeta
import com.example.model.PaymentConfig
import com.example.model.PaymentRequestRecord
import com.example.model.RemoteAnnouncement
import com.example.model.RemoteFeatureConfig
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Failure(val message: String) : GoogleSignInOutcome
}

class FirebaseRepository(private val context: Context) {

    val auth: FirebaseAuth by lazy { Firebase.auth }

    val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }

    private val credentialManager by lazy { CredentialManager.create(context) }

    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signInWithGoogle(activityContext: Context): GoogleSignInOutcome {
        val webClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
        if (webClientId.isNullOrBlank()) {
            return GoogleSignInOutcome.Failure("Google Sign-In is not configured (missing default_web_client_id).")
        }
        return try {
            val googleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authRes: AuthResult = auth.signInWithCredential(firebaseCred).await()
                val user = authRes.user ?: return GoogleSignInOutcome.Failure("Sign-in succeeded without user record.")
                ensureUserProfileExists(user)
                GoogleSignInOutcome.Success(user)
            } else {
                GoogleSignInOutcome.Failure("Unsupported credential returned by Google Sign-In.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Google Sign-In failed: ${e.message}", e)
            GoogleSignInOutcome.Failure(e.errorMessage?.toString() ?: "Google Sign-In could not be completed.")
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected sign-in error", t)
            GoogleSignInOutcome.Failure(t.message ?: "Sign-in failed.")
        }
    }

    suspend fun trySilentGoogleSignIn(activityContext: Context): FirebaseUser? {
        if (auth.currentUser != null) return auth.currentUser
        val webClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return null
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authRes = auth.signInWithCredential(firebaseCred).await()
                authRes.user?.also { ensureUserProfileExists(it) }
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun signOut() = withContext(NonCancellable) {
        auth.signOut()
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    suspend fun deleteAccountAndData(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("No active signed-in user.")
        val uid = user.uid
        // Delete user's cloud_docs subcollection first
        val docsSnap = db.collection("users").document(uid).collection("cloud_docs").get().await()
        if (!docsSnap.isEmpty) {
            val batch = db.batch()
            docsSnap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        // Delete user document
        db.collection("users").document(uid).delete().await()
        // Delete Auth user
        try {
            user.delete().await()
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            throw IllegalStateException("For security, please sign out and sign in again before deleting your account.")
        }
        withContext(NonCancellable) {
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
        }
    }

    suspend fun ensureUserProfileExists(user: FirebaseUser) {
        val ref = db.collection("users").document(user.uid)
        runCatching {
            val snap = ref.get().await()
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (!snap.exists()) {
                val data = hashMapOf(
                    "uid" to user.uid,
                    "email" to (user.email ?: ""),
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Pinkora User"),
                    "photoUrl" to (user.photoUrl?.toString() ?: ""),
                    "plan" to "free",
                    "premiumPlanId" to "",
                    "dailyScanCount" to 0,
                    "lastScanDate" to today,
                    "preferredLanguage" to "en",
                    "ocrLanguage" to "en",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(data).await()
            } else {
                ref.set(
                    mapOf(
                        "email" to (user.email ?: snap.getString("email").orEmpty()),
                        "displayName" to (user.displayName ?: snap.getString("displayName").orEmpty()),
                        "photoUrl" to (user.photoUrl?.toString() ?: snap.getString("photoUrl").orEmpty()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }
        }.onFailure {
            handleFirestoreError(it, "ensureUserProfileExists")
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = db.collection("users").document(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, "observeUserProfile")
                    return@addSnapshotListener
                }
                val profile = snap?.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(profile)
            }
        awaitClose { reg.remove() }
    }

    fun observePlans(): Flow<List<SubscriptionPlan>> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(defaultPlansFallback())
            close()
            return@callbackFlow
        }
        val reg = db.collection("plans")
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, "observePlans")
                    trySend(defaultPlansFallback())
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(SubscriptionPlan::class.java) }
                    ?.filter { it.isActive }
                    .orEmpty()
                trySend(if (list.isNotEmpty()) list else defaultPlansFallback())
            }
        awaitClose { reg.remove() }
    }

    fun observePaymentConfig(): Flow<PaymentConfig> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(PaymentConfig())
            close()
            return@callbackFlow
        }
        val reg = db.collection("app_config").document("payment")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, "observePaymentConfig")
                    return@addSnapshotListener
                }
                val cfg = snap?.toObject(PaymentConfig::class.java) ?: PaymentConfig()
                trySend(cfg)
            }
        awaitClose { reg.remove() }
    }

    fun observeFeatureConfig(): Flow<RemoteFeatureConfig> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(RemoteFeatureConfig())
            close()
            return@callbackFlow
        }
        val reg = db.collection("app_config").document("features")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, "observeFeatureConfig")
                    return@addSnapshotListener
                }
                val cfg = snap?.toObject(RemoteFeatureConfig::class.java) ?: RemoteFeatureConfig()
                trySend(cfg)
            }
        awaitClose { reg.remove() }
    }

    fun observeAnnouncement(): Flow<RemoteAnnouncement?> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = db.collection("app_config").document("announcements")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, "observeAnnouncement")
                    return@addSnapshotListener
                }
                val ann = snap?.toObject(RemoteAnnouncement::class.java)
                trySend(if (ann != null && ann.enabled && ann.message.isNotBlank()) ann else null)
            }
        awaitClose { reg.remove() }
    }

    fun observePaymentHistory(uid: String): Flow<List<PaymentRequestRecord>> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("payment_requests")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, "observePaymentHistory")
                    return@addSnapshotListener
                }
                val records = snap?.documents
                    ?.mapNotNull {
                        it.toObject(
                            PaymentRequestRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(records)
            }
        awaitClose { reg.remove() }
    }

    fun observeCloudDocs(uid: String): Flow<List<CloudDocMeta>> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("users").document(uid).collection("cloud_docs")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, "observeCloudDocs")
                    return@addSnapshotListener
                }
                val docs = snap?.documents
                    ?.mapNotNull {
                        it.toObject(
                            CloudDocMeta::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    ?.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(docs)
            }
        awaitClose { reg.remove() }
    }

    suspend fun syncDocumentMetadataToCloud(doc: PdfDocumentEntity): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Sign in required for cloud sync.")
        val docKey = "doc_${doc.id}_${doc.displayName.hashCode()}"
        val data = hashMapOf(
            "id" to docKey,
            "userId" to user.uid,
            "title" to doc.displayName.take(200),
            "pageCount" to doc.pageCount,
            "sizeBytes" to doc.fileSizeBytes,
            "folderName" to doc.folderName,
            "isFavorite" to doc.isFavorite,
            "bookmarks" to doc.bookmarkPages(),
            "notes" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("users").document(user.uid)
            .collection("cloud_docs").document(docKey)
            .set(data, SetOptions.merge())
            .await()
    }

    suspend fun incrementDailyScanCount(currentProfile: UserProfile?): Result<Unit> = runCatching {
        val user = auth.currentUser ?: return@runCatching
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val nextCount = if (currentProfile?.lastScanDate == today) {
            (currentProfile.dailyScanCount + 1).coerceAtMost(10000)
        } else 1
        db.collection("users").document(user.uid)
            .update(
                mapOf(
                    "dailyScanCount" to nextCount,
                    "lastScanDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    suspend fun submitManualPaymentRequest(
        plan: SubscriptionPlan,
        utr: String,
        payerName: String,
        payerPhone: String,
        screenshotPreviewBase64: String
    ): Result<String> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Please sign in with Google to submit a payment.")
        val normalizedUtr = utr.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_-]"), "")
        require(normalizedUtr.length in 6..64) {
            "Enter a valid UTR / Transaction ID (6 to 64 letters/digits)."
        }
        require(plan.price > 0.0) { "Selected plan cannot be submitted without a valid amount." }

        val reqId = "pay_${UUID.randomUUID().toString().take(12)}"
        val batch = db.batch()
        val utrRef = db.collection("used_utrs").document(normalizedUtr)
        val reqRef = db.collection("payment_requests").document(reqId)

        batch.set(
            utrRef,
            mapOf(
                "userId" to user.uid,
                "requestId" to reqId,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            reqRef,
            mapOf(
                "id" to reqId,
                "userId" to user.uid,
                "userEmail" to (user.email ?: ""),
                "userName" to (user.displayName ?: payerName.ifBlank { "Pinkora User" }),
                "planId" to plan.id.ifBlank { plan.docId },
                "planName" to plan.name,
                "amount" to plan.price,
                "currency" to plan.currency,
                "utr" to normalizedUtr,
                "payerName" to payerName.trim().take(120),
                "payerPhone" to payerPhone.trim().take(32),
                "screenshotPreviewBase64" to screenshotPreviewBase64.take(190_000),
                "screenshotUrl" to "",
                "status" to "pending",
                "adminNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        try {
            batch.commit().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw IllegalStateException("This UTR / Transaction ID has already been submitted or cannot be verified.")
            }
            throw e
        }
        reqId
    }

    suspend fun submitSupportMessage(
        category: String,
        subject: String,
        message: String
    ): Result<String> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Please sign in with Google to send feedback.")
        val cleanSub = subject.trim().take(160)
        val cleanMsg = message.trim().take(4000)
        require(cleanSub.length >= 2) { "Enter a short subject." }
        require(cleanMsg.length >= 4) { "Please describe your feedback or issue." }

        val msgId = "msg_${UUID.randomUUID().toString().take(12)}"
        db.collection("support_messages").document(msgId)
            .set(
                mapOf(
                    "id" to msgId,
                    "userId" to user.uid,
                    "userEmail" to (user.email ?: ""),
                    "userName" to (user.displayName ?: "Pinkora User"),
                    "category" to category,
                    "subject" to cleanSub,
                    "message" to cleanMsg,
                    "status" to "open",
                    "adminReply" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        msgId
    }

    fun handleFirestoreError(error: Throwable, operation: String) {
        if (error is FirebaseFirestoreException) {
            when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    Log.w(TAG, "Permission denied in $operation: ${error.message}")
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    Log.w(TAG, "Firestore temporarily unavailable in $operation: ${error.message}")
                else ->
                    Log.e(TAG, "Firestore error [$operation] code=${error.code}", error)
            }
        } else {
            Log.e(TAG, "Non-Firestore error in $operation", error)
        }
    }

    companion object {
        private const val TAG = "FirebaseRepository"

        fun defaultPlansFallback(): List<SubscriptionPlan> = listOf(
            SubscriptionPlan(
                docId = "monthly",
                id = "monthly",
                name = "Monthly Pro",
                price = 99.0,
                originalPrice = 199.0,
                currency = "INR",
                durationDays = 30,
                badge = "",
                features = listOf(
                    "Unlimited scans & PDF pages",
                    "Multi-language OCR & searchable PDFs",
                    "E-Signatures, Watermarks & Annotations",
                    "Lock/Unlock PDFs & Batch Merge",
                    "Ad-free experience & Cloud metadata sync"
                ),
                isActive = true,
                sortOrder = 1
            ),
            SubscriptionPlan(
                docId = "yearly",
                id = "yearly",
                name = "Yearly Pro",
                price = 499.0,
                originalPrice = 1188.0,
                currency = "INR",
                durationDays = 365,
                badge = "Most Popular",
                features = listOf(
                    "Save 58% vs Monthly",
                    "All Premium PDF & Scanner tools unlocked",
                    "Priority OCR, PDF-to-Text & PDF-to-Images",
                    "Cloud metadata & bookmark sync"
                ),
                isActive = true,
                sortOrder = 2
            ),
            SubscriptionPlan(
                docId = "lifetime",
                id = "lifetime",
                name = "Lifetime Pass",
                price = 999.0,
                originalPrice = 2499.0,
                currency = "INR",
                durationDays = 36500,
                badge = "Best Value",
                features = listOf(
                    "One-time payment, lifetime access",
                    "Every current & upcoming Pinkora PDF Pro tool",
                    "Zero recurring fees ever"
                ),
                isActive = true,
                sortOrder = 3
            )
        )
    }
}
