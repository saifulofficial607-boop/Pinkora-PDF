package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.PinkoraApplication
import com.example.ads.PinkoraBannerAd
import com.example.data.PdfDocumentEntity
import com.example.ui.components.CreatePdfSourceBottomSheet
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.RenamePdfDialog
import com.example.ui.components.StaleDocumentDialog
import com.example.ui.navigation.AnnotatePdfRoute
import com.example.ui.navigation.CheckoutRoute
import com.example.ui.navigation.ComparePdfRoute
import com.example.ui.navigation.CreationSuccessRoute
import com.example.ui.navigation.DocumentEditorRoute
import com.example.ui.navigation.FileDetailsRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.LoginRoute
import com.example.ui.navigation.MyFilesRoute
import com.example.ui.navigation.OnboardingRoute
import com.example.ui.navigation.PaymentHistoryRoute
import com.example.ui.navigation.PdfToolWorkspaceRoute
import com.example.ui.navigation.PdfViewerRoute
import com.example.ui.navigation.PrivacyTermsRoute
import com.example.ui.navigation.ProfileRoute
import com.example.ui.navigation.QrScannerRoute
import com.example.ui.navigation.RecycleBinRoute
import com.example.ui.navigation.ScannerRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.SplashRoute
import com.example.ui.navigation.SupportFeedbackRoute
import com.example.ui.navigation.ToolsRoute
import com.example.ui.navigation.UpgradeRoute
import com.example.ui.screens.AnnotatePdfScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.ComparePdfScreen
import com.example.ui.screens.CreationSuccessScreen
import com.example.ui.screens.DocumentEditorScreen
import com.example.ui.screens.FileDetailsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MyFilesScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PaymentHistoryScreen
import com.example.ui.screens.PdfToolWorkspaceScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.PrivacyTermsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QrBarcodeScannerScreen
import com.example.ui.screens.RecycleBinScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SupportFeedbackScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.UpgradeScreen
import com.example.ui.theme.PinkoraTheme
import com.example.util.AppStringsCatalog
import com.example.util.LocalAppStrings
import kotlinx.coroutines.launch

private data class BottomNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val route: Any,
    val testTag: String
)

