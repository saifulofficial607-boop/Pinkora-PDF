package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.camera.core.ImageProxy
import androidx.exifinterface.media.ExifInterface
import com.example.model.CropQuad
import com.example.model.EditablePage
import com.example.model.NormalizedPoint
import com.example.model.ResizePreset
import com.example.model.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageProcessor {

    private fun originalsDir(context: Context): File =
        File(context.filesDir, "originals").apply { if (!exists()) mkdirs() }

    suspend fun cacheOriginalImage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = decodeSampledBitmapFromUri(context, uri, maxDim = 2800) ?: return@withContext null
            val outFile = File(originalsDir(context), "src_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 95, fos)
            }
            decoded.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    fun cleanupUnusedOriginals(context: Context, activePaths: Set<String>) {
        val dir = originalsDir(context)
        dir.listFiles()?.forEach { file ->
            if (file.absolutePath !in activePaths &&
                System.currentTimeMillis() - file.lastModified() > 24 * 60 * 60 * 1000L
            ) {
                file.delete()
            }
        }
    }

    fun decodeSampledBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 2400): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim, maxDim)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val exifRotation = readExifRotation(context, uri)
        return if (exifRotation != 0) {
            val rotated = rotateBitmap(raw, exifRotation)
            if (rotated !== raw) raw.recycle()
            rotated
        } else {
            raw
        }
    }

    fun decodeSampledBitmapFromFile(path: String, maxDim: Int = 2400): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim, maxDim)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    private fun readExifRotation(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val normalized = ((degrees % 360) + 360) % 360
        if (normalized == 0) return source
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /**
     * Fast live CameraX YUV_420_888 edge detection on a subsampled luminance plane (~140-180px),
     * avoiding full RGB Bitmap allocations on the live analysis stream.
     */
    fun detectQuadFromImageProxy(imageProxy: ImageProxy): CropQuad? {
        val yPlane = imageProxy.planes.firstOrNull() ?: return null
        val yBuffer = yPlane.buffer
        val rowStride = yPlane.rowStride
        val pixelStride = yPlane.pixelStride
        val srcW = imageProxy.width
        val srcH = imageProxy.height
        if (srcW < 32 || srcH < 32) return null

        val targetMax = 150f
        val step = max(1, (max(srcW, srcH) / targetMax).roundToInt())
        val w = (srcW / step).coerceAtLeast(16)
        val h = (srcH / step).coerceAtLeast(16)

        val rawLum = FloatArray(w * h)
        for (y in 0 until h) {
            val srcY = (y * step).coerceIn(0, srcH - 1)
            val rowOffset = srcY * rowStride
            for (x in 0 until w) {
                val srcX = (x * step).coerceIn(0, srcW - 1)
                val idx = rowOffset + srcX * pixelStride
                rawLum[y * w + x] = if (idx < yBuffer.limit()) (yBuffer.get(idx).toInt() and 0xFF).toFloat() else 128f
            }
        }

        val rotDeg = ((imageProxy.imageInfo.rotationDegrees % 360) + 360) % 360
        val (rotW, rotH, rotLum) = when (rotDeg) {
            90 -> {
                val out = FloatArray(w * h)
                for (y in 0 until h) for (x in 0 until w) {
                    out[x * h + (h - 1 - y)] = rawLum[y * w + x]
                }
                Triple(h, w, out)
            }
            180 -> {
                val out = FloatArray(w * h)
                for (y in 0 until h) for (x in 0 until w) {
                    out[(h - 1 - y) * w + (w - 1 - x)] = rawLum[y * w + x]
                }
                Triple(w, h, out)
            }
            270 -> {
                val out = FloatArray(w * h)
                for (y in 0 until h) for (x in 0 until w) {
                    out[(w - 1 - x) * h + y] = rawLum[y * w + x]
                }
                Triple(h, w, out)
            }
            else -> Triple(w, h, rawLum)
        }

        return detectQuadFromLuminance(rotLum, rotW, rotH, defaultInset = false)
    }

    fun isQuadStable(prev: CropQuad?, curr: CropQuad?): Boolean {
        if (prev == null || curr == null) return false
        val tol = 0.032f
        return abs(prev.topLeft.x - curr.topLeft.x) < tol &&
            abs(prev.topLeft.y - curr.topLeft.y) < tol &&
            abs(prev.topRight.x - curr.topRight.x) < tol &&
            abs(prev.topRight.y - curr.topRight.y) < tol &&
            abs(prev.bottomRight.x - curr.bottomRight.x) < tol &&
            abs(prev.bottomRight.y - curr.bottomRight.y) < tol &&
            abs(prev.bottomLeft.x - curr.bottomLeft.x) < tol &&
            abs(prev.bottomLeft.y - curr.bottomLeft.y) < tol
    }

    suspend fun detectDocumentQuad(
        context: Context,
        page: EditablePage
    ): CropQuad = withContext(Dispatchers.Default) {
        val base = loadRotatedBase(context, page, maxDim = 800) ?: return@withContext CropQuad.full()
        try {
            detectQuadFromBitmap(base)
        } finally {
            base.recycle()
        }
    }

    fun detectQuadFromBitmap(bitmap: Bitmap): CropQuad {
        val targetSize = 200
        val scale = targetSize.toFloat() / max(bitmap.width, bitmap.height).coerceAtLeast(1)
        val w = (bitmap.width * scale).roundToInt().coerceIn(32, targetSize)
        val h = (bitmap.height * scale).roundToInt().coerceIn(32, targetSize)
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
        try {
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            val lum = FloatArray(w * h)
            for (i in pixels.indices) {
                val c = pixels[i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                lum[i] = 0.299f * r + 0.587f * g + 0.114f * b
            }
            return detectQuadFromLuminance(lum, w, h, defaultInset = true)
                ?: CropQuad(
                    topLeft = NormalizedPoint(0.05f, 0.05f),
                    topRight = NormalizedPoint(0.95f, 0.05f),
                    bottomRight = NormalizedPoint(0.95f, 0.95f),
                    bottomLeft = NormalizedPoint(0.05f, 0.95f)
                )
        } finally {
            small.recycle()
        }
    }

    private fun detectQuadFromLuminance(
        lum: FloatArray,
        w: Int,
        h: Int,
        defaultInset: Boolean
    ): CropQuad? {
        // 3x3 slight smoothing to ignore paper grain/noise before Sobel edge detection
        val smooth = FloatArray(w * h)
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val sum = lum[(y - 1) * w + x] + lum[(y + 1) * w + x] +
                    lum[y * w + (x - 1)] + lum[y * w + (x + 1)] + 2f * lum[y * w + x]
                smooth[y * w + x] = sum / 6f
            }
        }

        val edges = FloatArray(w * h)
        var maxEdge = 1f
        for (y in 2 until h - 2) {
            for (x in 2 until w - 2) {
                val idx = y * w + x
                val gx = -smooth[(y - 1) * w + (x - 1)] + smooth[(y - 1) * w + (x + 1)] -
                    2f * smooth[y * w + (x - 1)] + 2f * smooth[y * w + (x + 1)] -
                    smooth[(y + 1) * w + (x - 1)] + smooth[(y + 1) * w + (x + 1)]
                val gy = -smooth[(y - 1) * w + (x - 1)] - 2f * smooth[(y - 1) * w + x] - smooth[(y - 1) * w + (x + 1)] +
                    smooth[(y + 1) * w + (x - 1)] + 2f * smooth[(y + 1) * w + x] + smooth[(y + 1) * w + (x + 1)]
                val mag = hypot(gx, gy)
                edges[idx] = mag
                if (mag > maxEdge) maxEdge = mag
            }
        }

        if (maxEdge < 28f) {
            return if (defaultInset) CropQuad(
                NormalizedPoint(0.05f, 0.05f),
                NormalizedPoint(0.95f, 0.05f),
                NormalizedPoint(0.95f, 0.95f),
                NormalizedPoint(0.05f, 0.95f)
            ) else null
        }

        val threshold = maxEdge * 0.28f
        var bestTlScore = Float.MAX_VALUE
        var bestTrScore = Float.MAX_VALUE
        var bestBrScore = -Float.MAX_VALUE
        var bestBlScore = Float.MAX_VALUE

        var tl = NormalizedPoint(0.06f, 0.06f)
        var tr = NormalizedPoint(0.94f, 0.06f)
        var br = NormalizedPoint(0.94f, 0.94f)
        var bl = NormalizedPoint(0.06f, 0.94f)
        var foundCount = 0

        val marginX = max(3, (w * 0.03f).roundToInt())
        val marginY = max(3, (h * 0.03f).roundToInt())

        for (y in marginY until h - marginY) {
            for (x in marginX until w - marginX) {
                if (edges[y * w + x] >= threshold) {
                    foundCount++
                    val nx = x.toFloat() / (w - 1)
                    val ny = y.toFloat() / (h - 1)

                    val sTl = nx + ny
                    if (sTl < bestTlScore) {
                        bestTlScore = sTl
                        tl = NormalizedPoint(nx, ny)
                    }
                    val sTr = (1f - nx) + ny
                    if (sTr < bestTrScore) {
                        bestTrScore = sTr
                        tr = NormalizedPoint(nx, ny)
                    }
                    val sBr = nx + ny
                    if (sBr > bestBrScore) {
                        bestBrScore = sBr
                        br = NormalizedPoint(nx, ny)
                    }
                    val sBl = nx + (1f - ny)
                    if (sBl < bestBlScore) {
                        bestBlScore = sBl
                        bl = NormalizedPoint(nx, ny)
                    }
                }
            }
        }

        if (foundCount < 28) {
            return if (defaultInset) CropQuad(
                NormalizedPoint(0.05f, 0.05f),
                NormalizedPoint(0.95f, 0.05f),
                NormalizedPoint(0.95f, 0.95f),
                NormalizedPoint(0.05f, 0.95f)
            ) else null
        }

        val topWidth = hypot(tr.x - tl.x, tr.y - tl.y)
        val bottomWidth = hypot(br.x - bl.x, br.y - bl.y)
        val leftHeight = hypot(bl.x - tl.x, bl.y - tl.y)
        val rightHeight = hypot(br.x - tr.x, br.y - tr.y)

        val validGeometry = topWidth in 0.25f..0.98f &&
            bottomWidth in 0.25f..0.98f &&
            leftHeight in 0.25f..0.98f &&
            rightHeight in 0.25f..0.98f &&
            tl.x < tr.x && bl.x < br.x && tl.y < bl.y && tr.y < br.y

        return if (validGeometry) {
            CropQuad(tl, tr, br, bl)
        } else if (defaultInset) {
            CropQuad(
                NormalizedPoint(0.05f, 0.05f),
                NormalizedPoint(0.95f, 0.05f),
                NormalizedPoint(0.95f, 0.95f),
                NormalizedPoint(0.05f, 0.95f)
            )
        } else null
    }

    fun warpQuad(source: Bitmap, quad: CropQuad): Bitmap {
        if (quad.isFullImage()) return source

        val w = source.width.toFloat()
        val h = source.height.toFloat()

        val tlX = (quad.topLeft.x * w).coerceIn(0f, w)
        val tlY = (quad.topLeft.y * h).coerceIn(0f, h)
        val trX = (quad.topRight.x * w).coerceIn(0f, w)
        val trY = (quad.topRight.y * h).coerceIn(0f, h)
        val brX = (quad.bottomRight.x * w).coerceIn(0f, w)
        val brY = (quad.bottomRight.y * h).coerceIn(0f, h)
        val blX = (quad.bottomLeft.x * w).coerceIn(0f, w)
        val blY = (quad.bottomLeft.y * h).coerceIn(0f, h)

        val topW = hypot(trX - tlX, trY - tlY)
        val botW = hypot(brX - blX, brY - blY)
        val leftH = hypot(blX - tlX, blY - tlY)
        val rightH = hypot(brX - trX, brY - trY)

        val dstW = max(topW, botW).roundToInt().coerceAtLeast(32)
        val dstH = max(leftH, rightH).roundToInt().coerceAtLeast(32)

        val srcPts = floatArrayOf(tlX, tlY, trX, trY, brX, brY, blX, blY)
        val dstPts = floatArrayOf(
            0f, 0f,
            dstW.toFloat(), 0f,
            dstW.toFloat(), dstH.toFloat(),
            0f, dstH.toFloat()
        )

        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
        if (!ok) return source

        val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return out
    }

    fun resizeBitmap(source: Bitmap, maxEdgePx: Int): Bitmap {
        if (maxEdgePx <= 0) return source
        val longest = max(source.width, source.height)
        if (longest <= maxEdgePx) return source
        val ratio = maxEdgePx.toFloat() / longest
        val newW = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    fun applyFilter(source: Bitmap, filter: ScanFilter): Bitmap {
        return when (filter) {
            ScanFilter.ORIGINAL_COLOR -> source
            ScanFilter.MAGIC_COLOR -> applyMagicColor(source)
            ScanFilter.GRAYSCALE -> applyColorMatrix(source, ColorMatrix().apply { setSaturation(0f) })
            ScanFilter.BLACK_AND_WHITE -> applyAdaptiveThresholdBw(source)
            ScanFilter.LIGHTEN -> applyColorMatrix(source, lightenMatrix())
            ScanFilter.REMOVE_SHADOW -> removeShadows(source)
            ScanFilter.SHARPEN_DENOISE -> applySharpen(source)
        }
    }

    fun applyBrightnessContrast(source: Bitmap, brightness: Float, contrast: Float): Bitmap {
        if (abs(brightness) < 0.01f && abs(contrast - 1f) < 0.01f) return source
        val translate = (-0.5f * contrast + 0.5f) * 255f + (brightness * 255f)
        val cm = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        return applyColorMatrix(source, cm)
    }

    private fun applyColorMatrix(source: Bitmap, matrix: ColorMatrix): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun lightenMatrix(): ColorMatrix {
        val contrast = 1.12f
        val translate = 26f
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /**
     * CamScanner-style Magic Color: removes uneven shadow illumination via smooth background normalization,
     * boosts saturation slightly and lifts paper highlights while keeping dark text razor-sharp.
     */
    private fun applyMagicColor(source: Bitmap): Bitmap {
        val deshadowed = removeShadows(source)
        val sat = ColorMatrix().apply { setSaturation(1.25f) }
        val contrast = 1.28f
        val translate = (-0.5f * contrast + 0.5f) * 255f + 10f
        sat.postConcat(
            ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        val result = applyColorMatrix(deshadowed, sat)
        if (deshadowed !== source) deshadowed.recycle()
        return result
    }

    /**
     * Fast local illumination normalization: estimates paper lighting on a 1/12th grid (taking 90th percentile/max
     * luminance per coarse cell + bilinear upsample) and divides RGB channels cleanly to erase shadows.
     */
    private fun removeShadows(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val bgW = max(12, w / 24)
        val bgH = max(12, h / 24)
        val coarse = Bitmap.createScaledBitmap(source, bgW, bgH, true)
        val coarsePixels = IntArray(bgW * bgH)
        coarse.getPixels(coarsePixels, 0, bgW, 0, 0, bgW, bgH)
        coarse.recycle()

        // Dilate 3x3 on coarse grid so foreground dark ink doesn't pull down illumination estimate
        val dilated = IntArray(bgW * bgH)
        for (y in 0 until bgH) {
            for (x in 0 until bgW) {
                var maxR = 0
                var maxG = 0
                var maxB = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val ny = (y + dy).coerceIn(0, bgH - 1)
                        val nx = (x + dx).coerceIn(0, bgW - 1)
                        val c = coarsePixels[ny * bgW + nx]
                        val r = (c shr 16) and 0xFF
                        val g = (c shr 8) and 0xFF
                        val b = c and 0xFF
                        if (r > maxR) maxR = r
                        if (g > maxG) maxG = g
                        if (b > maxB) maxB = b
                    }
                }
                dilated[y * bgW + x] = (0xFF shl 24) or (maxR shl 16) or (maxG shl 8) or maxB
            }
        }
        val bgSmall = Bitmap.createBitmap(dilated, bgW, bgH, Bitmap.Config.ARGB_8888)
        val bgFull = Bitmap.createScaledBitmap(bgSmall, w, h, true)
        bgSmall.recycle()

        val srcPixels = IntArray(w * h)
        val bgPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        bgFull.getPixels(bgPixels, 0, w, 0, 0, w, h)
        bgFull.recycle()

        val outPixels = IntArray(w * h)
        for (i in srcPixels.indices) {
            val sc = srcPixels[i]
            val bc = bgPixels[i]
            val sr = (sc shr 16) and 0xFF
            val sg = (sc shr 8) and 0xFF
            val sb = sc and 0xFF

            val br = max(48, (bc shr 16) and 0xFF)
            val bg = max(48, (bc shr 8) and 0xFF)
            val bb = max(48, bc and 0xFF)

            val nr = min(255, (sr * 250) / br)
            val ng = min(255, (sg * 250) / bg)
            val nb = min(255, (sb * 250) / bb)
            outPixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applySharpen(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val out = src.copyOf()

        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                val c = src[idx]
                val u = src[(y - 1) * w + x]
                val d = src[(y + 1) * w + x]
                val l = src[y * w + (x - 1)]
                val r = src[y * w + (x + 1)]

                val sr = (((c shr 16) and 0xFF) * 5 -
                    ((u shr 16) and 0xFF) - ((d shr 16) and 0xFF) -
                    ((l shr 16) and 0xFF) - ((r shr 16) and 0xFF)).coerceIn(0, 255)
                val sg = (((c shr 8) and 0xFF) * 5 -
                    ((u shr 8) and 0xFF) - ((d shr 8) and 0xFF) -
                    ((l shr 8) and 0xFF) - ((r shr 8) and 0xFF)).coerceIn(0, 255)
                val sb = ((c and 0xFF) * 5 -
                    (u and 0xFF) - (d and 0xFF) - (l and 0xFF) - (r and 0xFF)).coerceIn(0, 255)
                out[idx] = (0xFF shl 24) or (sr shl 16) or (sg shl 8) or sb
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyAdaptiveThresholdBw(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = IntArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            lum[i] = (77 * r + 150 * g + 29 * b) shr 8
        }

        val integral = LongArray((w + 1) * (h + 1))
        val stride = w + 1
        for (y in 0 until h) {
            var rowSum = 0L
            for (x in 0 until w) {
                rowSum += lum[y * w + x]
                integral[(y + 1) * stride + (x + 1)] = integral[y * stride + (x + 1)] + rowSum
            }
        }

        val radius = max(10, min(w, h) / 28)
        val bias = 11
        val outPixels = IntArray(w * h)

        for (y in 0 until h) {
            val y1 = max(0, y - radius)
            val y2 = min(h - 1, y + radius)
            for (x in 0 until w) {
                val x1 = max(0, x - radius)
                val x2 = min(w - 1, x + radius)
                val count = (x2 - x1 + 1) * (y2 - y1 + 1)
                val sum = integral[(y2 + 1) * stride + (x2 + 1)] -
                    integral[y1 * stride + (x2 + 1)] -
                    integral[(y2 + 1) * stride + x1] +
                    integral[y1 * stride + x1]
                val localMean = (sum / count).toInt()
                val v = lum[y * w + x]
                outPixels[y * w + x] = if (v < localMean - bias) 0xFF141218.toInt() else 0xFFFFFFFF.toInt()
            }
        }

        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Composes Front & Back ID card scans neatly stacked on a single A4 portrait sheet.
     */
    suspend fun composeIdCardSheet(
        context: Context,
        frontPath: String,
        backPath: String
    ): File = withContext(Dispatchers.Default) {
        val front = decodeSampledBitmapFromFile(frontPath, 1400)
            ?: throw IllegalStateException("Could not read front ID photo.")
        val back = decodeSampledBitmapFromFile(backPath, 1400)
            ?: throw IllegalStateException("Could not read back ID photo.")

        val sheetW = 1240
        val sheetH = 1754
        val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val padX = 120f
        val topBox = RectF(padX, 180f, sheetW - padX, 760f)
        val botBox = RectF(padX, 920f, sheetW - padX, 1500f)
        drawFitBitmap(canvas, front, topBox, paint)
        drawFitBitmap(canvas, back, botBox, paint)

        front.recycle()
        back.recycle()

        val outFile = File(originalsDir(context), "idcard_${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { fos ->
            sheet.compress(Bitmap.CompressFormat.JPEG, 94, fos)
        }
        sheet.recycle()
        outFile
    }

    /**
     * Splits a captured 2-page book spread horizontally (or vertically if tall) into two clean page files.
     */
    suspend fun splitBookSpreadFile(context: Context, sourcePath: String): Pair<File, File> =
        withContext(Dispatchers.Default) {
            val bmp = decodeSampledBitmapFromFile(sourcePath, 2400)
                ?: throw IllegalStateException("Could not read captured book spread.")
            val w = bmp.width
            val h = bmp.height
            val halfW = (w / 2).coerceAtLeast(32)
            val left = Bitmap.createBitmap(bmp, 0, 0, halfW, h)
            val right = Bitmap.createBitmap(bmp, halfW, 0, w - halfW, h)
            bmp.recycle()

            val f1 = File(originalsDir(context), "book_l_${UUID.randomUUID()}.jpg")
            val f2 = File(originalsDir(context), "book_r_${UUID.randomUUID()}.jpg")
            FileOutputStream(f1).use { left.compress(Bitmap.CompressFormat.JPEG, 94, it) }
            FileOutputStream(f2).use { right.compress(Bitmap.CompressFormat.JPEG, 94, it) }
            left.recycle()
            right.recycle()
            f1 to f2
        }

    private fun drawFitBitmap(canvas: Canvas, bmp: Bitmap, box: RectF, paint: Paint) {
        val scale = min(box.width() / bmp.width, box.height() / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = box.left + (box.width() - dw) / 2f
        val top = box.top + (box.height() - dh) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + dw, top + dh), paint)
    }

    suspend fun loadRotatedBase(
        context: Context,
        page: EditablePage,
        maxDim: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        val raw = if (!page.localOriginalPath.isNullOrBlank()) {
            decodeSampledBitmapFromFile(page.localOriginalPath, maxDim)
        } else {
            null
        } ?: decodeSampledBitmapFromUri(context, page.sourceUri, maxDim) ?: return@withContext null

        val rotated = rotateBitmap(raw, page.rotationDegrees)
        if (rotated !== raw) raw.recycle()
        rotated
    }

    suspend fun renderProcessedBitmap(
        context: Context,
        page: EditablePage,
        maxTargetDim: Int = 1600,
        applyResizePreset: Boolean = true
    ): Bitmap? = withContext(Dispatchers.Default) {
        val effectiveMax = if (applyResizePreset && page.resizePreset != ResizePreset.ORIGINAL) {
            min(maxTargetDim, page.resizePreset.maxEdgePx)
        } else {
            maxTargetDim
        }

        val rotated = loadRotatedBase(context, page, maxDim = max(effectiveMax, 1800))
            ?: return@withContext null

        val cropped = warpQuad(rotated, page.cropQuad)
        if (cropped !== rotated) rotated.recycle()

        val resized = resizeBitmap(cropped, effectiveMax)
        if (resized !== cropped) cropped.recycle()

        val filtered = applyFilter(resized, page.filter)
        if (filtered !== resized) resized.recycle()

        val adjusted = applyBrightnessContrast(filtered, page.brightness, page.contrast)
        if (adjusted !== filtered) filtered.recycle()

        adjusted
    }
}
