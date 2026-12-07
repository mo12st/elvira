package com.paperink.app.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Choosing the word and the sentence. This is the piece that decides what gets translated, so it
 * is checked on its own, away from the screen.
 */
class TextSelectionTest {

    @Test
    fun `the word under the finger is the word that gets picked`() {
        val text = "الحرية ليست هدية"
        val word = TextSelection.wordAt(text, 2)
        assertEquals("الحرية", TextSelection.slice(text, requireNotNull(word)))
    }

    @Test
    fun `a press on the gap between two words picks nothing`() {
        val text = "الحرية ليست"
        assertNull(TextSelection.wordAt(text, 6))
    }

    @Test
    fun `a press at the end of a word still picks that word`() {
        val text = "الحرية ليست"
        val word = TextSelection.wordAt(text, 5)
        assertEquals("الحرية", TextSelection.slice(text, requireNotNull(word)))
    }

    @Test
    fun `an apostrophe inside a word keeps it one word`() {
        val text = "I don't know"
        val word = TextSelection.wordAt(text, 4)
        assertEquals("don't", TextSelection.slice(text, requireNotNull(word)))
    }

    @Test
    fun `a hyphen between two words keeps them one pick`() {
        val text = "a well-known book"
        val word = TextSelection.wordAt(text, 5)
        assertEquals("well-known", TextSelection.slice(text, requireNotNull(word)))
    }

    @Test
    fun `a second tap widens the choice instead of replacing it`() {
        val text = "الحرية ليست هدية"
        val first = requireNotNull(TextSelection.wordAt(text, 2))
        val second = requireNotNull(TextSelection.wordAt(text, 10))
        assertEquals("الحرية ليست", TextSelection.slice(text, TextSelection.joined(first, second)))
    }

    @Test
    fun `the sentence around a word is what widening gives`() {
        val text = "الحرية ليست هدية. الهدية تُنتظر، والحرية تُؤخذ."
        val range = requireNotNull(TextSelection.sentenceAt(text, 2))
        assertEquals("الحرية ليست هدية", TextSelection.slice(text, range))
    }

    @Test
    fun `the last sentence without a full stop is still a sentence`() {
        val text = "الأول. الثاني بلا نقطة"
        val range = requireNotNull(TextSelection.sentenceAt(text, 12))
        assertEquals("الثاني بلا نقطة", TextSelection.slice(text, range))
    }

    @Test
    fun `a slice that no longer fits the text gives nothing`() {
        assertEquals("", TextSelection.slice("قصير", 3..40))
    }
}