@Composable
fun PinkoraAppRoot(
    viewModel: PinkoraViewModel,
    authViewModel: AuthSubscriptionViewModel,
    incomingPdfUri: Uri?,
    onIncomingPdfHandled: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val appContainer = (context.applicationContext as PinkoraApplication).container
    val scope = rememberCoroutineScope()

    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val allDocs by viewModel.allDocuments.collectAsStateWithLifecycle()
    val trashedDocs by viewModel.trashedDocuments.collectAsStateWithLifecycle()
    val myFilesState by viewModel.myFilesUiState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val toolState by viewModel.toolState.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val authToast by authViewModel.toastMessage.collectAsStateWithLifecycle()

    val strings = remember(settings.appLanguage) { AppStringsCatalog.forLanguage(settings.appLanguage) }
    val showAds = authState.featureConfig.adsEnabled && !authState.isPremium

    val bottomTabs = remember(strings) {
        listOf(
            BottomNavTab(strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, HomeRoute, "nav_home"),
            BottomNavTab(strings.navMyFiles, Icons.Filled.Folder, Icons.Outlined.Folder, MyFilesRoute, "nav_my_files"),
            BottomNavTab(strings.navTools, Icons.Filled.Build, Icons.Outlined.Build, ToolsRoute, "nav_tools"),
            BottomNavTab(strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, SettingsRoute, "nav_settings")
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMsg) {
        toastMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }
    LaunchedEffect(authToast) {
        authToast?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            authViewModel.clearToast()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    val isMainTab = currentDest?.hasRoute<HomeRoute>() == true ||
        currentDest?.hasRoute<MyFilesRoute>() == true ||
        currentDest?.hasRoute<ToolsRoute>() == true ||
        currentDest?.hasRoute<SettingsRoute>() == true

    // Handle external "Open with Pinkora PDF" intent
    LaunchedEffect(incomingPdfUri) {
        if (incomingPdfUri != null) {
            authViewModel.enterGuestMode()
            viewModel.importExternalPdf(incomingPdfUri) { docId ->
                navController.navigate(HomeRoute) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
                navController.navigate(PdfViewerRoute(docId))
                onIncomingPdfHandled()
            }
        }
    }

    var showCreateSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var folderTarget by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var exportPendingDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var appendGalleryMode by remember { mutableStateOf(false) }
    var retakeIndex by remember { mutableStateOf<Int?>(null) }
    var dismissMaintenanceForSession by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 40)
    ) { uris ->
        if (uris.isNotEmpty()) {
            if (appendGalleryMode) {
                viewModel.appendImagesToSession(uris, fromCamera = false, autoDetectEdge = false)
            } else {
                viewModel.startNewSessionWithImages(uris, fromCamera = false)
            }
            if (currentDest?.hasRoute<DocumentEditorRoute>() != true) {
                navController.navigate(DocumentEditorRoute) { launchSingleTop = true }
            }
        }
        appendGalleryMode = false
    }

    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importExternalPdf(it) }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val doc = exportPendingDoc
        exportPendingDoc = null
        if (destUri != null && doc != null) {
            viewModel.exportDocumentToUri(doc, destUri)
        }
    }

    fun launchGalleryPicker(append: Boolean) {
        appendGalleryMode = append
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun launchScannerChecked(appendToSession: Boolean) {
        scope.launch {
            val (allowed, msg) = authViewModel.canScanOneMorePage()
            if (!allowed) {
                viewModel.showToast(msg ?: "Daily scan limit reached.")
                navController.navigate(UpgradeRoute)
            } else {
                if (!appendToSession) viewModel.clearEditorSession()
                navController.navigate(ScannerRoute(appendToSession = appendToSession))
            }
        }
    }

    fun openPdfViewer(doc: PdfDocumentEntity) {
        if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
            navController.navigate(PdfViewerRoute(doc.id))
        }
    }

    fun sharePdf(doc: PdfDocumentEntity) {
        if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
            val intent = appContainer.documentRepository.buildShareIntent(doc)
            if (intent != null) {
                runCatching { context.startActivity(intent) }
                    .onFailure { viewModel.showToast("No app found to share PDF.") }
            }
        }
    }

    fun openExternalPdf(doc: PdfDocumentEntity) {
        if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
            val intent = appContainer.documentRepository.buildExternalViewIntent(doc)
            if (intent != null) {
                runCatching { context.startActivity(intent) }
                    .onFailure { viewModel.showToast("No external PDF viewer installed.") }
            }
        }
    }

    fun exportCopy(doc: PdfDocumentEntity) {
        if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
            exportPendingDoc = doc
            exportPdfLauncher.launch(doc.displayName)
        }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        PinkoraTheme(themePreference = settings.themePreference) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (isMainTab && !useNavigationRail) {
                            Column {
                                PinkoraBannerAd(enabled = showAds)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    bottomTabs.forEach { tab ->
                                        val selected = when (tab.route) {
                                            is HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                                            is MyFilesRoute -> currentDest?.hasRoute<MyFilesRoute>() == true
                                            is ToolsRoute -> currentDest?.hasRoute<ToolsRoute>() == true
                                            is SettingsRoute -> currentDest?.hasRoute<SettingsRoute>() == true
                                            else -> false
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isMainTab && useNavigationRail) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                bottomTabs.forEach { tab ->
                                    val selected = when (tab.route) {
                                        is HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                                        is MyFilesRoute -> currentDest?.hasRoute<MyFilesRoute>() == true
                                        is ToolsRoute -> currentDest?.hasRoute<ToolsRoute>() == true
                                        is SettingsRoute -> currentDest?.hasRoute<SettingsRoute>() == true
                                        else -> false
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Box(modifier = Modifier.weight(1f)) {
                                NavHost(
                                    navController = navController,
                                    startDestination = SplashRoute
                                ) {
                                    composable<SplashRoute> {
                                        SplashScreen(
                                            onFinished = {
                                                val dest: Any = when {
                                                    authState.currentUser != null || authState.isGuestMode -> HomeRoute
                                                    !authState.onboardingCompleted -> OnboardingRoute
                                                    else -> LoginRoute
                                                }
                                                navController.navigate(dest) {
                                                    popUpTo<SplashRoute> { inclusive = true }
                                                }
                                            }
                                        )
                                    }

                                    composable<OnboardingRoute> {
                                        OnboardingScreen(
                                            onComplete = {
                                                authViewModel.completeOnboarding()
                                                navController.navigate(LoginRoute) {
                                                    popUpTo<OnboardingRoute> { inclusive = true }
                                                }
                                            }
                                        )
                                    }

                                    composable<LoginRoute> {
                                        LoginScreen(
                                            isSigningIn = authState.isSigningIn,
                                            errorMessage = authState.authBannerMessage,
                                            onGoogleSignIn = {
                                                val host = activity ?: context
                                                authViewModel.signInWithGoogle(host) {
                                                    navController.navigate(HomeRoute) {
                                                        popUpTo<LoginRoute> { inclusive = true }
                                                    }
                                                }
                                            },
                                            onContinueGuest = {
                                                authViewModel.enterGuestMode()
                                                navController.navigate(HomeRoute) {
                                                    popUpTo<LoginRoute> { inclusive = true }
                                                }
                                            },
                                            onDismissError = authViewModel::clearBanner
                                        )
                                    }

                                    composable<HomeRoute> {
                                        HomeScreen(
                                            recentDocuments = allDocs,
                                            userProfile = authState.userProfile,
                                            userPhotoFallback = authState.currentUser?.photoUrl?.toString(),
                                            isPremium = authState.isPremium,
                                            showAds = showAds,
                                            announcement = authState.announcement,
                                            onScanDocument = { launchScannerChecked(appendToSession = false) },
                                            onGalleryToPdf = { launchGalleryPicker(append = false) },
                                            onCreatePdfOptions = { showCreateSheet = true },
                                            onOpenMyPdfs = {
                                                navController.navigate(MyFilesRoute) {
                                                    popUpTo(HomeRoute) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            onOpenSettings = {
                                                navController.navigate(SettingsRoute) {
                                                    popUpTo(HomeRoute) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            onOpenProfile = { navController.navigate(ProfileRoute) },
                                            onOpenUpgrade = { navController.navigate(UpgradeRoute) },
                                            onOpenDocument = ::openPdfViewer,
                                            onShareDocument = ::sharePdf,
                                            onSaveCopyDocument = ::exportCopy,
                                            onRenameDocument = { renameTarget = it },
                                            onDetailsDocument = { doc ->
                                                if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
                                                    navController.navigate(FileDetailsRoute(doc.id))
                                                }
                                            },
                                            onDeleteDocument = { deleteTarget = it },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onDuplicateDocument = viewModel::duplicateDocument,
                                            onMoveToFolder = { folderTarget = it },
                                            onAnnotateDocument = { doc ->
                                                if (authState.isPremium) {
                                                    if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
                                                        navController.navigate(AnnotatePdfRoute(doc.id))
                                                    }
                                                } else navController.navigate(UpgradeRoute)
                                            },
                                            onPrintDocument = viewModel::printDocument
                                        )
                                    }

                                    composable<MyFilesRoute> {
                                        MyFilesScreen(
                                            state = myFilesState,
                                            showAds = showAds,
                                            trashedCount = trashedDocs.size,
                                            onSearchChange = viewModel::setSearchQuery,
                                            onSortChange = viewModel::setSortOrder,
                                            onSelectFolder = viewModel::setSelectedFolder,
                                            onToggleOnlyFavorites = viewModel::toggleOnlyFavorites,
                                            onToggleGridView = viewModel::toggleGridView,
                                            onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                                            onOpenRecycleBin = { navController.navigate(RecycleBinRoute) },
                                            onRefresh = { viewModel.showToast("Document library refreshed.") },
                                            onCreateNew = { showCreateSheet = true },
                                            onOpenDocument = ::openPdfViewer,
                                            onShareDocument = ::sharePdf,
                                            onSaveCopyDocument = ::exportCopy,
                                            onRenameDocument = { renameTarget = it },
                                            onDetailsDocument = { doc ->
                                                if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
                                                    navController.navigate(FileDetailsRoute(doc.id))
                                                }
                                            },
                                            onDeleteDocument = { deleteTarget = it },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onDuplicateDocument = viewModel::duplicateDocument,
                                            onMoveToFolder = { folderTarget = it },
                                            onAnnotateDocument = { doc ->
                                                if (authState.isPremium) {
                                                    if (viewModel.checkDocumentAvailableOrPrompt(doc)) {
                                                        navController.navigate(AnnotatePdfRoute(doc.id))
                                                    }
                                                } else navController.navigate(UpgradeRoute)
                                            },
                                            onPrintDocument = viewModel::printDocument
                                        )
                                    }

                                    composable<ToolsRoute> {
                                        ToolsScreen(
                                            documents = allDocs,
                                            isPremium = authState.isPremium,
                                            onImagesToPdf = { launchGalleryPicker(append = false) },
                                            onScanToPdf = { launchScannerChecked(appendToSession = false) },
                                            onOpenToolWorkspace = { toolId ->
                                                navController.navigate(PdfToolWorkspaceRoute(toolId))
                                            },
                                            onOpenAnnotateDoc = { docId ->
                                                navController.navigate(AnnotatePdfRoute(docId))
                                            },
                                            onOpenQrScanner = { navController.navigate(QrScannerRoute) },
                                            onOpenComparePdf = { navController.navigate(ComparePdfRoute) },
                                            onRequirePremium = { navController.navigate(UpgradeRoute) },
                                            onQuickRename = { renameTarget = it },
                                            onQuickShare = ::sharePdf,
                                            onQuickPrint = viewModel::printDocument
                                        )
                                    }

                                    composable<SettingsRoute> {
                                        SettingsScreen(
                                            settings = settings,
                                            documents = allDocs,
                                            storageStats = storageStats,
                                            authState = authState,
                                            onRefreshStorage = viewModel::refreshStorageStats,
                                            onClearCache = viewModel::clearCache,
                                            onThemeChange = viewModel::setThemePreference,
                                            onLanguageChange = viewModel::setAppLanguage,
                                            onPageSizeChange = viewModel::setDefaultPageSize,
                                            onQualityChange = viewModel::setDefaultQuality,
                                            onPrefixSave = {
                                                viewModel.setDefaultFilePrefix(it)
                                                viewModel.showToast("Default prefix saved.")
                                            },
                                            onMarginsToggle = viewModel::setDefaultIncludeMargins,
                                            onAutoSaveToggle = viewModel::setAutoSave,
                                            onDefaultFolderSave = {
                                                viewModel.setDefaultFolderName(it)
                                                viewModel.showToast("Default folder saved.")
                                            },
                                            onScanAutoCaptureToggle = viewModel::setScanAutoCapture,
                                            onScanAutoCropToggle = viewModel::setScanAutoCrop,
                                            onScanDefaultFilterChange = viewModel::setScanDefaultFilter,
                                            onScanDefaultFlashToggle = viewModel::setScanDefaultFlash,
                                            onScanShutterSoundToggle = viewModel::setScanShutterSound,
                                            onOcrLanguageChange = viewModel::setOcrLanguage,
                                            onCloudBackupToggle = viewModel::setCloudBackupEnabled,
                                            onSyncCloudNow = { authViewModel.syncDocumentsToCloud(allDocs) },
                                            onNotificationsToggle = viewModel::setNotificationsEnabled,
                                            onOpenProfile = { navController.navigate(ProfileRoute) },
                                            onOpenUpgrade = { navController.navigate(UpgradeRoute) },
                                            onRestorePurchase = authViewModel::refreshProfileNotice,
                                            onOpenSupport = { navController.navigate(SupportFeedbackRoute) },
                                            onOpenPrivacy = { navController.navigate(PrivacyTermsRoute("privacy")) },
                                            onOpenTerms = { navController.navigate(PrivacyTermsRoute("terms")) },
                                            onSignOut = {
                                                authViewModel.signOut {
                                                    navController.navigate(LoginRoute) {
                                                        popUpTo(0) { inclusive = true }
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    composable<ProfileRoute> {
                                        ProfileScreen(
                                            state = authState,
                                            onBack = { navController.popBackStack() },
                                            onSignInGoogle = {
                                                authViewModel.signInWithGoogle(activity ?: context)
                                            },
                                            onOpenUpgrade = { navController.navigate(UpgradeRoute) },
                                            onOpenPaymentHistory = { navController.navigate(PaymentHistoryRoute) },
                                            onSyncCloudNow = { authViewModel.syncDocumentsToCloud(allDocs) },
                                            onSignOut = {
                                                authViewModel.signOut {
                                                    navController.navigate(LoginRoute) {
                                                        popUpTo(0) { inclusive = true }
                                                    }
                                                }
                                            },
                                            onDeleteAccount = {
                                                authViewModel.deleteAccount {
                                                    navController.navigate(LoginRoute) {
                                                        popUpTo(0) { inclusive = true }
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    composable<UpgradeRoute> {
                                        UpgradeScreen(
                                            state = authState,
                                            onBack = { navController.popBackStack() },
                                            onSelectPlan = { plan ->
                                                if (authState.currentUser == null) {
                                                    authViewModel.signInWithGoogle(activity ?: context) {
                                                        navController.navigate(CheckoutRoute(plan.id.ifBlank { plan.docId }))
                                                    }
                                                } else {
                                                    navController.navigate(CheckoutRoute(plan.id.ifBlank { plan.docId }))
                                                }
                                            },
                                            onSignInGoogle = {
                                                authViewModel.signInWithGoogle(activity ?: context)
                                            }
                                        )
                                    }

                                    composable<CheckoutRoute> { backStack ->
                                        val route = backStack.toRoute<CheckoutRoute>()
                                        val plan = authState.plans.firstOrNull {
                                            it.id == route.planId || it.docId == route.planId
                                        } ?: authState.plans.first()
                                        CheckoutScreen(
                                            plan = plan,
                                            paymentConfig = authState.paymentConfig,
                                            isSubmitting = authState.isSubmittingPayment,
                                            errorMessage = authState.authBannerMessage,
                                            onBack = { navController.popBackStack() },
                                            onSubmitPayment = { utr, payerName, payerPhone, uri ->
                                                authViewModel.submitManualPayment(plan, utr, payerName, payerPhone, uri) {
                                                    navController.navigate(PaymentHistoryRoute) {
                                                        popUpTo<CheckoutRoute> { inclusive = true }
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    composable<PaymentHistoryRoute> {
                                        PaymentHistoryScreen(
                                            records = authState.paymentHistory,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<ScannerRoute> { backStack ->
                                        val route = backStack.toRoute<ScannerRoute>()
                                        ScannerScreen(
                                            capturedCount = editorState.pages.size,
                                            defaultAutoCapture = settings.scanAutoCapture,
                                            defaultFlash = settings.scanDefaultFlash,
                                            shutterSoundEnabled = settings.scanShutterSound,
                                            onCapturedImageFile = { file, shouldCloseImmediate ->
                                                authViewModel.recordSuccessfulScan()
                                                val targetRetake = retakeIndex
                                                if (targetRetake != null) {
                                                    viewModel.deletePageAt(targetRetake)
                                                    retakeIndex = null
                                                }
                                                viewModel.appendCapturedFileToSession(file, autoDetectEdge = settings.scanAutoCrop)
                                                if (shouldCloseImmediate) {
                                                    navController.navigate(DocumentEditorRoute) {
                                                        popUpTo<ScannerRoute> { inclusive = true }
                                                    }
                                                }
                                            },
                                            onIdCardCaptured = { front, back ->
                                                authViewModel.recordSuccessfulScan()
                                                viewModel.appendIdCardSheet(front, back)
                                                navController.navigate(DocumentEditorRoute) {
                                                    popUpTo<ScannerRoute> { inclusive = true }
                                                }
                                            },
                                            onBookSpreadCaptured = { file ->
                                                authViewModel.recordSuccessfulScan()
                                                viewModel.appendBookSpreadFile(file)
                                                navController.navigate(DocumentEditorRoute) {
                                                    popUpTo<ScannerRoute> { inclusive = true }
                                                }
                                            },
                                            onOpenGallery = {
                                                launchGalleryPicker(append = route.appendToSession || editorState.pages.isNotEmpty())
                                            },
                                            onFinishScanning = {
                                                navController.navigate(DocumentEditorRoute) {
                                                    popUpTo<ScannerRoute> { inclusive = true }
                                                }
                                            },
                                            onClose = {
                                                retakeIndex = null
                                                navController.popBackStack()
                                            }
                                        )
                                    }

                                    composable<DocumentEditorRoute> {
                                        DocumentEditorScreen(
                                            state = editorState,
                                            userSettings = settings,
                                            isPremium = authState.isPremium,
                                            suggestedFileName = viewModel::suggestPdfFileName,
                                            loadPreviewBitmap = viewModel::loadPreviewBitmap,
                                            onSelectPage = viewModel::selectPage,
                                            onToggleCropMode = { viewModel.toggleCropMode(it) },
                                            onAutoDetectEdges = viewModel::autoDetectCurrentPageEdges,
                                            onUpdateCropQuad = viewModel::updateCurrentPageCropQuad,
                                            onResetCrop = viewModel::resetCurrentPageCrop,
                                            onRotateLeft = { viewModel.rotateCurrentPage(-90) },
                                            onRotateRight = { viewModel.rotateCurrentPage(90) },
                                            onRetakePage = {
                                                retakeIndex = editorState.selectedPageIndex
                                                launchScannerChecked(appendToSession = true)
                                            },
                                            onApplyFilter = viewModel::applyFilterToCurrentPage,
                                            onApplyBrightnessContrast = viewModel::applyBrightnessContrast,
                                            onApplyResize = viewModel::applyResizeToCurrentPage,
                                            onDuplicatePage = viewModel::duplicateCurrentPage,
                                            onDeletePage = viewModel::deletePageAt,
                                            onMovePage = viewModel::movePage,
                                            onAddFromCamera = { launchScannerChecked(appendToSession = true) },
                                            onAddFromGallery = { launchGalleryPicker(append = true) },
                                            onRequirePremium = { navController.navigate(UpgradeRoute) },
                                            onGeneratePdf = { pdfSettings ->
                                                viewModel.requestPdfGeneration(
                                                    activity = activity,
                                                    settings = pdfSettings,
                                                    isPremium = authState.isPremium,
                                                    freeMaxPages = authState.featureConfig.freeMaxPagesPerDoc,
                                                    onRequireUpgrade = { navController.navigate(UpgradeRoute) },
                                                    onCreated = { docId ->
                                                        navController.navigate(CreationSuccessRoute(docId)) {
                                                            popUpTo<DocumentEditorRoute> { inclusive = true }
                                                        }
                                                    }
                                                )
                                            },
                                            onCancelGeneration = viewModel::cancelPdfGeneration,
                                            onClearError = viewModel::clearEditorError,
                                            onDiscardAndExit = {
                                                viewModel.clearEditorSession()
                                                navController.popBackStack()
                                            }
                                        )
                                    }

                                    composable<CreationSuccessRoute> { backStack ->
                                        val route = backStack.toRoute<CreationSuccessRoute>()
                                        val doc = allDocs.firstOrNull { it.id == route.docId }
                                        CreationSuccessScreen(
                                            document = doc,
                                            onOpenPdf = { doc?.let(::openPdfViewer) },
                                            onSharePdf = { doc?.let(::sharePdf) },
                                            onSaveCopy = { doc?.let(::exportCopy) },
                                            onRename = { doc?.let { renameTarget = it } },
                                            onReturnHome = {
                                                viewModel.adManager.recordTaskCompletedAndMaybeShowInterstitial(activity) {
                                                    navController.navigate(HomeRoute) {
                                                        popUpTo(HomeRoute) { inclusive = false }
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    composable<PdfViewerRoute> { backStack ->
                                        val route = backStack.toRoute<PdfViewerRoute>()
                                        val doc = allDocs.firstOrNull { it.id == route.docId }
                                        PdfViewerScreen(
                                            document = doc,
                                            ocrLanguage = settings.ocrLanguage,
                                            onBack = {
                                                viewModel.adManager.recordTaskCompletedAndMaybeShowInterstitial(activity) {
                                                    navController.popBackStack()
                                                }
                                            },
                                            onShare = { doc?.let(::sharePdf) },
                                            onPrint = { doc?.let(viewModel::printDocument) },
                                            onAnnotate = {
                                                if (authState.isPremium) {
                                                    doc?.let { navController.navigate(AnnotatePdfRoute(it.id)) }
                                                } else navController.navigate(UpgradeRoute)
                                            },
                                            onToggleBookmark = { pageOneBased ->
                                                doc?.let { viewModel.toggleBookmark(it, pageOneBased) }
                                            },
                                            onOpenExternal = { doc?.let(::openExternalPdf) },
                                            onSaveCopy = { doc?.let(::exportCopy) }
                                        )
                                    }

                                    composable<FileDetailsRoute> { backStack ->
                                        val route = backStack.toRoute<FileDetailsRoute>()
                                        val doc = allDocs.firstOrNull { it.id == route.docId }
                                        FileDetailsScreen(
                                            document = doc,
                                            onBack = { navController.popBackStack() },
                                            onOpenViewer = { doc?.let(::openPdfViewer) },
                                            onAnnotate = {
                                                if (authState.isPremium) {
                                                    doc?.let { navController.navigate(AnnotatePdfRoute(it.id)) }
                                                } else navController.navigate(UpgradeRoute)
                                            },
                                            onPrint = { doc?.let(viewModel::printDocument) },
                                            onDuplicate = { doc?.let(viewModel::duplicateDocument) },
                                            onToggleFavorite = { doc?.let(viewModel::toggleFavorite) },
                                            onMoveToFolder = { doc?.let { folderTarget = it } },
                                            onShare = { doc?.let(::sharePdf) },
                                            onSaveCopy = { doc?.let(::exportCopy) },
                                            onRename = { doc?.let { renameTarget = it } },
                                            onDelete = { doc?.let { deleteTarget = it } }
                                        )
                                    }

                                    composable<PdfToolWorkspaceRoute> { backStack ->
                                        val route = backStack.toRoute<PdfToolWorkspaceRoute>()
                                        PdfToolWorkspaceScreen(
                                            toolId = route.toolId,
                                            documents = allDocs,
                                            toolState = toolState,
                                            isPremium = authState.isPremium,
                                            freeMaxMergeFiles = authState.featureConfig.freeMaxMergeFiles,
                                            onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                                            onMerge = viewModel::mergeSelectedPdfs,
                                            onSplitOrExtract = viewModel::splitOrExtractPdf,
                                            onRotate = viewModel::rotatePdfDocument,
                                            onCompress = viewModel::compressPdfDocument,
                                            onCompressTargetKb = viewModel::compressToTargetKb,
                                            onLockPdf = viewModel::lockPdf,
                                            onUnlockPdf = viewModel::unlockPdf,
                                            onTextToPdf = viewModel::textToPdf,
                                            onOfficeUriToPdf = viewModel::officeOrTextFileToPdf,
                                            onWebBitmapsToPdf = viewModel::webBitmapsToPdf,
                                            onPdfToImages = viewModel::pdfToImages,
                                            onOcrExtract = viewModel::extractOcrOrText,
                                            onMakeSearchablePdf = viewModel::makeSearchablePdf,
                                            onOrganizePages = viewModel::organizeBlankAndReorder,
                                            onCropPages = viewModel::cropPdfPages,
                                            onWatermarkHfNumbers = viewModel::applyWatermarkHeaderFooterNumbers,
                                            onInspect = viewModel::inspectPdfDocument,
                                            onRequirePremium = { navController.navigate(UpgradeRoute) },
                                            onOpenResultViewer = { docId ->
                                                viewModel.adManager.recordTaskCompletedAndMaybeShowInterstitial(activity) {
                                                    navController.navigate(PdfViewerRoute(docId))
                                                }
                                            },
                                            onResetToolState = viewModel::resetToolState,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<AnnotatePdfRoute> { backStack ->
                                        val route = backStack.toRoute<AnnotatePdfRoute>()
                                        val doc = allDocs.firstOrNull { it.id == route.docId }
                                        AnnotatePdfScreen(
                                            document = doc,
                                            savedSignatures = viewModel.listSavedSignatures(),
                                            onSaveSignatureBitmap = viewModel::saveSignature,
                                            onSaveAnnotatedPdf = { targetDoc, overlays, outName ->
                                                viewModel.applyAnnotationsToPdf(targetDoc, overlays, outName) { newDocId ->
                                                    navController.navigate(PdfViewerRoute(newDocId)) {
                                                        popUpTo<AnnotatePdfRoute> { inclusive = true }
                                                    }
                                                }
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<RecycleBinRoute> {
                                        RecycleBinScreen(
                                            trashedDocs = trashedDocs,
                                            onRestore = viewModel::restoreFromTrash,
                                            onDeleteForever = viewModel::deletePermanently,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<QrScannerRoute> {
                                        QrBarcodeScannerScreen(
                                            onSaveCodeAsPdf = { content ->
                                                viewModel.textToPdf("Scanned QR / Barcode", content, "Pinkora_QR_${System.currentTimeMillis()}")
                                                navController.popBackStack()
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<ComparePdfRoute> {
                                        ComparePdfScreen(
                                            documents = allDocs,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<SupportFeedbackRoute> {
                                        SupportFeedbackScreen(
                                            isSubmitting = authState.isSubmittingSupport,
                                            errorMessage = authState.authBannerMessage,
                                            onSubmit = { cat, subj, msg ->
                                                authViewModel.submitSupportFeedback(cat, subj, msg) {
                                                    navController.popBackStack()
                                                }
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable<PrivacyTermsRoute> { backStack ->
                                        val route = backStack.toRoute<PrivacyTermsRoute>()
                                        PrivacyTermsScreen(
                                            docType = route.docType,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                }
                            }

                            if (isMainTab && useNavigationRail) {
                                PinkoraBannerAd(enabled = showAds)
                            }
                        }
                    }
                }
            }

            if (showCreateSheet) {
                CreatePdfSourceBottomSheet(
                    onDismiss = { showCreateSheet = false },
                    onPickGallery = { launchGalleryPicker(append = false) },
                    onScanCamera = { launchScannerChecked(appendToSession = false) },
                    onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) }
                )
            }

            renameTarget?.let { doc ->
                RenamePdfDialog(
                    initialName = doc.displayName,
                    onDismiss = { renameTarget = null },
                    onConfirm = { newName ->
                        renameTarget = null
                        viewModel.renameDocument(doc, newName)
                    }
                )
            }

            folderTarget?.let { doc ->
                MoveToFolderDialog(
                    existingFolders = myFilesState.folders,
                    currentFolder = doc.folderName,
                    onDismiss = { folderTarget = null },
                    onConfirm = { folderName ->
                        folderTarget = null
                        viewModel.moveToFolder(doc, folderName)
                    }
                )
            }

            deleteTarget?.let { doc ->
                DeleteConfirmDialog(
                    documentName = doc.displayName,
                    onDismiss = { deleteTarget = null },
                    onConfirm = {
                        deleteTarget = null
                        viewModel.moveToTrash(doc)
                        if (currentDest?.hasRoute<FileDetailsRoute>() == true) {
                            navController.popBackStack()
                        }
                    }
                )
            }

            myFilesState.staleDocPrompt?.let { doc ->
                StaleDocumentDialog(
                    document = doc,
                    onDismiss = viewModel::dismissStalePrompt,
                    onRemoveRecord = { viewModel.removeStaleRecord(doc) }
                )
            }

            if (authState.featureConfig.maintenanceMode && !dismissMaintenanceForSession) {
                AlertDialog(
                    onDismissRequest = { dismissMaintenanceForSession = true },
                    title = { Text("Scheduled Maintenance") },
                    text = {
                        Text(
                            authState.featureConfig.maintenanceMessage.ifBlank {
                                "Cloud services are briefly under maintenance. Your offline PDF tools continue to work normally."
                            }
                        )
                    },
                    confirmButton = {
                        Button(onClick = { dismissMaintenanceForSession = true }) { Text("Continue Offline") }
                    }
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
