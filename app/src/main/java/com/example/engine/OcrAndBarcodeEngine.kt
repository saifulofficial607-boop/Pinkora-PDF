package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.model.OcrLanguage
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

data class BarcodeScanItem(
    val rawValue: String,
    val displayValue: String,
    val formatLabel: String
)

object OcrAndBarcodeEngine {

    suspend fun extractTextFromBitmap(
        bitmap: Bitmap,
        ocrLang: OcrLanguage = OcrLanguage.ENGLISH
    ): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val recognizer = when (ocrLang) {
                OcrLanguage.HINDI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
                OcrLanguage.ENGLISH, OcrLanguage.BENGALI ->
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            }
            val result = recognizer.use { client -> client.process(image).await() }
            var extracted = result.text.trim()
            if (extracted.isBlank() && ocrLang == OcrLanguage.BENGALI) {
                // Fallback secondary script pass if mixed Indic/Devanagari characters present
                val alt = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
                extracted = alt.use { it.process(image).await().text.trim() }
            }
            extracted
        }
    }

    suspend fun extractTextFromPdf(
        context: Context,
        pdfFile: File,
        ocrLang: OcrLanguage = OcrLanguage.ENGLISH,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists() && pdfFile.length() > 0) { "PDF file is unavailable." }

            // First try fast embedded PDF text extraction via PDFBox
            val embeddedText = runCatching {
                PDDocument.load(pdfFile).use { doc ->
                    PDFTextStripper().getText(doc).trim()
                }
            }.getOrDefault("")

            if (embeddedText.length >= 20) {
                onProgress(1, 1)
                return@runCatching embeddedText
            }

            // Otherwise render each page and run on-device ML Kit OCR
            val sb = StringBuilder()
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    require(total > 0) { "PDF has no pages." }
                    for (i in 0 until total) {
                        coroutineContext.ensureActive()
                        onProgress(i + 1, total)
                        renderer.openPage(i).use { page ->
                            val bmpW = (page.width * 2f).roundToInt().coerceIn(400, 1800)
                            val bmpH = (page.height * 2f).roundToInt().coerceIn(400, 2400)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val pageText = extractTextFromBitmap(bmp, ocrLang).getOrDefault("")
                            bmp.recycle()
                            if (pageText.isNotBlank()) {
                                if (sb.isNotEmpty()) sb.append("\n\n")
                                sb.append("--- Page ${i + 1} ---\n")
                                sb.append(pageText)
                            }
                        }
                    }
                }
            }
            sb.toString().ifBlank { "No recognizable text found in this document." }
        }
    }

    suspend fun createSearchablePdf(
        context: Context,
        sourceFile: File,
        ocrLang: OcrLanguage,
        outputBaseName: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<PdfCreationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = PdfCreationEngine.pdfsDirectory(context)
            val (targetFile, displayName) = PdfCreationEngine.resolveUniquePdfFile(outDir, outputBaseName)
            val tempFile = File(outDir, ".tmp_ocr_${System.currentTimeMillis()}.pdf")

            val pageTexts = mutableListOf<String>()
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    for (i in 0 until total) {
                        coroutineContext.ensureActive()
                        onProgress(i + 1, total)
                        renderer.openPage(i).use { page ->
                            val bmpW = (page.width * 2f).roundToInt().coerceIn(400, 1800)
                            val bmpH = (page.height * 2f).roundToInt().coerceIn(400, 2400)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pageTexts += extractTextFromBitmap(bmp, ocrLang).getOrDefault("")
                            bmp.recycle()
                        }
                    }
                }
            }

            PDDocument.load(sourceFile).use { doc ->
                val count = doc.numberOfPages
                for (i in 0 until count) {
                    val text = pageTexts.getOrNull(i).orEmpty()
                        .replace(Regex("[^\\x20-\\x7E\\n]"), " ")
                        .trim()
                    if (text.isBlank()) continue
                    val page = doc.getPage(i)
                    val h = page.mediaBox?.height ?: 842f
                    PDPageContentStream(
                        doc,
                        page,
                        PDPageContentStream.AppendMode.APPEND,
                        true,
                        true
                    ).use { cs ->
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, 10f)
                        cs.setRenderingMode(RenderingMode.NEITHER)
                        cs.newLineAtOffset(24f, h - 36f)
                        text.lines().take(55).forEach { line ->
                            val safe = line.take(90)
                            if (safe.isNotBlank()) {
                                runCatching {
                                    cs.showText(safe)
                                    cs.newLineAtOffset(0f, -12f)
                                }
                            }
                        }
                        cs.endText()
                    }
                }
                doc.save(tempFile)
            }

            PdfToolsEngine.finalizeExternalTempFile(context, tempFile, targetFile, displayName)
        }
    }

    suspend fun scanBarcodes(bitmap: Bitmap): Result<List<BarcodeScanItem>> = withContext(Dispatchers.Default) {
        runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val scanner = BarcodeScanning.getClient()
            val items = scanner.use { it.process(image).await() }
            items.mapNotNull { b ->
                val raw = b.rawValue ?: return@mapNotNull null
                BarcodeScanItem(
                    rawValue = raw,
                    displayValue = b.displayValue ?: raw,
                    formatLabel = formatName(b.format)
                )
            }
        }
    }

    private fun formatName(format: Int): String = when (format) {
        Barcode.FORMAT_QR_CODE -> "QR Code"
        Barcode.FORMAT_CODE_128 -> "Code 128"
        Barcode.FORMAT_EAN_13 -> "EAN-13"
        Barcode.FORMAT_UPC_A -> "UPC-A"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
        else -> "Barcode"
    }
}
