package com.paperink.app

import com.paperink.core.designsystem.component.readsRightToLeft
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The direction a note or a kept passage is drawn in.
 *
 * The list is Arabic, so a row runs right to left; the words inside it do not have to. These
 * tests pin the rule: the first strong letter decides, and a text with no letters at all
 * follows the app.
 */
class NotesDirectionTest {

    @Test
    fun anArabicNoteReadsRightToLeft() {
        assertTrue(readsRightToLeft("ملاحظة كتبتها وأنا أقرأ"))
    }

    @Test
    fun anEnglishNoteReadsLeftToRight() {
        assertFalse(readsRightToLeft("A thought with no book attached."))
    }

    @Test
    fun theFirstStrongLetterDecidesNotTheLast() {
        assertFalse(readsRightToLeft("Elvira — المفردات"))
        assertTrue(readsRightToLeft("ملاحظة about a book"))
    }

    @Test
    fun punctuationAndDigitsAloneFollowTheApp() {
        assertTrue(readsRightToLeft("2025 — 13"))
        assertTrue(readsRightToLeft(""))
    }
}
