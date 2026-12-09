package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.OcrLanguage
import com.example.model.PageSizeOption
import com.example.model.PdfQuality
import com.example.model.ScanFilter
import com.example.model.ThemePreference
import com.example.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pinkora_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val LANGUAGE = stringPreferencesKey("app_language")
        val PAGE_SIZE = stringPreferencesKey("default_page_size")
        val QUALITY = stringPreferencesKey("default_quality")
        val FILE_PREFIX = stringPreferencesKey("default_file_prefix")
        val INCLUDE_MARGINS = booleanPreferencesKey("default_include_margins")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_device")
        val DEFAULT_FOLDER = stringPreferencesKey("default_folder_name")
        val SCAN_AUTO_CAPTURE = booleanPreferencesKey("scan_auto_capture")
        val SCAN_AUTO_CROP = booleanPreferencesKey("scan_auto_crop")
        val SCAN_DEFAULT_FILTER = stringPreferencesKey("scan_default_filter")
        val SCAN_DEFAULT_FLASH = booleanPreferencesKey("scan_default_flash")
        val SCAN_SHUTTER_SOUND = booleanPreferencesKey("scan_shutter_sound")
        val OCR_LANGUAGE = stringPreferencesKey("ocr_language")
        val CLOUD_BACKUP = booleanPreferencesKey("cloud_backup_enabled")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val LOCAL_SCAN_DATE = stringPreferencesKey("local_scan_date")
        val LOCAL_SCAN_COUNT = intPreferencesKey("local_scan_count")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themePreference = prefs[Keys.THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.LIGHT,
            appLanguage = prefs[Keys.LANGUAGE]?.let { code ->
                AppLanguage.entries.firstOrNull { it.code == code || it.name == code }
            } ?: AppLanguage.ENGLISH,
            defaultPageSize = prefs[Keys.PAGE_SIZE]?.let { runCatching { PageSizeOption.valueOf(it) }.getOrNull() }
                ?: PageSizeOption.A4,
            defaultQuality = prefs[Keys.QUALITY]?.let { runCatching { PdfQuality.valueOf(it) }.getOrNull() }
                ?: PdfQuality.BALANCED,
            defaultFilePrefix = prefs[Keys.FILE_PREFIX]?.takeIf { it.isNotBlank() } ?: "Pinkora_Document",
            defaultIncludeMargins = prefs[Keys.INCLUDE_MARGINS] ?: true,
            autoSaveToDevice = prefs[Keys.AUTO_SAVE] ?: true,
            defaultFolderName = prefs[Keys.DEFAULT_FOLDER]?.takeIf { it.isNotBlank() } ?: "All Documents",
            scanAutoCapture = prefs[Keys.SCAN_AUTO_CAPTURE] ?: false,
            scanAutoCrop = prefs[Keys.SCAN_AUTO_CROP] ?: true,
            scanDefaultFilter = prefs[Keys.SCAN_DEFAULT_FILTER]?.let { runCatching { ScanFilter.valueOf(it) }.getOrNull() }
                ?: ScanFilter.ORIGINAL_COLOR,
            scanDefaultFlash = prefs[Keys.SCAN_DEFAULT_FLASH] ?: false,
            scanShutterSound = prefs[Keys.SCAN_SHUTTER_SOUND] ?: true,
            ocrLanguage = prefs[Keys.OCR_LANGUAGE]?.let { code ->
                OcrLanguage.entries.firstOrNull { it.code == code || it.name == code }
            } ?: OcrLanguage.ENGLISH,
            cloudBackupEnabled = prefs[Keys.CLOUD_BACKUP] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            isGuestMode = prefs[Keys.GUEST_MODE] ?: false
        )
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setAppLanguage(lang: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang.code }
    }

    suspend fun setDefaultPageSize(size: PageSizeOption) {
        context.dataStore.edit { it[Keys.PAGE_SIZE] = size.name }
    }

    suspend fun setDefaultQuality(quality: PdfQuality) {
        context.dataStore.edit { it[Keys.QUALITY] = quality.name }
    }

    suspend fun setDefaultFilePrefix(prefix: String) {
        val clean = prefix.trim().replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "Pinkora_Document" }
        context.dataStore.edit { it[Keys.FILE_PREFIX] = clean }
    }

    suspend fun setDefaultIncludeMargins(include: Boolean) {
        context.dataStore.edit { it[Keys.INCLUDE_MARGINS] = include }
    }

    suspend fun setAutoSaveToDevice(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setDefaultFolderName(folder: String) {
        context.dataStore.edit { it[Keys.DEFAULT_FOLDER] = folder.trim().ifBlank { "All Documents" } }
    }

    suspend fun setScanAutoCapture(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCAN_AUTO_CAPTURE] = enabled }
    }

    suspend fun setScanAutoCrop(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCAN_AUTO_CROP] = enabled }
    }

    suspend fun setScanDefaultFilter(filter: ScanFilter) {
        context.dataStore.edit { it[Keys.SCAN_DEFAULT_FILTER] = filter.name }
    }

    suspend fun setScanDefaultFlash(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCAN_DEFAULT_FLASH] = enabled }
    }

    suspend fun setScanShutterSound(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCAN_SHUTTER_SOUND] = enabled }
    }

    suspend fun setOcrLanguage(lang: OcrLanguage) {
        context.dataStore.edit { it[Keys.OCR_LANGUAGE] = lang.code }
    }

    suspend fun setCloudBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLOUD_BACKUP] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setGuestMode(guest: Boolean) {
        context.dataStore.edit { it[Keys.GUEST_MODE] = guest }
    }

    suspend fun getTodayScanCount(): Int {
        val today = todayDateStr()
        val prefs = context.dataStore.data.first()
        return if (prefs[Keys.LOCAL_SCAN_DATE] == today) (prefs[Keys.LOCAL_SCAN_COUNT] ?: 0) else 0
    }

    suspend fun incrementTodayScanCount(): Int {
        val today = todayDateStr()
        var updated = 1
        context.dataStore.edit { prefs ->
            val current = if (prefs[Keys.LOCAL_SCAN_DATE] == today) (prefs[Keys.LOCAL_SCAN_COUNT] ?: 0) else 0
            updated = current + 1
            prefs[Keys.LOCAL_SCAN_DATE] = today
            prefs[Keys.LOCAL_SCAN_COUNT] = updated
        }
        return updated
    }

    private fun todayDateStr(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
