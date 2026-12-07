package com.paperink.core.data.ocr

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Draws a PDF page as an image at a chosen resolution, for the background OCR job.
 *
 * `PdfRenderer` is not thread safe and opening a file is not free, so one instance is kept and
 * every draw goes through the same lock. The job opens one of these for its run and closes it.
 */
class PdfPageRenderer(private val file: File) : OcrPageRenderer, AutoCloseable {

    private val lock = Mutex()
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    override suspend fun render(page: Int, dpi: Int): Bitmap? = lock.withLock {
        val open = open() ?: return@withLock null
        if (page < 0 || page >= open.pageCount) return@withLock null
        withContext(Dispatchers.IO) {
            runCatching {
                open.openPage(page).use { pdfPage ->
                    // A page is 72 points to the inch, so the scale is the dpi over 72.
                    val scale = dpi / 72f
                    val width = (pdfPage.width * scale).toInt().coerceAtLeast(1)
                    val height = (pdfPage.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    // White paper, because Tesseract reads black on white and a transparent
                    // bitmap would give it black on black.
                    bitmap.eraseColor(Color.WHITE)
                    pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }.getOrNull()
        }
    }

    private fun open(): PdfRenderer? {
        renderer?.let { return it }
        return runCatching {
            val opened = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor = opened
            PdfRenderer(opened).also { renderer = it }
        }.getOrNull()
    }

    override fun close() {
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        renderer = null
        descriptor = null
    }
}
