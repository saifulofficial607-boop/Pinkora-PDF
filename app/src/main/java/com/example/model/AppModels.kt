package com.example.model

import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class ThemePreference(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System Default")
}

enum class AppLanguage(val code: String, val label: String, val nativeLabel: String) {
    ENGLISH("en", "English", "English"),
    BENGALI("bn", "Bengali", "বাংলা"),
    HINDI("hi", "Hindi", "हिन्दी")
}

enum class OcrLanguage(val code: String, val label: String) {
    ENGLISH("en", "English (Latin)"),
    HINDI("hi", "Hindi (Devanagari)"),
    BENGALI("bn", "Bengali (Mixed / Latin Fallback)")
}

enum class PageSizeOption(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    ORIGINAL("Original Ratio", 0, 0)
}

enum class PageOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class ImageFitMode(val label: String) {
    FIT_TO_PAGE("Fit to Page"),
    PRESERVE_ASPECT("Preserve Aspect"),
    FILL_WITH_MARGINS("Centered with Margins")
}

enum class PdfQuality(val label: String, val jpegQuality: Int, val maxDimensionPx: Int) {
    HIGH("High Quality", 92, 2400),
    BALANCED("Balanced", 80, 1750),
    COMPACT("Compact Size", 64, 1200)
}

enum class ResizePreset(val label: String, val maxEdgePx: Int) {
    ORIGINAL("Original", 0),
    HD_2000("HD (2000px)", 2000),
    STANDARD_1400("Medium (1400px)", 1400),
    COMPACT_900("Small (900px)", 900)
}

enum class ScanFilter(val label: String, val isPremiumOnly: Boolean = false) {
    ORIGINAL_COLOR("Original", false),
    MAGIC_COLOR("Magic Color", true),
    BLACK_AND_WHITE("B&W Doc", false),
    GRAYSCALE("Grayscale", false),
    LIGHTEN("Lighten", false),
    REMOVE_SHADOW("No Shadow", true),
    SHARPEN_DENOISE("Sharpen", false)
}

enum class ScanMode(val label: String) {
    BATCH("Batch / Multi"),
    SINGLE("Single Page"),
    ID_CARD("ID Card (2-Sided)"),
    BOOK("Book Spread")
}

enum class SortOrder(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    NAME("Name (A-Z)"),
    SIZE("File Size")
}

data class NormalizedPoint(val x: Float, val y: Float)

data class CropQuad(
    val topLeft: NormalizedPoint = NormalizedPoint(0f, 0f),
    val topRight: NormalizedPoint = NormalizedPoint(1f, 0f),
    val bottomRight: NormalizedPoint = NormalizedPoint(1f, 1f),
    val bottomLeft: NormalizedPoint = NormalizedPoint(0f, 1f)
) {
    fun isFullImage(): Boolean {
        val eps = 0.01f
        return topLeft.x <= eps && topLeft.y <= eps &&
            topRight.x >= 1f - eps && topRight.y <= eps &&
            bottomRight.x >= 1f - eps && bottomRight.y >= 1f - eps &&
            bottomLeft.x <= eps && bottomLeft.y >= 1f - eps
    }

    companion object {
        fun full() = CropQuad()
    }
}

data class EditablePage(
    val id: String = UUID.randomUUID().toString(),
    val sourceUri: Uri,
    val localOriginalPath: String? = null,
    val rotationDegrees: Int = 0,
    val cropQuad: CropQuad = CropQuad.full(),
    val filter: ScanFilter = ScanFilter.ORIGINAL_COLOR,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val resizePreset: ResizePreset = ResizePreset.ORIGINAL,
    val fromCamera: Boolean = false,
    val previewRevision: Int = 0
)

data class PdfGenerationSettings(
    val fileName: String,
    val pageSize: PageSizeOption = PageSizeOption.A4,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val fitMode: ImageFitMode = ImageFitMode.FIT_TO_PAGE,
    val includeMargins: Boolean = true,
    val quality: PdfQuality = PdfQuality.BALANCED
)

data class UserSettings(
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val defaultPageSize: PageSizeOption = PageSizeOption.A4,
    val defaultQuality: PdfQuality = PdfQuality.BALANCED,
    val defaultFilePrefix: String = "Pinkora_Document",
    val defaultIncludeMargins: Boolean = true,
    val autoSaveToDevice: Boolean = true,
    val defaultFolderName: String = "All Documents",
    val scanAutoCapture: Boolean = false,
    val scanAutoCrop: Boolean = true,
    val scanDefaultFilter: ScanFilter = ScanFilter.ORIGINAL_COLOR,
    val scanDefaultFlash: Boolean = false,
    val scanShutterSound: Boolean = true,
    val ocrLanguage: OcrLanguage = OcrLanguage.ENGLISH,
    val cloudBackupEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val isGuestMode: Boolean = false
)

// --- Firestore Models ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val plan: String = "free",
    val premiumPlanId: String = "",
    val premiumUntil: Timestamp? = null,
    val dailyScanCount: Int = 0,
    val lastScanDate: String = "",
    val preferredLanguage: String = "en",
    val ocrLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isPremiumActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!plan.equals("premium", ignoreCase = true)) return false
        val expiry = premiumUntil?.toDate()?.time ?: return true
        return expiry > nowMillis
    }
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val docId: String = "",
    val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val originalPrice: Double = 0.0,
    val currency: String = "INR",
    val durationDays: Int = 30,
    val badge: String = "",
    val features: List<String> = emptyList(),
    val isActive: Boolean = true,
    val sortOrder: Int = 0
)

@Keep
@IgnoreExtraProperties
data class PaymentConfig(
    val upiId: String = "",
    val payeeName: String = "Pinkora PDF",
    val qrImageUrl: String = "",
    val paymentEnabled: Boolean = true,
    val instructions: String = "Scan QR or tap Pay with UPI App, complete payment, and submit your 12-digit UTR / Transaction ID."
)

@Keep
@IgnoreExtraProperties
data class RemoteFeatureConfig(
    val adsEnabled: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val minAppVersion: Int = 1,
    val freeMaxPagesPerDoc: Int = 5,
    val freeMaxScansPerDay: Int = 10,
    val freeMaxMergeFiles: Int = 2
)

@Keep
@IgnoreExtraProperties
data class RemoteAnnouncement(
    val enabled: Boolean = false,
    val title: String = "",
    val message: String = ""
)

@Keep
@IgnoreExtraProperties
data class PaymentRequestRecord(
    @DocumentId val docId: String = "",
    val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val planId: String = "",
    val planName: String = "",
    val amount: Double = 0.0,
    val currency: String = "INR",
    val utr: String = "",
    val payerName: String = "",
    val payerPhone: String = "",
    val screenshotPreviewBase64: String = "",
    val screenshotUrl: String = "",
    val status: String = "pending",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportMessageRecord(
    @DocumentId val docId: String = "",
    val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val category: String = "other",
    val subject: String = "",
    val message: String = "",
    val status: String = "open",
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDocMeta(
    @DocumentId val docId: String = "",
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val pageCount: Int = 0,
    val sizeBytes: Long = 0L,
    val folderName: String = "All Documents",
    val isFavorite: Boolean = false,
    val bookmarks: List<Int> = emptyList(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
