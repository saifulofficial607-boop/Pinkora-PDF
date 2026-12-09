package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object OnboardingRoute

@Serializable
data object LoginRoute

@Serializable
data object HomeRoute

@Serializable
data object MyFilesRoute

@Serializable
data object ToolsRoute

@Serializable
data object SettingsRoute

@Serializable
data object ProfileRoute

@Serializable
data object UpgradeRoute

@Serializable
data class CheckoutRoute(val planId: String)

@Serializable
data object PaymentHistoryRoute

@Serializable
data object RecycleBinRoute

@Serializable
data object QrScannerRoute

@Serializable
data class AnnotatePdfRoute(val docId: Long)

@Serializable
data object ComparePdfRoute

@Serializable
data object SupportFeedbackRoute

@Serializable
data class PrivacyTermsRoute(val docType: String)

@Serializable
data class ScannerRoute(val appendToSession: Boolean = false)

@Serializable
data object DocumentEditorRoute

@Serializable
data class PdfViewerRoute(val docId: Long)

@Serializable
data class FileDetailsRoute(val docId: Long)

@Serializable
data class CreationSuccessRoute(val docId: Long)

@Serializable
data class PdfToolWorkspaceRoute(val toolId: String)
