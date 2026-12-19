package com.paperink.core.designsystem.component

/**
 * Whether a piece of text reads right to left, decided by its first strong letter.
 *
 * A screen's own direction is the app's, but the words in it are often not: an English review
 * inside an Arabic book's page, or an Arabic quote inside an English one. Letting the layout
 * decide puts the full stop at the wrong end of the line, which reads as a typo to anyone who
 * knows the language.
 */
fun readsRightToLeft(text: String): Boolean {
    for (c in text) {
        when {
            c in '\u0590'..'\u08FF' -> return true
            c in 'a'..'z' || c in 'A'..'Z' -> return false
        }
    }
    return true
}
