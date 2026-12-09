package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.model.PageSizeOption
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

enum class OverlayToolType { PEN, HIGHLIGHT, TEXT, STAMP, SIGNATURE, RECTANGLE, CIRCLE }

data class PageAnnotationOverlay(
    val tool: OverlayToolType,
    val colorInt: Int,
    val strokeWidthNorm: Float = 0.006f,
    val normalizedPoints: List<Pair<Float, Float>> = emptyList(),
    val text: String = "",
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.5f,
    val wNorm: Float = 0.25f,
    val hNorm: Float = 0.1f,
    val imagePath: String? = null
)

object PdfAdvancedEngine {

    suspend fun lockPdfWithPassword(
        context: Context,
        sourceFile: File,
        password: String,
        outputBaseName: String
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(password.length >= 4) { "Password must be at least 4 characters." }
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_lock_${System.currentTimeMillis()}.pdf")

            val pageCount = PDDocument.load(sourceFile).use { doc ->
                val ap = AccessPermission()
                val policy = StandardProtectionPolicy(password, password, ap).apply {
                    encryptionKeyLength = 128
                    permissions = ap
                }
                doc.protect(policy)
                doc.save(tempFile)
                doc.numberOfPages
            }

            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            PdfCreationResult(
                file = targetFile,
                displayName = displayName,
                pageCount = pageCount.coerceAtLeast(1),
                fileSizeBytes = targetFile.length(),
                thumbnailPath = null
            )
        }
    }

    suspend fun unlockPdfWithPassword(
        context: Context,
        sourceFile: File,
        password: String,
        outputBaseName: String
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_unlock_${System.currentTimeMillis()}.pdf")

            PDDocument.load(sourceFile, password).use { doc ->
                doc.isAllSecurityToBeRemoved = true
                doc.save(tempFile)
            }

            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun textToPdf(
        context: Context,
        title: String,
        bodyText: String,
        outputBaseName: String,
        pageSize: PageSizeOption = PageSizeOption.A4
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(bodyText.isNotBlank()) { "Enter some text to convert into a PDF." }
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_txt_${System.currentTimeMillis()}.pdf")

            val pageW = if (pageSize == PageSizeOption.LETTER) 612 else 595
            val pageH = if (pageSize == PageSizeOption.LETTER) 792 else 842
            val margin = 44f
            val contentW = (pageW - margin * 2).roundToInt()

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C92B72")
                textSize = 18f
                isFakeBoldText = true
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#24212A")
                textSize = 12f
            }

            val fullContent = if (title.isNotBlank()) "$title\n\n$bodyText" else bodyText
            val layout = StaticLayout.Builder
                .obtain(fullContent, 0, fullContent.length, bodyPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.15f)
                .build()

            val pdfDoc = PdfDocument()
            try {
                val maxLineH = (pageH - margin * 2 - 28f).roundToInt()
                var startLine = 0
                var pageNumber = 1
                while (startLine < layout.lineCount) {
                    coroutineContext.ensureActive()
                    val startY = layout.getLineTop(startLine)
                    var endLine = startLine
                    while (endLine < layout.lineCount && layout.getLineBottom(endLine) - startY <= maxLineH) {
                        endLine++
                    }
                    if (endLine == startLine) endLine = startLine + 1

                    val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
                    val page = pdfDoc.startPage(info)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    if (pageNumber == 1 && title.isNotBlank()) {
                        canvas.drawText(title.take(64), margin, margin + 12f, titlePaint)
                    }

                    canvas.save()
                    val clipBottom = margin + (layout.getLineBottom(endLine - 1) - startY) + 4f
                    canvas.clipRect(margin, margin, pageW - margin, clipBottom.coerceAtMost(pageH - margin))
                    canvas.translate(margin, margin - startY)
                    layout.draw(canvas)
                    canvas.restore()

                    pdfDoc.finishPage(page)
                    startLine = endLine
                    pageNumber++
                }
                FileOutputStream(tempFile).use { fos -> pdfDoc.writeTo(fos) }
            } finally {
                pdfDoc.close()
            }

            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun officeOrTextUriToPdf(
        context: Context,
        uri: Uri,
        outputBaseName: String
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        val rawName = queryName(context, uri) ?: "Document"
        val lower = rawName.lowercase()
        val extracted = runCatching {
            when {
                lower.endsWith(".docx") -> extractDocxXmlText(context, uri)
                lower.endsWith(".pptx") -> extractPptxXmlText(context, uri)
                lower.endsWith(".xlsx") -> extractXlsxXmlText(context, uri)
                else -> context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }
        }.getOrElse {
            return@withContext Result.failure(IllegalArgumentException("Could not read file text: ${it.message}"))
        }

        if (extracted.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Could not extract readable text from $rawName. Supported: TXT, CSV, HTML, DOCX, XLSX, PPTX.")
            )
        }
        textToPdf(
            context = context,
            title = rawName,
            bodyText = extracted,
            outputBaseName = outputBaseName
        )
    }

    suspend fun bitmapsToPdf(
        context: Context,
        bitmaps: List<Bitmap>,
        outputBaseName: String
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(bitmaps.isNotEmpty()) { "No rendered content available." }
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_web_${System.currentTimeMillis()}.pdf")
            val pdfDoc = PdfDocument()
            try {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                bitmaps.forEachIndexed { idx, bmp ->
                    val info = PdfDocument.PageInfo.Builder(595, 842, idx + 1).create()
                    val page = pdfDoc.startPage(info)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    canvas.drawBitmap(bmp, null, RectF(16f, 16f, 579f, 826f), paint)
                    pdfDoc.finishPage(page)
                }
                FileOutputStream(tempFile).use { pdfDoc.writeTo(it) }
            } finally {
                pdfDoc.close()
            }
            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun pdfToImages(
        context: Context,
        sourceFile: File,
        docName: String,
        asPng: Boolean = false,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val base = docName.removeSuffix(".pdf")
            val ext = if (asPng) "png" else "jpg"
            val mime = if (asPng) "image/png" else "image/jpeg"
            val format = if (asPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            var exportedCount = 0

            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    for (i in 0 until total) {
                        coroutineContext.ensureActive()
                        onProgress(i + 1, total)
                        renderer.openPage(i).use { page ->
                            val bmpW = (page.width * 2f).roundToInt().coerceIn(400, 2200)
                            val bmpH = (page.height * 2f).roundToInt().coerceIn(400, 2800)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val fileName = "${base}_page_${i + 1}.$ext"
                            saveImageToPictures(context, bmp, fileName, mime, format)
                            bmp.recycle()
                            exportedCount++
                        }
                    }
                }
            }
            exportedCount
        }
    }

    suspend fun addBlankAndReorderPages(
        context: Context,
        sourceFile: File,
        pageTokens: List<Int>, // >= 0 = 0-based page from source, -1 = insert blank page
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(pageTokens.isNotEmpty()) { "Keep at least one page." }
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_org_${System.currentTimeMillis()}.pdf")

            val pdfDoc = PdfDocument()
            try {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageTokens.forEachIndexed { idx, token ->
                            coroutineContext.ensureActive()
                            onProgress(idx + 1, pageTokens.size)
                            if (token == -1) {
                                val info = PdfDocument.PageInfo.Builder(595, 842, idx + 1).create()
                                val page = pdfDoc.startPage(info)
                                page.canvas.drawColor(Color.WHITE)
                                pdfDoc.finishPage(page)
                            } else if (token in 0 until renderer.pageCount) {
                                renderer.openPage(token).use { page ->
                                    PdfToolsEngine.renderPagePublic(pdfDoc, page, idx + 1, 2.0f, 0, 92)
                                }
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { pdfDoc.writeTo(it) }
            } finally {
                pdfDoc.close()
            }
            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun cropPdfPages(
        context: Context,
        sourceFile: File,
        insetLeft: Float,
        insetTop: Float,
        insetRight: Float,
        insetBottom: Float,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_crop_${System.currentTimeMillis()}.pdf")

            val pdfDoc = PdfDocument()
            try {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        for (i in 0 until total) {
                            coroutineContext.ensureActive()
                            onProgress(i + 1, total)
                            renderer.openPage(i).use { page ->
                                val bw = (page.width * 2f).roundToInt().coerceIn(300, 2200)
                                val bh = (page.height * 2f).roundToInt().coerceIn(300, 2800)
                                val full = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                                full.eraseColor(Color.WHITE)
                                page.render(full, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val x0 = (insetLeft * bw).roundToInt().coerceIn(0, bw / 2 - 10)
                                val y0 = (insetTop * bh).roundToInt().coerceIn(0, bh / 2 - 10)
                                val cw = ((1f - insetLeft - insetRight) * bw).roundToInt().coerceIn(32, bw - x0)
                                val ch = ((1f - insetTop - insetBottom) * bh).roundToInt().coerceIn(32, bh - y0)

                                val outW = (cw / 2f).roundToInt().coerceAtLeast(100)
                                val outH = (ch / 2f).roundToInt().coerceAtLeast(100)
                                val info = PdfDocument.PageInfo.Builder(outW, outH, i + 1).create()
                                val outPage = pdfDoc.startPage(info)
                                val canvas = outPage.canvas
                                canvas.drawColor(Color.WHITE)
                                val srcRect = android.graphics.Rect(x0, y0, x0 + cw, y0 + ch)
                                canvas.drawBitmap(full, srcRect, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), paint)
                                pdfDoc.finishPage(outPage)
                                full.recycle()
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { pdfDoc.writeTo(it) }
            } finally {
                pdfDoc.close()
            }
            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun addWatermarkHeaderFooterNumbers(
        context: Context,
        sourceFile: File,
        watermarkText: String,
        headerText: String,
        footerText: String,
        addPageNumbers: Boolean,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_wm_${System.currentTimeMillis()}.pdf")

            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(46, 201, 43, 114)
                textSize = 42f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val hfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 60, 56, 68)
                textSize = 10f
            }
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val pdfDoc = PdfDocument()
            try {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        for (i in 0 until total) {
                            coroutineContext.ensureActive()
                            onProgress(i + 1, total)
                            renderer.openPage(i).use { page ->
                                val bw = (page.width * 2f).roundToInt().coerceIn(300, 2200)
                                val bh = (page.height * 2f).roundToInt().coerceIn(300, 2800)
                                val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val info = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                val outPage = pdfDoc.startPage(info)
                                val canvas = outPage.canvas
                                canvas.drawColor(Color.WHITE)
                                canvas.drawBitmap(bmp, null, RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()), bmpPaint)
                                bmp.recycle()

                                if (watermarkText.isNotBlank()) {
                                    canvas.save()
                                    canvas.rotate(-35f, page.width / 2f, page.height / 2f)
                                    canvas.drawText(watermarkText.take(40), page.width / 2f, page.height / 2f, wmPaint)
                                    canvas.restore()
                                }
                                if (headerText.isNotBlank()) {
                                    hfPaint.textAlign = Paint.Align.LEFT
                                    canvas.drawText(headerText.take(80), 24f, 18f, hfPaint)
                                }
                                if (footerText.isNotBlank()) {
                                    hfPaint.textAlign = Paint.Align.LEFT
                                    canvas.drawText(footerText.take(80), 24f, page.height - 12f, hfPaint)
                                }
                                if (addPageNumbers) {
                                    hfPaint.textAlign = Paint.Align.RIGHT
                                    canvas.drawText("Page ${i + 1} of $total", page.width - 24f, page.height - 12f, hfPaint)
                                }
                                pdfDoc.finishPage(outPage)
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { pdfDoc.writeTo(it) }
            } finally {
                pdfDoc.close()
            }
            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun applyAnnotationsToPdf(
        context: Context,
        sourceFile: File,
        overlaysByPage: Map<Int, List<PageAnnotationOverlay>>,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_ann_${System.currentTimeMillis()}.pdf")

            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val pdfDoc = PdfDocument()
            try {
                ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        for (i in 0 until total) {
                            coroutineContext.ensureActive()
                            onProgress(i + 1, total)
                            renderer.openPage(i).use { page ->
                                val bw = (page.width * 2f).roundToInt().coerceIn(300, 2200)
                                val bh = (page.height * 2f).roundToInt().coerceIn(300, 2800)
                                val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val info = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                val outPage = pdfDoc.startPage(info)
                                val canvas = outPage.canvas
                                canvas.drawColor(Color.WHITE)
                                val pw = page.width.toFloat()
                                val ph = page.height.toFloat()
                                canvas.drawBitmap(bmp, null, RectF(0f, 0f, pw, ph), bmpPaint)
                                bmp.recycle()

                                overlaysByPage[i]?.forEach { ov ->
                                    drawOverlayOnCanvas(canvas, pw, ph, ov)
                                }
                                pdfDoc.finishPage(outPage)
                            }
                        }
                    }
                }
                FileOutputStream(tempFile).use { pdfDoc.writeTo(it) }
            } finally {
                pdfDoc.close()
            }
            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    private fun drawOverlayOnCanvas(canvas: Canvas, w: Float, h: Float, ov: PageAnnotationOverlay) {
        when (ov.tool) {
            OverlayToolType.PEN, OverlayToolType.HIGHLIGHT -> {
                if (ov.normalizedPoints.size < 2) return
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ov.colorInt
                    alpha = if (ov.tool == OverlayToolType.HIGHLIGHT) 95 else 255
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = (ov.strokeWidthNorm * w).coerceAtLeast(2f)
                }
                val path = Path()
                ov.normalizedPoints.forEachIndexed { idx, (nx, ny) ->
                    val px = nx * w
                    val py = ny * h
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, paint)
            }
            OverlayToolType.TEXT -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ov.colorInt
                    textSize = (w * 0.03f).coerceIn(11f, 28f)
                    isFakeBoldText = true
                }
                canvas.drawText(ov.text, ov.xNorm * w, ov.yNorm * h, paint)
            }
            OverlayToolType.STAMP -> {
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ov.colorInt
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                }
                val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ov.colorInt
                    textSize = (w * 0.032f).coerceIn(12f, 24f)
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                val left = ov.xNorm * w - (ov.wNorm * w) / 2f
                val top = ov.yNorm * h - (ov.hNorm * h) / 2f
                val rect = RectF(left, top, left + ov.wNorm * w, top + ov.hNorm * h)
                canvas.drawRoundRect(rect, 8f, 8f, boxPaint)
                canvas.drawText(ov.text, rect.centerX(), rect.centerY() + txtPaint.textSize * 0.35f, txtPaint)
            }
            OverlayToolType.RECTANGLE -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ov.colorInt
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                }
                val left = ov.xNorm * w - (ov.wNorm * w) / 2f
                val top = ov.yNorm * h - (ov.hNorm * h) / 2f
                canvas.drawRect(left, top, left + ov.wNorm * w, top + ov.hNorm * h, p)
            }
            OverlayToolType.CIRCLE -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ov.colorInt
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                }
                val r = (ov.wNorm * w) / 2f
                canvas.drawCircle(ov.xNorm * w, ov.yNorm * h, r, p)
            }
            OverlayToolType.SIGNATURE -> {
                val path = ov.imagePath ?: return
                val sigBmp = ImageProcessor.decodeSampledBitmapFromFile(path, 600) ?: return
                val left = ov.xNorm * w - (ov.wNorm * w) / 2f
                val top = ov.yNorm * h - (ov.hNorm * h) / 2f
                val rect = RectF(left, top, left + ov.wNorm * w, top + ov.hNorm * h)
                canvas.drawBitmap(sigBmp, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                sigBmp.recycle()
            }
        }
    }

    suspend fun compressToTargetKb(
        context: Context,
        sourceFile: File,
        targetKb: Int,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val targetBytes = targetKb.coerceAtLeast(30) * 1024L
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            var bestFile: File? = null

            val presets = listOf(
                1.4f to 76,
                1.15f to 62,
                0.95f to 48,
                0.75f to 36,
                0.6f to 26
            )

            for ((attemptIdx, pair) in presets.withIndex()) {
                coroutineContext.ensureActive()
                onProgress(attemptIdx + 1, presets.size)
                val (scale, q) = pair
                val candidate = File(outDir, ".tmp_target_${System.currentTimeMillis()}_$attemptIdx.pdf")
                val doc = PdfDocument()
                try {
                    ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { page ->
                                    PdfToolsEngine.renderPagePublic(doc, page, i + 1, scale, 0, q)
                                }
                            }
                        }
                    }
                    FileOutputStream(candidate).use { doc.writeTo(it) }
                } finally {
                    doc.close()
                }
                bestFile?.delete()
                bestFile = candidate
                if (candidate.length() <= targetBytes) break
            }

            val finalTemp = bestFile ?: throw IllegalStateException("Compression failed.")
            PdfToolsEngine.finalizeExternalTempFile(context, finalTemp, targetFile, displayName)
        }
    }

    suspend fun searchPdfTextPages(file: File, query: String): List<Int> = withContext(Dispatchers.IO) {
        val needle = query.trim()
        if (needle.isEmpty()) return@withContext emptyList()
        runCatching {
            PDDocument.load(file).use { doc ->
                val matches = mutableListOf<Int>()
                val stripper = PDFTextStripper()
                for (pageNum in 1..doc.numberOfPages) {
                    stripper.startPage = pageNum
                    stripper.endPage = pageNum
                    val txt = stripper.getText(doc)
                    if (txt.contains(needle, ignoreCase = true)) {
                        matches += pageNum
                    }
                }
                matches
            }
        }.getOrDefault(emptyList())
    }

    fun printPdfDocument(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                runCatching {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure {
                    callback.onWriteFailed(it.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    private fun saveImageToPictures(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        mimeType: String,
        format: Bitmap.CompressFormat
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PinkoraPDF")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(format, 92, out)
                }
                return
            }
        }
        val fallbackDir = File(context.filesDir, "exported_images").apply { if (!exists()) mkdirs() }
        FileOutputStream(File(fallbackDir, fileName)).use { out ->
            bitmap.compress(format, 92, out)
        }
    }

    private fun extractDocxXmlText(context: Context, uri: Uri): String =
        extractZipXmlText(context, uri, entryMatcher = { it == "word/document.xml" }, tagName = "w:t")

    private fun extractPptxXmlText(context: Context, uri: Uri): String =
        extractZipXmlText(context, uri, entryMatcher = { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }, tagName = "a:t")

    private fun extractXlsxXmlText(context: Context, uri: Uri): String =
        extractZipXmlText(context, uri, entryMatcher = { it == "xl/sharedStrings.xml" }, tagName = "t")

    private fun extractZipXmlText(
        context: Context,
        uri: Uri,
        entryMatcher: (String) -> Boolean,
        tagName: String
    ): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entryMatcher(entry.name)) {
                        val bytes = ByteArrayOutputStream()
                        zis.copyTo(bytes)
                        val factory = XmlPullParserFactory.newInstance()
                        val parser = factory.newPullParser()
                        parser.setInput(bytes.toByteArray().inputStream(), "UTF-8")
                        var event = parser.eventType
                        while (event != XmlPullParser.END_DOCUMENT) {
                            if (event == XmlPullParser.START_TAG && parser.name == tagName) {
                                sb.append(parser.nextText()).append(' ')
                            } else if (event == XmlPullParser.END_TAG && (parser.name == "w:p" || parser.name == "a:p" || parser.name == "si")) {
                                sb.append('\n')
                            }
                            event = parser.next()
                        }
                        sb.append("\n")
                    }
                    entry = zis.nextEntry
                }
            }
        }
        return sb.toString().trim()
    }

    private fun queryName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
