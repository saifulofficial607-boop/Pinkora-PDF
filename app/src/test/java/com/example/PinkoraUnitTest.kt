package com.example

import com.example.ads.AdConfig
import com.example.engine.PdfCreationEngine
import com.example.model.CropQuad
import com.example.model.NormalizedPoint
import com.example.model.PageSizeOption
import com.example.model.PdfQuality
import com.example.model.ScanFilter
import com.example.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PinkoraUnitTest {

    @Test
    fun `sanitizeFileName removes invalid characters and trims pdf extension`() {
        assertEquals("Invoice_2026_05_Test", PdfCreationEngine.sanitizeFileName("Invoice:2026/05*Test.pdf"))
        assertEquals("Pinkora_Document", PdfCreationEngine.sanitizeFileName("   ///   "))
    }

    @Test
    fun `resolveUniquePdfFile avoids silent overwrite`() {
        val tempDir = Files.createTempDirectory("pinkora_unit_test").toFile()
        try {
            val (f1, n1) = PdfCreationEngine.resolveUniquePdfFile(tempDir, "Receipt")
            assertEquals("Receipt.pdf", n1)
            f1.writeText("PDF-placeholder")

            val (f2, n2) = PdfCreationEngine.resolveUniquePdfFile(tempDir, "Receipt")
            assertEquals("Receipt_(1).pdf", n2)
            assertFalse(f2.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `suggestDefaultFileName increments sequence when name exists`() {
        val first = PdfCreationEngine.suggestDefaultFileName("Pinkora_Document", emptySet())
        assertTrue(first.startsWith("Pinkora_Document_"))
        assertTrue(first.endsWith("_001"))

        val second = PdfCreationEngine.suggestDefaultFileName("Pinkora_Document", setOf("$first.pdf"))
        assertTrue(second.endsWith("_002"))
    }

    @Test
    fun `cropQuad full detection and custom quad checks`() {
        assertTrue(CropQuad.full().isFullImage())
        val custom = CropQuad(
            topLeft = NormalizedPoint(0.1f, 0.1f),
            topRight = NormalizedPoint(0.9f, 0.1f),
            bottomRight = NormalizedPoint(0.9f, 0.9f),
            bottomLeft = NormalizedPoint(0.1f, 0.9f)
        )
        assertFalse(custom.isFullImage())
    }

    @Test
    fun `formatFileSize formats bytes KB and MB cleanly`() {
        assertEquals("512 B", FormatUtils.formatFileSize(512))
        assertEquals("2.0 KB", FormatUtils.formatFileSize(2048))
        assertEquals("1.50 MB", FormatUtils.formatFileSize(1572864))
    }

    @Test
    fun `adConfig uses official Google test AdMob IDs`() {
        assertTrue(AdConfig.TEST_APP_ID.startsWith("ca-app-pub-3940256099942544~"))
        assertTrue(AdConfig.BANNER_AD_UNIT_ID.startsWith("ca-app-pub-3940256099942544/"))
        assertTrue(AdConfig.INTERSTITIAL_AD_UNIT_ID.startsWith("ca-app-pub-3940256099942544/"))
        assertTrue(AdConfig.REWARDED_AD_UNIT_ID.startsWith("ca-app-pub-3940256099942544/"))
        assertTrue(AdConfig.NATIVE_AD_UNIT_ID.startsWith("ca-app-pub-3940256099942544/"))
    }

    @Test
    fun `domain presets expose expected dimensions and filters`() {
        assertEquals(595, PageSizeOption.A4.widthPt)
        assertEquals(842, PageSizeOption.A4.heightPt)
        assertEquals(612, PageSizeOption.LETTER.widthPt)
        assertEquals(792, PageSizeOption.LETTER.heightPt)
        assertEquals(7, ScanFilter.entries.size)
        assertEquals(3, PdfQuality.entries.size)
    }
}
