package com.paperink.app.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.paperink.core.data.ocr.OcrPageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Draws a PDF page as an image for OCR, at a resolution given in dots per inch.
 *
 * A page is 1/72 inch per point, so the pixel size is the page's points times the dpi over 72.
 * [PdfRenderer] opens one page at a time and is not safe from two threads, so every render goes
 * through one lock. The screen has its own renderer, so scrolling never waits for OCR.
 */
class PdfOcrRenderer(private val file: File) : OcrPageRenderer {

    private val lock = Mutex()
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    override suspend fun render(page: Int, dpi: Int): Bitmap? = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val open = renderer ?: run {
                    val opened = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    descriptor = opened
                    PdfRenderer(opened).also { renderer = it }
                }
                if (page < 0 || page >= open.pageCount) {
                    null
                } else {
                    open.openPage(page).use { pdfPage ->
                        val width = (pdfPage.width.toLong() * dpi / 72).toInt().coerceIn(200, 4000)
                        val height = (pdfPage.height.toLong() * dpi / 72).toInt().coerceIn(200, 4000)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }.getOrNull()
        }
    }

    fun close() {
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        renderer = null
        descriptor = null
    }
}
