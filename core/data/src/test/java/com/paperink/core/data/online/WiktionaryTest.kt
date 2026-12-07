package com.paperink.core.data.online

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The dictionary, and the promise around it: only one word is ever sent.
 *
 * The recorded answer below is the shape Wiktionary's definition endpoint returns. The fetch is a
 * lambda here, so a test can prove that a sentence never reaches it at all.
 */
class WiktionaryTest {

    private val recorded = """
        {
          "en": [
            {
              "partOfSpeech": "Noun",
              "language": "English",
              "definitions": [
                {"definition": "A <a href=\"/wiki/word\">word</a> is a unit of language."},
                {"definition": "Something <b>said</b>; a remark."}
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `meanings are read out of the answer with their part of speech`() = runBlocking {
        val calls = ArrayList<String>()
        val dictionary = Wiktionary { url -> calls += url; recorded }

        val senses = dictionary.define("word", "en")

        assertEquals(2, senses.size)
        assertEquals("Noun", senses[0].partOfSpeech)
        assertEquals("A word is a unit of language.", senses[0].meaning)
        assertEquals("Something said; a remark.", senses[1].meaning)
        assertEquals(1, calls.size)
        assertTrue(calls[0].startsWith(Wiktionary.BASE))
        assertTrue(calls[0].endsWith("/word"))
    }

    @Test
    fun `a sentence never reaches the network`() = runBlocking {
        var calls = 0
        val dictionary = Wiktionary { calls++; recorded }

        val senses = dictionary.define("the whole sentence he selected", "en")

        assertTrue(senses.isEmpty())
        assertEquals(0, calls)
    }

    @Test
    fun `a source that cannot be reached gives nothing instead of throwing`() = runBlocking {
        val dictionary = Wiktionary { throw IllegalStateException("offline") }
        assertTrue(dictionary.define("word", "en").isEmpty())
    }

    @Test
    fun `a word the dictionary does not carry gives nothing`() = runBlocking {
        val dictionary = Wiktionary { """{"title":"Not found."}""" }
        assertTrue(dictionary.define("zzzz", "en").isEmpty())
    }

    @Test
    fun `the arabic dictionary is asked for an arabic word`() = runBlocking {
        val calls = ArrayList<String>()
        val dictionary = Wiktionary { url -> calls += url; recorded }
        dictionary.define("كتاب", "ar")
        assertTrue(calls[0].contains("/ar/api/"))
    }
}
