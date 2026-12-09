package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.StatFs
import com.example.model.EditablePage
import com.example.model.ImageFitMode
import com.example.model.PageOrientation
import com.example.model.PageSizeOption
import com.example.model.PdfGenerationSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlin.math.roundToInt

data class PdfCreationResult(
    val file: File,
    val displayName: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val thumbnailPath: String?
)

object PdfCreationEngine {

    fun pdfsDirectory(context: Context): File =
        File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }

    fun thumbnailsDirectory(context: Context): File =
        File(context.filesDir, "thumbnails").apply { if (!exists()) mkdirs() }

    fun suggestDefaultFileName(prefix: String, existingNames: Set<String>): String {
        val cleanPrefix = sanitizeFileName(prefix).ifBlank { "Pinkora_Document" }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        var index = 1
        while (true) {
            val candidate = "${cleanPrefix}_${dateStr}_${index.toString().padStart(3, '0')}"
            if ("$candidate.pdf" !in existingNames && candidate !in existingNames) {
                return candidate
            }
            index++
        }
    }

    fun sanitizeFileName(raw: String): String {
        val stripped = raw.trim()
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_')
        return stripped.ifBlank { "Pinkora_Document" }.take(80)
    }

    fun resolveUniquePdfFile(dir: File, desiredBaseName: String): Pair<File, String> {
        val sanitized = sanitizeFileName(desiredBaseName)
        var candidateName = "$sanitized.pdf"
        var file = File(dir, candidateName)
        var suffix = 1
        while (file.exists()) {
            candidateName = "${sanitized}_(${suffix}).pdf"
            file = File(dir, candidateName)
            suffix++
        }
        return file to candidateName
    }

    suspend fun createPdfFromPages(
        context: Context,
        pages: List<EditablePage>,
        settings: PdfGenerationSettings,
        onProgress: (current: Int, total: Int) -> Unit
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please select at least one page."))
        }

        // Check free internal storage (require at least 15 MB headroom)
        val pdfDir = pdfsDirectory(context)
        val statFs = StatFs(pdfDir.absolutePath)
        val availableBytes = statFs.availableBytes
        if (availableBytes < 15L * 1024L * 1024L) {
            return@withContext Result.failure(IllegalStateException("Insufficient storage space to create PDF."))
        }

        val (targetFile, finalDisplayName) = resolveUniquePdfFile(pdfDir, settings.fileName)
        val tempFile = File(pdfDir, ".tmp_${System.currentTimeMillis()}.pdf")

        val pdfDocument = PdfDocument()
        try {
            val marginPt = if (settings.includeMargins) 24f else 0f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            pages.forEachIndexed { idx, page ->
                coroutineContext.ensureActive()
                onProgress(idx + 1, pages.size)

                val bitmap = ImageProcessor.renderProcessedBitmap(
                    context = context,
                    page = page,
                    maxTargetDim = settings.quality.maxDimensionPx,
                    applyResizePreset = true
                ) ?: throw IllegalStateException("Could not decode image for page ${idx + 1}.")

                try {
                    val (pageW, pageH) = resolvePageDimensions(
                        pageSize = settings.pageSize,
                        orientation = settings.orientation,
                        bitmapW = bitmap.width,
                        bitmapH = bitmap.height
                    )

                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                    val pdfPage = pdfDocument.startPage(pageInfo)
                    val canvas: Canvas = pdfPage.canvas
                    canvas.drawColor(Color.WHITE)

                    val contentRect = RectF(
                        marginPt,
                        marginPt,
                        (pageW - marginPt).coerceAtLeast(marginPt + 10f),
                        (pageH - marginPt).coerceAtLeast(marginPt + 10f)
                    )

                    val destRect = computeFitRect(
                        srcW = bitmap.width.toFloat(),
                        srcH = bitmap.height.toFloat(),
                        bounds = contentRect,
                        fitMode = settings.fitMode
                    )

                    // Compress bitmap to quality-tuned JPEG if large to keep file sizes realistic
                    val drawBitmap = downscaleForPdfCanvas(bitmap, settings.quality.jpegQuality)
                    canvas.drawBitmap(drawBitmap, null, destRect, paint)
                    if (drawBitmap !== bitmap) drawBitmap.recycle()

                    pdfDocument.finishPage(pdfPage)
                } finally {
                    bitmap.recycle()
                }
            }

            coroutineContext.ensureActive()
            FileOutputStream(tempFile).use { fos ->
                pdfDocument.writeTo(fos)
                fos.fd.sync()
            }
        } catch (t: Throwable) {
            tempFile.delete()
            pdfDocument.close()
            return@withContext Result.failure(t)
        }
        pdfDocument.close()

        // Verify generated PDF is non-empty and readable via PdfRenderer
        val verifiedCount = verifyPdfAndGetPageCount(tempFile)
        if (verifiedCount <= 0 || tempFile.length() <= 0L) {
            tempFile.delete()
            return@withContext Result.failure(IllegalStateException("Generated PDF failed verification."))
        }

        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        val thumbPath = generatePdfThumbnail(context, targetFile)

        Result.success(
            PdfCreationResult(
                file = targetFile,
                displayName = finalDisplayName,
                pageCount = verifiedCount,
                fileSizeBytes = targetFile.length(),
                thumbnailPath = thumbPath
            )
        )
    }

    private fun resolvePageDimensions(
        pageSize: PageSizeOption,
        orientation: PageOrientation,
        bitmapW: Int,
        bitmapH: Int
    ): Pair<Int, Int> {
        if (pageSize == PageSizeOption.ORIGINAL) {
            val baseW = 595f
            val aspect = bitmapH.toFloat() / bitmapW.toFloat().coerceAtLeast(1f)
            val calcH = (baseW * aspect).roundToInt().coerceIn(200, 2400)
            return if (orientation == PageOrientation.LANDSCAPE && calcH > baseW.roundToInt()) {
                calcH to baseW.roundToInt()
            } else {
                baseW.roundToInt() to calcH
            }
        }

        val w = pageSize.widthPt
        val h = pageSize.heightPt
        return if (orientation == PageOrientation.LANDSCAPE) {
            maxOf(w, h) to minOf(w, h)
        } else {
            minOf(w, h) to maxOf(w, h)
        }
    }

    private fun computeFitRect(
        srcW: Float,
        srcH: Float,
        bounds: RectF,
        fitMode: ImageFitMode
    ): RectF {
        val availW = bounds.width()
        val availH = bounds.height()
        // Never stretch or distort aspect ratio
        val scale = when (fitMode) {
            ImageFitMode.FIT_TO_PAGE, ImageFitMode.PRESERVE_ASPECT -> min(availW / srcW, availH / srcH)
            ImageFitMode.FILL_WITH_MARGINS -> min(availW / srcW, availH / srcH) * 0.94f
        }
        val drawW = srcW * scale
        val drawH = srcH * scale
        val left = bounds.left + (availW - drawW) / 2f
        val top = bounds.top + (availH - drawH) / 2f
        return RectF(left, top, left + drawW, top + drawH)
    }

    private fun downscaleForPdfCanvas(bitmap: Bitmap, jpegQuality: Int): Bitmap {
        // Re-encode at chosen JPEG quality only when quality < 90 to respect compact compression setting
        if (jpegQuality >= 90) return bitmap
        val baos = java.io.ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
        val bytes = baos.toByteArray()
        return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: bitmap
    }

    fun verifyPdfAndGetPageCount(file: File): Int {
        if (!file.exists() || file.length() == 0L) return 0
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        }.getOrDefault(0)
    }

    fun generatePdfThumbnail(context: Context, pdfFile: File): String? {
        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val targetW = 320
                        val targetH = ((page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)) * targetW)
                            .roundToInt().coerceIn(120, 520)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val outFile = File(
                            thumbnailsDirectory(context),
                            "thumb_${pdfFile.nameWithoutExtension}_${System.currentTimeMillis()}.png"
                        )
                        FileOutputStream(outFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
                        }
                        bmp.recycle()
                        outFile.absolutePath
                    }
                }
            }
        }.getOrNull()
    }
}
