package com.paperink.core.data.reflow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One page of OCR, turned into paragraphs. The rules are the ones the gate already uses, fed with
 * the page's own confidence because that is what is stored per page.
 */
class ReflowPageTest {

    private val page = """
        بسم الله الرحمن الرحيم
        هذا كتاب كليلة ودمنة وهو من كتب الحكمة
        التي نقلت إلى العربية في العصر العباسي
        على يد عبد الله بن المقفع.

        الفصل الأول
        قال الفيلسوف إن الملوك إذا عدلوا في
        رعيتهم عم الخير في البلاد كلها وسلم
        الناس من الفتنة والفساد.
    """.trimIndent()

    @Test
    fun `a clean page of arabic is worth reading`() {
        assertTrue(ReflowPage.worthReading(page, pageConfidence = 88))
    }

    @Test
    fun `a page the engine was unsure about is not`() {
        assertFalse(ReflowPage.worthReading(page, pageConfidence = 44))
    }

    @Test
    fun `a page with too few words is not`() {
        assertFalse(ReflowPage.worthReading("كلمتان فقط", pageConfidence = 95))
    }

    @Test
    fun `a page that is not mostly arabic is not offered as arabic text`() {
        val latin = (1..40).joinToString(" ") { "word" }
        assertFalse(ReflowPage.worthReading(latin, pageConfidence = 95))
    }

    @Test
    fun `a blank line on the page starts a new paragraph`() {
        val paragraphs = ReflowPage.paragraphs(page)
        assertTrue(paragraphs.size >= 2)
        assertTrue(paragraphs.first().startsWith("بسم الله"))
        // The heading is its own paragraph, not glued to the paragraph before it.
        val heading = paragraphs.first { it.startsWith("الفصل الأول") }
        assertFalse(heading.contains("من الفتنة"))
    }

    @Test
    fun `a line that stops short of the widest line ends the paragraph`() {
        val paragraphs = ReflowPage.paragraphs(
            """
            هذا سطر طويل يكمل إلى آخر الصفحة تقريبا وهو الأطول
            وهذا سطر طويل مثله تماما في الطول أيضا وبنفس المقدار
            سطر قصير
            وهذا سطر جديد بعد الفراغ الذي تركه السطر القصير
            """.trimIndent(),
        )
        assertEquals(2, paragraphs.size)
        assertTrue(paragraphs[0].endsWith("سطر قصير"))
        assertTrue(paragraphs[1].startsWith("وهذا سطر جديد"))
    }

    @Test
    fun `an empty page has no paragraphs`() {
        assertTrue(ReflowPage.paragraphs("   \n  \n ").isEmpty())
    }
}
