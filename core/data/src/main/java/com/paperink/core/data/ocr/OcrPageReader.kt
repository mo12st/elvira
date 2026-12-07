package com.paperink.core.data.ocr

import android.graphics.Bitmap
import com.paperink.core.data.db.OcrDao
import com.paperink.core.data.db.OcrPageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reading one page and keeping it. There is one of these, and both the reading screen and the
 * background job go through it.
 *
 * That is deliberate: the quality gate and the stored layout only mean something if a page read
 * in the background is the same page the reader would have got. One function, one answer.
 */
object OcrPageReader {

    /** The page's own rules: read at one resolution, retry higher when the text looks wrong. */
    const val DEFAULT_DPI = 180
    const val RETRY_DPI = 260

    /**
     * Reads [page], stores it, and returns the row that was stored. Returns null when the page
     * could not be read at all, and never overwrites a page that is already stored.
     */
    suspend fun read(
        bookId: Long,
        page: Int,
        dao: OcrDao,
        engine: OcrEngine,
        renderer: OcrPageRenderer,
        defaultDpi: Int = DEFAULT_DPI,
        retryDpi: Int = RETRY_DPI,
    ): OcrPageEntity? {
        val already = withContext(Dispatchers.IO) { dao.get(bookId, page) }
        if (already != null) return already

        var result = attempt(engine, renderer, page, defaultDpi)
        var usedDpi = defaultDpi
        if (result == null || !OcrSanity.acceptable(result.text)) {
            val retry = attempt(engine, renderer, page, retryDpi)
            if (retry != null && (result == null || retry.text.length > result.text.length)) {
                result = retry
                usedDpi = retryDpi
            }
        }
        val read = result ?: return null
        val row = OcrPageEntity(
            bookId = bookId,
            pageIndex = page,
            text = read.text,
            confidence = read.confidence,
            dpi = usedDpi,
            createdAt = System.currentTimeMillis(),
            layout = read.layout,
        )
        withContext(Dispatchers.IO) { dao.insert(row) }
        return row
    }

    private suspend fun attempt(
        engine: OcrEngine,
        renderer: OcrPageRenderer,
        page: Int,
        dpi: Int,
    ): OcrPageText? {
        val bitmap: Bitmap = runCatching { renderer.render(page, dpi) }.getOrNull() ?: return null
        val result = withContext(Dispatchers.Default) { engine.read(bitmap) }
        runCatching { bitmap.recycle() }
        return result
    }
}
