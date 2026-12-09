package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.ads.AdManager
import com.example.data.FirebaseRepository
import com.example.data.GoogleSignInOutcome
import com.example.data.PdfDocumentEntity
import com.example.data.SettingsRepository
import com.example.engine.ImageProcessor
import com.example.model.CloudDocMeta
import com.example.model.PaymentConfig
import com.example.model.PaymentRequestRecord
import com.example.model.RemoteAnnouncement
import com.example.model.RemoteFeatureConfig
import com.example.model.SubscriptionPlan
import com.example.model.UserProfile
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AuthSubscriptionUiState(
    val currentUser: FirebaseUser? = null,
    val userProfile: UserProfile? = null,
    val isGuestMode: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val isSigningIn: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val isPremium: Boolean = false,
    val plans: List<SubscriptionPlan> = FirebaseRepository.defaultPlansFallback(),
    val paymentConfig: PaymentConfig = PaymentConfig(),
    val featureConfig: RemoteFeatureConfig = RemoteFeatureConfig(),
    val announcement: RemoteAnnouncement? = null,
    val paymentHistory: List<PaymentRequestRecord> = emptyList(),
    val cloudDocs: List<CloudDocMeta> = emptyList(),
    val isSubmittingPayment: Boolean = false,
    val isSubmittingSupport: Boolean = false,
    val isSyncingCloud: Boolean = false,
    val authBannerMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AuthSubscriptionViewModel(
    private val appContext: Context,
    private val firebaseRepo: FirebaseRepository,
    private val settingsRepo: SettingsRepository,
    private val adManager: AdManager
) : ViewModel() {

    private val currentUserFlow = firebaseRepo.authStateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, firebaseRepo.auth.currentUser)

    private val profileFlow = currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(null) else firebaseRepo.observeUserProfile(user.uid)
    }

    private val plansFlow = currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(FirebaseRepository.defaultPlansFallback())
        else firebaseRepo.observePlans()
    }

    private val paymentConfigFlow = currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(PaymentConfig()) else firebaseRepo.observePaymentConfig()
    }

    private val featureConfigFlow = currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(RemoteFeatureConfig()) else firebaseRepo.observeFeatureConfig()
    }

    private val announcementFlow = currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(null) else firebaseRepo.observeAnnouncement()
    }

    private val paymentHistoryFlow = currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(emptyList()) else firebaseRepo.observePaymentHistory(user.uid)
    }

    private val cloudDocsFlow = currentUserFlow.flatMapLatest { user ->
        if (user == null) flowOf(emptyList()) else firebaseRepo.observeCloudDocs(user.uid)
    }

    private val _busyState = MutableStateFlow(BusyFlags())

    private data class BusyFlags(
        val isSigningIn: Boolean = false,
        val isDeletingAccount: Boolean = false,
        val isSubmittingPayment: Boolean = false,
        val isSubmittingSupport: Boolean = false,
        val isSyncingCloud: Boolean = false,
        val authBannerMessage: String? = null
    )

    private val remotePartA = combine(
        currentUserFlow,
        profileFlow,
        settingsRepo.settingsFlow,
        plansFlow,
        paymentConfigFlow
    ) { user, profile, settings, plans, payCfg ->
        RemoteBundleA(user, profile, settings.isGuestMode, settings.onboardingCompleted, plans, payCfg)
    }

    private val remotePartB = combine(
        featureConfigFlow,
        announcementFlow,
        paymentHistoryFlow,
        cloudDocsFlow,
        _busyState
    ) { featCfg, ann, history, cDocs, busy ->
        RemoteBundleB(featCfg, ann, history, cDocs, busy)
    }

    val uiState: StateFlow<AuthSubscriptionUiState> = combine(remotePartA, remotePartB) { a, b ->
        val isPrem = a.profile?.isPremiumActive() == true
        adManager.updatePolicy(
            adsEnabled = b.featureConfig.adsEnabled,
            isPremium = isPrem
        )
        AuthSubscriptionUiState(
            currentUser = a.user,
            userProfile = a.profile,
            isGuestMode = a.isGuest && a.user == null,
            onboardingCompleted = a.onboardingCompleted,
            isSigningIn = b.busy.isSigningIn,
            isDeletingAccount = b.busy.isDeletingAccount,
            isPremium = isPrem,
            plans = a.plans,
            paymentConfig = a.paymentConfig,
            featureConfig = b.featureConfig,
            announcement = b.announcement,
            paymentHistory = b.paymentHistory,
            cloudDocs = b.cloudDocs,
            isSubmittingPayment = b.busy.isSubmittingPayment,
            isSubmittingSupport = b.busy.isSubmittingSupport,
            isSyncingCloud = b.busy.isSyncingCloud,
            authBannerMessage = b.busy.authBannerMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthSubscriptionUiState())

    private data class RemoteBundleA(
        val user: FirebaseUser?,
        val profile: UserProfile?,
        val isGuest: Boolean,
        val onboardingCompleted: Boolean,
        val plans: List<SubscriptionPlan>,
        val paymentConfig: PaymentConfig
    )

    private data class RemoteBundleB(
        val featureConfig: RemoteFeatureConfig,
        val announcement: RemoteAnnouncement?,
        val paymentHistory: List<PaymentRequestRecord>,
        val cloudDocs: List<CloudDocMeta>,
        val busy: BusyFlags
    )

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearBanner() {
        _busyState.update { it.copy(authBannerMessage = null) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingCompleted(true) }
    }

    fun enterGuestMode() {
        viewModelScope.launch {
            settingsRepo.setOnboardingCompleted(true)
            settingsRepo.setGuestMode(true)
        }
    }

    fun trySilentSignIn(activityContext: Context) {
        viewModelScope.launch {
            val signedIn = firebaseRepo.trySilentGoogleSignIn(activityContext)
            if (signedIn != null) {
                settingsRepo.setGuestMode(false)
            }
        }
    }

    fun signInWithGoogle(activityContext: Context, onSignedIn: (() -> Unit)? = null) {
        viewModelScope.launch {
            _busyState.update { it.copy(isSigningIn = true, authBannerMessage = null) }
            when (val res = firebaseRepo.signInWithGoogle(activityContext)) {
                is GoogleSignInOutcome.Success -> {
                    settingsRepo.setGuestMode(false)
                    settingsRepo.setOnboardingCompleted(true)
                    _busyState.update { it.copy(isSigningIn = false) }
                    _toastMessage.value = "Welcome, ${res.user.displayName ?: "Pinkora User"}!"
                    onSignedIn?.invoke()
                }
                GoogleSignInOutcome.Cancelled -> {
                    _busyState.update { it.copy(isSigningIn = false) }
                }
                is GoogleSignInOutcome.Failure -> {
                    _busyState.update { it.copy(isSigningIn = false, authBannerMessage = res.message) }
                }
            }
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            firebaseRepo.signOut()
            settingsRepo.setGuestMode(false)
            _toastMessage.value = "Signed out."
            onSignedOut()
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _busyState.update { it.copy(isDeletingAccount = true, authBannerMessage = null) }
            firebaseRepo.deleteAccountAndData()
                .onSuccess {
                    settingsRepo.setGuestMode(false)
                    _busyState.update { it.copy(isDeletingAccount = false) }
                    _toastMessage.value = "Account and cloud data deleted."
                    onDeleted()
                }
                .onFailure { err ->
                    _busyState.update {
                        it.copy(
                            isDeletingAccount = false,
                            authBannerMessage = err.message ?: "Failed to delete account."
                        )
                    }
                }
        }
    }

    fun submitManualPayment(
        plan: SubscriptionPlan,
        utr: String,
        payerName: String,
        payerPhone: String,
        screenshotUri: Uri?,
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            _busyState.update { it.copy(isSubmittingPayment = true, authBannerMessage = null) }
            val previewB64 = if (screenshotUri != null) {
                encodeCompressedThumbnailBase64(screenshotUri)
            } else ""

            firebaseRepo.submitManualPaymentRequest(
                plan = plan,
                utr = utr,
                payerName = payerName,
                payerPhone = payerPhone,
                screenshotPreviewBase64 = previewB64
            ).onSuccess {
                _busyState.update { it.copy(isSubmittingPayment = false) }
                _toastMessage.value = "Payment submitted! Admin will verify your UTR shortly."
                onSubmitted()
            }.onFailure { err ->
                _busyState.update {
                    it.copy(
                        isSubmittingPayment = false,
                        authBannerMessage = err.message ?: "Could not submit payment request."
                    )
                }
            }
        }
    }

    fun submitSupportFeedback(
        category: String,
        subject: String,
        message: String,
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            _busyState.update { it.copy(isSubmittingSupport = true, authBannerMessage = null) }
            firebaseRepo.submitSupportMessage(category, subject, message)
                .onSuccess {
                    _busyState.update { it.copy(isSubmittingSupport = false) }
                    _toastMessage.value = "Thank you! Message sent to support."
                    onSubmitted()
                }
                .onFailure { err ->
                    _busyState.update {
                        it.copy(
                            isSubmittingSupport = false,
                            authBannerMessage = err.message ?: "Could not submit feedback."
                        )
                    }
                }
        }
    }

    fun syncDocumentsToCloud(docs: List<PdfDocumentEntity>) {
        viewModelScope.launch {
            if (!uiState.value.isPremium) {
                _toastMessage.value = "Cloud Backup & Sync requires Pinkora Premium."
                return@launch
            }
            _busyState.update { it.copy(isSyncingCloud = true) }
            var synced = 0
            docs.forEach { doc ->
                if (firebaseRepo.syncDocumentMetadataToCloud(doc).isSuccess) synced++
            }
            _busyState.update { it.copy(isSyncingCloud = false) }
            _toastMessage.value = "Synced $synced document records to cloud."
        }
    }

    fun refreshProfileNotice() {
        _toastMessage.value = if (uiState.value.isPremium) {
            "Premium plan active and verified."
        } else {
            "Subscription status synced from server."
        }
    }

    suspend fun canScanOneMorePage(): Pair<Boolean, String?> {
        val state = uiState.value
        if (state.isPremium) return true to null
        val limit = state.featureConfig.freeMaxScansPerDay
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val cloudCount = if (state.userProfile?.lastScanDate == today) state.userProfile.dailyScanCount else 0
        val localCount = settingsRepo.getTodayScanCount()
        val effectiveCount = maxOf(cloudCount, localCount)
        return if (effectiveCount >= limit) {
            false to "Daily Free scan limit ($limit/day) reached. Upgrade to Premium for unlimited scanning."
        } else true to null
    }

    fun recordSuccessfulScan() {
        viewModelScope.launch {
            settingsRepo.incrementTodayScanCount()
            firebaseRepo.incrementDailyScanCount(uiState.value.userProfile)
        }
    }

    private suspend fun encodeCompressedThumbnailBase64(uri: Uri): String = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = ImageProcessor.decodeSampledBitmapFromUri(appContext, uri, maxDim = 640)
                ?: return@runCatching ""
            val resized = ImageProcessor.resizeBitmap(bmp, 600)
            if (resized !== bmp) bmp.recycle()
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 70, baos)
            resized.recycle()
            "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrDefault("")
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthSubscriptionViewModel(
                appContext = context.applicationContext,
                firebaseRepo = container.firebaseRepository,
                settingsRepo = container.settingsRepository,
                adManager = container.adManager
            ) as T
        }
    }
}
