package com.paperink.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The invariant behind the language fix: the choice is stored before the framework is told, and
 * the framework is never told a language it is already showing.
 */
class LanguagePolicyTest {

    @Test
    fun `the framework is told only after the choice is stored`() = runBlocking {
        val order = mutableListOf<String>()
        LanguagePolicy.choose(
            language = "ar",
            shownTag = "",
            store = { order += "store:$it" },
            apply = { order += "apply:$it" },
        )
        assertEquals(listOf("store:ar", "apply:ar"), order)
    }

    @Test
    fun `a store that fails never reaches the framework`() = runBlocking {
        val order = mutableListOf<String>()
        runCatching {
            LanguagePolicy.choose(
                language = "ar",
                shownTag = "",
                store = { order += "store:$it"; error("disk full") },
                apply = { order += "apply:$it" },
            )
        }
        assertEquals(listOf("store:ar"), order)
    }

    @Test
    fun `a language already showing is not applied again`() = runBlocking {
        val order = mutableListOf<String>()
        LanguagePolicy.choose(
            language = "ar",
            shownTag = "ar",
            store = { order += "store:$it" },
            apply = { order += "apply:$it" },
        )
        assertTrue(order.isEmpty())
    }

    @Test
    fun `a store that has not answered yet applies nothing`() {
        assertEquals(null, LanguagePolicy.startupLanguage(null))
        assertEquals(null, LanguagePolicy.startupLanguage(""))
    }

    @Test
    fun `a stored choice is the one applied on a rebuild`() {
        assertEquals("en", LanguagePolicy.startupLanguage("en"))
        assertEquals("ar", LanguagePolicy.startupLanguage("ar"))
        assertEquals("system", LanguagePolicy.startupLanguage("system"))
    }

    @Test
    fun `system follows the phone and differs from a named language`() {
        assertEquals("", LanguagePolicy.tagFor("system"))
        assertTrue(LanguagePolicy.shouldApply("ar", ""))
        assertFalse(LanguagePolicy.shouldApply("system", ""))
        assertFalse(LanguagePolicy.shouldApply("en", "en"))
    }
}
