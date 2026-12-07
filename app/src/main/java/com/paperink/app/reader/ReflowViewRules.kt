package com.paperink.app.reader

/**
 * Switching between the text of a page and the scan of it.
 *
 * The place is the page number, and it is the same page in both views, so switching the view is
 * not a move: the number is never touched here. A page whose text did not clear the quality gate
 * has nothing to switch to, and asking for the text view on such a page leaves the scan showing
 * rather than putting an empty page in front of him.
 */
object ReflowViewRules {

    fun afterSwitch(state: ReaderState, on: Boolean): ReaderState {
        if (state.content !is ReaderContent.Pdf) return state
        val readable = state.reflow != null
        return state.copy(textView = on && readable)
    }
}
