package com.pdfai.app.pdf

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Reads the text layer of a PDF with PdfBox-Android (Apache-2.0), one page at a time.
 * Pages without a text layer (scanned images) come back empty: OCR is a later phase.
 */
class TextExtractor(private val context: Context) {
    private var initialized = false

    private fun ensureInit() {
        if (!initialized) {
            PDFBoxResourceLoader.init(context)
            initialized = true
        }
    }

    /**
     * Extracts pages [startAfterPage]+1 .. last. [onPage] receives the page number (1-based),
     * the total page count, the cleaned text and the number of Arabic presentation forms found.
     */
    suspend fun extract(
        uri: Uri,
        startAfterPage: Int,
        onPage: suspend (page: Int, total: Int, text: String, presentationForms: Int) -> Unit,
    ) = withContext(Dispatchers.IO) {
        ensureInit()
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
        val doc: PDDocument = try {
            input.use { stream ->
                PDDocument.load(stream, MemoryUsageSetting.setupTempFileOnly().setTempDir(context.cacheDir))
            }
        } catch (e: InvalidPasswordException) {
            throw SecurityException("Password protected")
        }
        try {
            val total = doc.getNumberOfPages()
            val stripper = PDFTextStripper()
            stripper.setSortByPosition(true)
            for (page in (startAfterPage + 1)..total) {
                ensureActive()
                stripper.setStartPage(page)
                stripper.setEndPage(page)
                val raw = stripper.getText(doc)
                val (clean, presentationForms) = TextAnalyzer.normalize(raw)
                onPage(page, total, clean, presentationForms)
            }
        } finally {
            doc.close()
        }
        Unit
    }
}
