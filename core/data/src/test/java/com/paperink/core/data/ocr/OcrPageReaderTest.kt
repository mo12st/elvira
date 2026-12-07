package com.paperink.core.data.ocr

import android.graphics.Bitmap
import com.paperink.core.data.db.OcrPageEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Reading a page happens in one place, so a page read while he is reading the book and the same
 * page read by the background job are the same page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OcrPageReaderTest {

    private fun renderer(): OcrPageRenderer = OcrPageRenderer { _, _ ->
        Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
    }

    private fun engine(text: String, confidence: Int = 88, layout: String = "0,0,100,20,88,88") =
        OcrEngine { OcrPageText(text, confidence, layout) }

    @Test
    fun `a page read by the job and by the screen is stored the same way`() = runBlocking {
        val page = "بسم الله الرحمن الرحيم هذا كتاب كليلة ودمنة الذي ترجمه عبد الله بن المقفع إلى العربية"
        val foregroundDao = FakeOcrDao()
        val backgroundDao = FakeOcrDao()

        val foreground = OcrPageReader.read(1L, 7, foregroundDao, engine(page), renderer())
        val background = OcrPageReader.read(1L, 7, backgroundDao, engine(page), renderer())

        assertNotNull(foreground)
        assertEquals(foreground!!.text, background!!.text)
        assertEquals(foreground.confidence, background.confidence)
        assertEquals(foreground.layout, background.layout)
        assertEquals(foreground.dpi, background.dpi)
        assertEquals(foreground.pageIndex, background.pageIndex)
    }

    @Test
    fun `a page already stored is not read again`() = runBlocking {
        val dao = FakeOcrDao()
        val stored = OcrPageEntity(bookId = 2L, pageIndex = 3, text = "already", confidence = 70, dpi = 180, createdAt = 1)
        dao.insert(stored)
        var reads = 0
        val counted = OcrEngine { reads++; OcrPageText("new", 90) }

        val row = OcrPageReader.read(2L, 3, dao, counted, renderer())

        assertEquals("already", row?.text)
        assertEquals(0, reads)
    }

    @Test
    fun `a page the reader is not sure about is retried higher and the better read is kept`() = runBlocking {
        val dao = FakeOcrDao()
        var dpiUsed = 0
        val renderer = OcrPageRenderer { _, dpi -> dpiUsed = dpi; Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888) }
        val engine = OcrEngine { bitmap ->
            // Short text at the low resolution, a full page at the higher one.
            if (dpiUsed == OcrPageReader.RETRY_DPI) {
                OcrPageText("نص كامل للصفحة يقرأه المحرك بوضوح أكبر في المحاولة الثانية", 85, "0,0,100,20,85")
            } else {
                OcrPageText("نص", 40, "")
            }
        }

        val row = OcrPageReader.read(3L, 0, dao, engine, renderer)

        assertEquals(OcrPageReader.RETRY_DPI, row?.dpi)
        assertEquals(OcrPageReader.RETRY_DPI, dpiUsed)
    }

    @Test
    fun `a page that cannot be drawn is not stored`() = runBlocking {
        val dao = FakeOcrDao()
        val nothing: OcrPageRenderer = OcrPageRenderer { _, _ -> null }
        val row = OcrPageReader.read(4L, 0, dao, engine("anything"), nothing)
        assertNull(row)
        assertNull(dao.get(4L, 0))
    }
}
