package com.example

import android.app.Application
import com.example.ads.AdManager
import com.example.data.DocumentRepository
import com.example.data.FirebaseRepository
import com.example.data.PinkoraDatabase
import com.example.data.SettingsRepository
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(private val application: Application) {
    private val database by lazy { PinkoraDatabase.getInstance(application) }
    val documentRepository by lazy { DocumentRepository(application, database.pdfDocumentDao()) }
    val settingsRepository by lazy { SettingsRepository(application) }
    val firebaseRepository by lazy { FirebaseRepository(application) }
    val adManager by lazy { AdManager(application) }
}

class PinkoraApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Initialize PDFBox fonts/resources cleanly off the main thread
        appScope.launch {
            runCatching { PDFBoxResourceLoader.init(applicationContext) }
            runCatching { container.documentRepository.purgeExpiredTrash() }
        }
    }
}
