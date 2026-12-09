package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.engine.PdfCreationEngine
import com.example.engine.PdfCreationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class StorageStats(
    val pdfBytes: Long,
    val cacheBytes: Long,
    val thumbnailBytes: Long,
    val documentCount: Int
) {
    val totalBytes: Long get() = pdfBytes + cacheBytes + thumbnailBytes
}

class DocumentRepository(
    private val context: Context,
    private val dao: PdfDocumentDao
) {
    val allDocuments: Flow<List<PdfDocumentEntity>> = dao.observeAllActiveDocuments()
    val trashedDocuments: Flow<List<PdfDocumentEntity>> = dao.observeTrashedDocuments()

    suspend fun getDocumentById(id: Long): PdfDocumentEntity? = dao.getById(id)

    suspend fun getAllDocumentsOnce(): List<PdfDocumentEntity> = dao.getAllActiveOnce()

    fun isDocumentAvailable(doc: PdfDocumentEntity): Boolean {
        val file = File(doc.filePath)
        return file.exists() && file.length() > 0L
    }

    fun getFileForDocument(doc: PdfDocumentEntity): File? {
        val file = File(doc.filePath)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun getShareUri(doc: PdfDocumentEntity): Uri? {
        val file = getFileForDocument(doc) ?: return null
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun recordCreatedPdf(
        result: PdfCreationResult,
        folderName: String = "All Documents",
        isLocked: Boolean = false
    ): Long {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            result.file
        )
        val entity = PdfDocumentEntity(
            displayName = result.displayName,
            filePath = result.file.absolutePath,
            contentUri = uri.toString(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            pageCount = result.pageCount,
            fileSizeBytes = result.fileSizeBytes,
            thumbnailPath = result.thumbnailPath,
            folderName = folderName,
            isLocked = isLocked
        )
        return dao.insert(entity)
    }

    suspend fun importPdfFromUri(uri: Uri, folderName: String = "All Documents"): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawName = queryDisplayName(uri) ?: "Imported_Document_${System.currentTimeMillis()}"
                val outDir = PdfCreationEngine.pdfsDirectory(context)
                val (targetFile, finalName) = PdfCreationEngine.resolveUniquePdfFile(outDir, rawName)
                val tempFile = File(outDir, ".tmp_import_${System.currentTimeMillis()}.pdf")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: throw IllegalStateException("Could not open selected PDF.")

                val pageCount = PdfCreationEngine.verifyPdfAndGetPageCount(tempFile)
                var isLocked = false
                if (pageCount <= 0) {
                    // Check if encrypted PDF header exists so user can still import & unlock it!
                    val isEncrypted = runCatching {
                        com.tom_roush.pdfbox.pdmodel.PDDocument.load(tempFile).use { false }
                    }.getOrElse { err ->
                        err.javaClass.simpleName.contains("InvalidPassword", ignoreCase = true) ||
                            (err.message?.contains("password", ignoreCase = true) == true)
                    }
                    if (isEncrypted) {
                        isLocked = true
                    } else {
                        tempFile.delete()
                        throw IllegalArgumentException("Selected file is not a valid or readable PDF.")
                    }
                }

                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val thumbPath = if (!isLocked) PdfCreationEngine.generatePdfThumbnail(context, targetFile) else null
                val providerUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    targetFile
                )
                dao.insert(
                    PdfDocumentEntity(
                        displayName = finalName,
                        filePath = targetFile.absolutePath,
                        contentUri = providerUri.toString(),
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        pageCount = pageCount.coerceAtLeast(1),
                        fileSizeBytes = targetFile.length(),
                        thumbnailPath = thumbPath,
                        folderName = folderName,
                        isLocked = isLocked
                    )
                )
            }
        }

    suspend fun duplicateDocument(doc: PdfDocumentEntity): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val src = getFileForDocument(doc) ?: throw IllegalStateException("Source PDF file not found.")
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val base = doc.displayName.removeSuffix(".pdf") + "_Copy"
            val (targetFile, finalName) = PdfCreationEngine.resolveUniquePdfFile(outDir, base)
            src.copyTo(targetFile, overwrite = true)
            val thumb = PdfCreationEngine.generatePdfThumbnail(context, targetFile)
            val providerUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            dao.insert(
                doc.copy(
                    id = 0,
                    displayName = finalName,
                    filePath = targetFile.absolutePath,
                    contentUri = providerUri.toString(),
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    fileSizeBytes = targetFile.length(),
                    thumbnailPath = thumb
                )
            )
        }
    }

    suspend fun toggleFavorite(doc: PdfDocumentEntity): PdfDocumentEntity {
        val updated = doc.copy(isFavorite = !doc.isFavorite, updatedAt = System.currentTimeMillis())
        dao.update(updated)
        return updated
    }

    suspend fun moveToFolder(doc: PdfDocumentEntity, folderName: String): PdfDocumentEntity {
        val clean = folderName.trim().ifBlank { "All Documents" }
        val updated = doc.copy(folderName = clean, updatedAt = System.currentTimeMillis())
        dao.update(updated)
        return updated
    }

    suspend fun toggleBookmark(doc: PdfDocumentEntity, pageIndexOneBased: Int): PdfDocumentEntity {
        val set = doc.bookmarkPages().toMutableSet()
        if (pageIndexOneBased in set) set.remove(pageIndexOneBased) else set.add(pageIndexOneBased)
        val csv = set.sorted().joinToString(",")
        val updated = doc.copy(bookmarksCsv = csv, updatedAt = System.currentTimeMillis())
        dao.update(updated)
        return updated
    }

    suspend fun moveToTrash(doc: PdfDocumentEntity) {
        dao.update(
            doc.copy(
                isTrashed = true,
                trashedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun restoreFromTrash(doc: PdfDocumentEntity) {
        dao.update(
            doc.copy(
                isTrashed = false,
                trashedAt = null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun purgeExpiredTrash() = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        val expired = dao.getExpiredTrash(cutoff)
        expired.forEach { deletePermanently(it) }
    }

    suspend fun exportPdfToSafUri(doc: PdfDocumentEntity, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val srcFile = getFileForDocument(doc)
                    ?: throw IllegalStateException("Source PDF file is missing or unavailable.")
                context.contentResolver.openOutputStream(destUri)?.use { output ->
                    FileInputStream(srcFile).use { input ->
                        input.copyTo(output)
                    }
                    output.flush()
                } ?: throw IllegalStateException("Could not write to destination.")
            }
        }

    suspend fun renameDocument(doc: PdfDocumentEntity, newName: String): Result<PdfDocumentEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val srcFile = getFileForDocument(doc)
                    ?: throw IllegalStateException("Document file no longer exists on disk.")
                val parentDir = srcFile.parentFile ?: PdfCreationEngine.pdfsDirectory(context)
                val sanitized = PdfCreationEngine.sanitizeFileName(newName)
                val desiredName = "$sanitized.pdf"
                if (desiredName == doc.displayName) return@runCatching doc

                val (targetFile, finalName) = PdfCreationEngine.resolveUniquePdfFile(parentDir, sanitized)
                if (!srcFile.renameTo(targetFile)) {
                    throw IllegalStateException("Could not rename PDF file.")
                }

                val newUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    targetFile
                )
                val updated = doc.copy(
                    displayName = finalName,
                    filePath = targetFile.absolutePath,
                    contentUri = newUri.toString(),
                    updatedAt = System.currentTimeMillis()
                )
                dao.update(updated)
                updated
            }
        }

    suspend fun deletePermanently(doc: PdfDocumentEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(doc.filePath)
            if (file.exists()) file.delete()
            doc.thumbnailPath?.let { path ->
                val thumb = File(path)
                if (thumb.exists()) thumb.delete()
            }
            dao.deleteById(doc.id)
        }
    }

    suspend fun removeStaleRecord(doc: PdfDocumentEntity) {
        doc.thumbnailPath?.let { File(it).delete() }
        dao.deleteById(doc.id)
    }

    // --- Saved E-Signatures ---

    fun signaturesDir(): File = File(context.filesDir, "signatures").apply { if (!exists()) mkdirs() }

    suspend fun saveSignatureBitmap(bitmap: Bitmap, label: String = "sig"): File = withContext(Dispatchers.IO) {
        val safe = label.replace(Regex("[^A-Za-z0-9_]"), "_").ifBlank { "sig" }
        val out = File(signaturesDir(), "${safe}_${System.currentTimeMillis()}.png")
        FileOutputStream(out).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        out
    }

    fun listSavedSignatures(): List<File> =
        signaturesDir().listFiles()?.filter { it.extension.equals("png", true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    // --- Storage & Cache ---

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val docs = dao.getAllActiveOnce()
        val pdfBytes = dirSize(PdfCreationEngine.pdfsDirectory(context))
        val thumbBytes = dirSize(PdfCreationEngine.thumbnailsDirectory(context))
        val cacheBytes = dirSize(context.cacheDir) + dirSize(File(context.filesDir, "originals"))
        StorageStats(
            pdfBytes = pdfBytes,
            cacheBytes = cacheBytes,
            thumbnailBytes = thumbBytes,
            documentCount = docs.size
        )
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val before = dirSize(context.cacheDir) + dirSize(File(context.filesDir, "originals"))
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        File(context.filesDir, "originals").listFiles()?.forEach { it.deleteRecursively() }
        before
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }

    fun buildShareIntent(doc: PdfDocumentEntity): Intent? {
        val uri = getShareUri(doc) ?: return null
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, doc.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share ${doc.displayName}")
    }

    fun buildExternalViewIntent(doc: PdfDocumentEntity): Intent? {
        val uri = getShareUri(doc) ?: return null
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
