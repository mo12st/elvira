package com.paperink.core.data.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule that keeps a sentence off the network.
 *
 * Translation happens on the phone, so the only thing that can leave it is a dictionary request,
 * and a dictionary request only ever carries one word.
 */
class LookupRulesTest {

    @Test
    fun `a word with the comma that followed it is still one word`() {
        assertEquals("خيال", LookupRules.singleWord("خيال،"))
        assertEquals("word", LookupRules.singleWord(" word. "))
        assertEquals("word", LookupRules.singleWord("\"word\""))
    }

    @Test
    fun `a phrase or a sentence is refused`() {
        assertNull(LookupRules.singleWord("a whole sentence of words"))
        assertNull(LookupRules.singleWord("هذه جملة كاملة"))
        assertNull(LookupRules.singleWord("word\tword"))
        assertNull(LookupRules.singleWord("line\nbreak"))
    }

    @Test
    fun `rubble is refused`() {
        assertNull(LookupRules.singleWord(""))
        assertNull(LookupRules.singleWord("   "))
        assertNull(LookupRules.singleWord("..."))
        assertNull(LookupRules.singleWord("12345"))
    }

    @Test
    fun `a long passage is refused even without spaces`() {
        assertNull(LookupRules.singleWord("a".repeat(LookupRules.MAX_TERM_LENGTH + 1)))
    }

    @Test
    fun `the script of a selection is told apart`() {
        assertTrue(LookupRules.isSingleWord("كتاب"))
        assertEquals("ar", LookupRules.scriptLanguage("كتاب"))
        assertEquals("en", LookupRules.scriptLanguage("book"))
        assertFalse(LookupRules.isSingleWord("كتاب book"))
    }
}
