package com.paperink.app

/**
 * The one rule about changing the app's language.
 *
 * Storing the choice and telling the framework are two steps, and they have a fixed order: the
 * store first, the framework second. If the framework is told first, it rebuilds the screen, and
 * a rebuild cancels whatever the screen was still doing, which is how a language change used to
 * flip back and forth for ever. A store that fails never reaches the framework, so the app stays
 * in a language it can actually show.
 */
object LanguagePolicy {

    /** The language tag the framework understands, with an empty tag meaning "follow the phone". */
    fun tagFor(language: String): String = when (language) {
        "ar" -> "ar"
        "en" -> "en"
        else -> ""
    }

    /**
     * The language a rebuild may apply, or null when there is nothing to apply.
     *
     * A store that has not answered yet is not a choice of "follow the phone". Reading it as one
     * applied the phone's language on every rebuild, which cleared the stored choice, which the
     * next rebuild then applied again: the language flipped back and forth for ever.
     */
    fun startupLanguage(storedLanguage: String?): String? =
        storedLanguage?.takeIf { it.isNotBlank() }

    /** True when the framework is not already showing the language that was chosen. */
    fun shouldApply(language: String, shownTag: String): Boolean =
        tagFor(language) != shownTag.trim()

    /**
     * Stores the choice, then applies it. Nothing is applied twice, and nothing is applied that
     * the store refused to keep.
     */
    suspend fun choose(
        language: String,
        shownTag: String,
        store: suspend (String) -> Unit,
        apply: (String) -> Unit,
    ) {
        if (!shouldApply(language, shownTag)) return
        store(language)
        apply(language)
    }
}
