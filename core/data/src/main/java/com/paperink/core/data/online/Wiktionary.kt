package com.paperink.core.data.online

import com.paperink.core.data.translate.LookupRules
import java.net.URLEncoder
import org.json.JSONObject

/** One sense of a word, as a dictionary gives it: what kind of word it is, and what it means. */
data class Definition(val partOfSpeech: String, val meaning: String)

/**
 * A word's meanings, from Wiktionary.
 *
 * This is the one place where something he selects leaves the phone, so the rule is enforced in
 * code: only a single word is ever accepted, and anything longer is refused before a request is
 * built. The request carries the word and nothing else - no book, no page, no sentence, no
 * identifier - and there is no account or key to attach to it.
 */
class Wiktionary(
    private val fetch: (String) -> String = Http::getText,
) {

    /**
     * The meanings of [word] in the Wiktionary of [language] ("ar" or "en").
     *
     * Returns an empty list when the word is not one word, when the page does not exist, or when
     * the source cannot be reached. It never throws: a lookup that fails says so on screen.
     */
    suspend fun define(word: String, language: String): List<Definition> {
        val term = LookupRules.singleWord(word) ?: return emptyList()
        val wiki = if (language == "ar") "ar" else "en"
        val url = "$BASE/$wiki/api/rest_v1/page/definition/${URLEncoder.encode(term, "UTF-8")}"
        val body = try {
            fetch(url)
        } catch (_: Throwable) {
            return emptyList()
        }
        return parse(body)
    }

    companion object {
        const val BASE = "https://wiktionary.org"

        /**
         * Reads the meanings out of a definition response. Kept apart from the fetch so it can be
         * tested against a recorded answer instead of the live service.
         *
         * The response is keyed by the language the word is in, and each entry carries its parts
         * of speech with a list of senses. The definitions arrive as HTML fragments, so the tags
         * are stripped here rather than shown to him as markup.
         */
        fun parse(json: String, limit: Int = 8): List<Definition> {
            val root = try {
                JSONObject(json)
            } catch (_: Throwable) {
                return emptyList()
            }
            val languages = root.keys().asSequence().toList()
            val out = ArrayList<Definition>()
            for (key in languages) {
                val senses = root.optJSONArray(key) ?: continue
                for (i in 0 until senses.length()) {
                    val block = senses.optJSONObject(i) ?: continue
                    val part = block.optString("partOfSpeech").trim()
                    val definitions = block.optJSONArray("definitions") ?: continue
                    for (j in 0 until definitions.length()) {
                        val sense = definitions.optJSONObject(j) ?: continue
                        val meaning = plainText(sense.optString("definition"))
                        if (meaning.isEmpty()) continue
                        out += Definition(part, meaning)
                        if (out.size >= limit) return out
                    }
                }
                if (out.isNotEmpty()) return out
            }
            return out
        }

        /** A definition with its HTML taken out and its whitespace squared away. */
        fun plainText(html: String): String = html
            .replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
