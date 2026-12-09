package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.model.PdfQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

data class PdfMetadataInfo(
    val pageCount: Int,
    val fileSizeBytes: Long,
    val firstPageWidthPt: Int,
    val firstPageHeightPt: Int
)

object PdfToolsEngine {

    suspend fun inspectPdf(file: File): Result<PdfMetadataInfo> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists() && file.length() > 0) { "PDF file is unavailable." }
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(renderer.pageCount > 0) { "PDF has no pages." }
                    val (w, h) = renderer.openPage(0).use { p -> p.width to p.height }
                    PdfMetadataInfo(
                        pageCount = renderer.pageCount,
                        fileSizeBytes = file.length(),
                        firstPageWidthPt = w,
                        firstPageHeightPt = h
                    )
                }
            }
        }
    }

    suspend fun mergePdfs(
        context: Context,
        sourceFiles: List<File>,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        if (sourceFiles.size < 2) {
            return@withContext Result.failure(IllegalArgumentException("Select at least 2 PDF files to merge."))
        }
        runCatching {
            val totalPages = sourceFiles.sumOf { PdfCreationEngine.verifyPdfAndGetPageCount(it) }
            require(totalPages > 0) { "No valid pages found in selected PDFs." }

            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_merge_${System.currentTimeMillis()}.pdf")

            val outDoc = PdfDocument()
            var writtenPage = 0
            try {
                for (src in sourceFiles) {
                    ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                coroutineContext.ensureActive()
                                writtenPage++
                                onProgress(writtenPage, totalPages)
                                renderer.openPage(i).use { page ->
                                    renderPageIntoPdf(outDoc, page, writtenPage, scale = 2.0f, rotationDeg = 0, jpegQuality = 92)
                                }
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { fos -> outDoc.writeTo(fos) }
            } finally {
                outDoc.close()
            }

            finalizeResult(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun splitOrExtractPages(
        context: Context,
        sourceFile: File,
        pageIndicesZeroBased: List<Int>,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        if (pageIndicesZeroBased.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Select at least 1 page."))
        }
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_extract_${System.currentTimeMillis()}.pdf")

            val outDoc = PdfDocument()
            try {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val validIndices = pageIndicesZeroBased.filter { it in 0 until renderer.pageCount }
                        require(validIndices.isNotEmpty()) { "Selected page numbers are out of range." }
                        validIndices.forEachIndexed { idx, pageIdx ->
                            coroutineContext.ensureActive()
                            onProgress(idx + 1, validIndices.size)
                            renderer.openPage(pageIdx).use { page ->
                                renderPageIntoPdf(outDoc, page, idx + 1, scale = 2.0f, rotationDeg = 0, jpegQuality = 92)
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { fos -> outDoc.writeTo(fos) }
            } finally {
                outDoc.close()
            }

            finalizeResult(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun rotatePdf(
        context: Context,
        sourceFile: File,
        rotationDegrees: Int,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_rotate_${System.currentTimeMillis()}.pdf")

            val outDoc = PdfDocument()
            try {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        require(renderer.pageCount > 0) { "PDF has no pages." }
                        for (i in 0 until renderer.pageCount) {
                            coroutineContext.ensureActive()
                            onProgress(i + 1, renderer.pageCount)
                            renderer.openPage(i).use { page ->
                                renderPageIntoPdf(
                                    outDoc = outDoc,
                                    page = page,
                                    pageNumber = i + 1,
                                    scale = 2.0f,
                                    rotationDeg = rotationDegrees,
                                    jpegQuality = 92
                                )
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { fos -> outDoc.writeTo(fos) }
            } finally {
                outDoc.close()
            }

            finalizeResult(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun compressPdf(
        context: Context,
        sourceFile: File,
        quality: PdfQuality,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_compress_${System.currentTimeMillis()}.pdf")

            val renderScale = when (quality) {
                PdfQuality.HIGH -> 1.8f
                PdfQuality.BALANCED -> 1.35f
                PdfQuality.COMPACT -> 1.0f
            }

            val outDoc = PdfDocument()
            try {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        require(renderer.pageCount > 0) { "PDF has no pages." }
                        for (i in 0 until renderer.pageCount) {
                            coroutineContext.ensureActive()
                            onProgress(i + 1, renderer.pageCount)
                            renderer.openPage(i).use { page ->
                                renderPageIntoPdf(
                                    outDoc = outDoc,
                                    page = page,
                                    pageNumber = i + 1,
                                    scale = renderScale,
                                    rotationDeg = 0,
                                    jpegQuality = quality.jpegQuality
                                )
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { fos -> outDoc.writeTo(fos) }
            } finally {
                outDoc.close()
            }

            finalizeResult(context, tempFile, targetFile, displayName)
        }
    }

    private fun renderPageIntoPdf(
        outDoc: PdfDocument,
        page: PdfRenderer.Page,
        pageNumber: Int,
        scale: Float,
        rotationDeg: Int,
        jpegQuality: Int
    ) {
        val normRot = ((rotationDeg % 360) + 360) % 360
        val bmpW = (page.width * scale).roundToInt().coerceIn(200, 2600)
        val bmpH = (page.height * scale).roundToInt().coerceIn(200, 3200)
        val rawBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        rawBmp.eraseColor(Color.WHITE)
        page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

        val rotatedBmp = if (normRot != 0) {
            val mat = Matrix().apply { postRotate(normRot.toFloat()) }
            Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, mat, true).also {
                rawBmp.recycle()
            }
        } else {
            rawBmp
        }

        val finalBmp = if (jpegQuality < 90) {
            val baos = ByteArrayOutputStream()
            rotatedBmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
            val bytes = baos.toByteArray()
            val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (decoded != null) {
                rotatedBmp.recycle()
                decoded
            } else rotatedBmp
        } else {
            rotatedBmp
        }

        val outW = if (normRot == 90 || normRot == 270) page.height else page.width
        val outH = if (normRot == 90 || normRot == 270) page.width else page.height
        val info = PdfDocument.PageInfo.Builder(outW, outH, pageNumber).create()
        val outPage = outDoc.startPage(info)
        val canvas: Canvas = outPage.canvas
        canvas.drawColor(Color.WHITE)
        val dest = android.graphics.RectF(0f, 0f, outW.toFloat(), outH.toFloat())
        canvas.drawBitmap(finalBmp, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        outDoc.finishPage(outPage)
        finalBmp.recycle()
    }

    private fun finalizeResult(
        context: Context,
        tempFile: File,
        targetFile: File,
        displayName: String
    ): PdfCreationResult {
        val count = PdfCreationEngine.verifyPdfAndGetPageCount(tempFile)
        require(count > 0 && tempFile.length() > 0L) { "Resulting PDF failed verification." }
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
        val thumb = PdfCreationEngine.generatePdfThumbnail(context, targetFile)
        return PdfCreationResult(
            file = targetFile,
            displayName = displayName,
            pageCount = count,
            fileSizeBytes = targetFile.length(),
            thumbnailPath = thumb
        )
    }

    fun renderPagePublic(
        outDoc: PdfDocument,
        page: PdfRenderer.Page,
        pageNumber: Int,
        scale: Float,
        rotationDeg: Int,
        jpegQuality: Int
    ) = renderPageIntoPdf(outDoc, page, pageNumber, scale, rotationDeg, jpegQuality)

    fun finalizeExternalTempFile(
        context: Context,
        tempFile: File,
        targetFile: File,
        displayName: String
    ): PdfCreationResult = finalizeResult(context, tempFile, targetFile, displayName)
}
