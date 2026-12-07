package com.paperink.core.data.ocr

/**
 * Reads a book's name and author out of the OCR text of its first pages.
 *
 * OCR gives lines, not a layout, so this works from what a title page looks like in words: the
 * name sits above a label such as "تأليف" or "ترجمة", and the author follows one. The line above
 * the label wins over the longest line on the page, because a series name printed above the title
 * is often longer than the title itself. Nothing is invented: when no line survives the checks the
 * field comes back null and the caller keeps what it already had.
 */
object OcrTitleExtractor {

    /** What the first pages yielded. A null field means "nothing usable was found". */
    data class Identity(val title: String?, val author: String?, val page: Int)

    /** Labels that introduce the author. A translator is not the author of the book. */
    private val authorLabels = listOf(
        "تأليف", "المؤلف", "للمؤلف", "بقلم", "للكاتب", "الكاتب", "إعداد", "اعداد",
    )

    /** Labels that introduce someone other than the author; the title sits above these too. */
    private val otherLabels = listOf("ترجمة", "تعريب", "جمع وإعداد", "إشراف", "تقديم", "مراجعة")

    private val latinAuthorLabels = listOf("author", "written by")

    private val publisherWords = listOf(
        "دار", "مكتبة", "للنشر", "النشر", "نشر", "توزيع", "طبعة", "الطبعة", "حقوق",
        "جميع الحقوق", "ردمك", "isbn", "press", "publishing", "publisher", "edition",
        "copyright", "all rights reserved", "www.", "http", "شارع", "القاهرة", "الطباع",
    )

    private val trailing = " \t:：-–—.,،؛;«»\"'()[]"

    /** File names a scanner or a phone gives a document, which say nothing about the book. */
    private val scannerName = Regex(
        "^\\s*(img|image|scan|scanned|doc|document|dsc|pxl|screenshot|photo|new|untitled|" +
            "book|pdf)([\\s_-]*\\d+)*\\s*$",
        RegexOption.IGNORE_CASE,
    )

    fun extract(pageTexts: List<String>): Identity? {
        if (pageTexts.isEmpty()) return null
        val pages = pageTexts.map { page -> page.lines().map { it.trim() }.filter { it.isNotEmpty() } }

        var author: String? = null
        var authorPage = 0
        for ((index, lines) in pages.withIndex()) {
            val found = findAuthor(lines)
            if (found != null) {
                author = found
                authorPage = index
                break
            }
        }

        // A line above a label is the strongest signal a title page gives, so a page that has one
        // beats an earlier page that only offers a long line.
        var title: String? = null
        var titlePage = 0
        val anchored = pages.mapIndexedNotNull { index, lines ->
            anchoredTitle(lines, author)?.let { index to it }
        }.firstOrNull()
        if (anchored != null) {
            title = anchored.second
            titlePage = anchored.first
        } else {
            val loose = pages.mapIndexedNotNull { index, lines ->
                longestPlausible(lines.take(14), author)?.let { index to it }
            }.firstOrNull()
            if (loose != null) {
                title = loose.second
                titlePage = loose.first
            }
        }

        if (title == null && author == null) return null
        return Identity(title, author, minOf(titlePage, authorPage))
    }

    /** True when a name says nothing about the book, so OCR has something better to offer. */
    fun looksLikeScannerName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.none { it.isLetter() }) return true
        return scannerName.matches(trimmed)
    }

    /** The author is whatever follows a label, or the line after a label that stands alone. */
    fun findAuthor(lines: List<String>): String? {
        for ((index, line) in lines.withIndex()) {
            val lower = line.lowercase()
            val label = authorLabels.firstOrNull { lower.startsWith(it) }
            if (label != null) {
                val rest = clean(line.substring(label.length))
                if (rest.isNotEmpty() && plausibleName(rest)) return rest
                val next = lines.getOrNull(index + 1)?.let { clean(it) }
                if (next != null && plausibleName(next)) return next
            }
            val latin = latinAuthorLabels.firstOrNull { lower.startsWith(it) }
            if (latin != null) {
                val rest = clean(line.substring(latin.length))
                if (plausibleName(rest)) return rest
            }
        }
        return null
    }

    /**
     * The title is the plausible line just above a label, which is where a title page puts it.
     * With no label on any page, the longest plausible line near the top is used instead.
     */
    fun findTitle(lines: List<String>, exclude: String? = null): String? =
        anchoredTitle(lines, exclude) ?: longestPlausible(lines.take(14), exclude)

    /** The nearest plausible line above a label on this page, if there is one. */
    private fun anchoredTitle(lines: List<String>, exclude: String?): String? {
        val labels = authorLabels + otherLabels
        for ((index, line) in lines.withIndex()) {
            val lower = line.lowercase()
            if (labels.none { lower.startsWith(it) }) continue
            for (back in 1..3) {
                val candidate = lines.getOrNull(index - back)?.let { clean(it) } ?: break
                if (candidate == exclude) continue
                if (plausibleTitle(candidate)) return candidate
            }
        }
        return null
    }

    private fun longestPlausible(lines: List<String>, exclude: String?): String? {
        var best: String? = null
        var bestScore = 0
        for ((index, line) in lines.withIndex()) {
            val cleaned = clean(line)
            if (cleaned == exclude) continue
            if (!plausibleTitle(cleaned)) continue
            val letters = cleaned.count { it.isLetter() }
            // Earlier lines win a tie: a title page puts the name above the rest.
            val score = letters * 10 - index
            if (score > bestScore) {
                bestScore = score
                best = cleaned
            }
        }
        return best
    }

    private fun clean(raw: String): String =
        raw.trim().trim { it in trailing }.replace(Regex("\\s+"), " ")

    private fun plausibleName(value: String): Boolean =
        value.length in 3..60 && letters(value) >= 3 && !isPublisher(value) &&
            letterShare(value) >= 0.6 && hasRealWord(value)

    private fun plausibleTitle(value: String): Boolean {
        if (value.length !in 3..120) return false
        if (letters(value) < 3) return false
        if (isPublisher(value)) return false
        val lower = value.lowercase()
        if ((authorLabels + otherLabels).any { lower.startsWith(it) }) return false
        if (value.count { it.isDigit() } > value.length / 3) return false
        return letterShare(value) >= 0.6 && hasRealWord(value)
    }

    /**
     * A page read as rubble comes back as one- and two-letter marks ("يي ا ا"), while a real line
     * of Arabic or Latin has at least one word of three letters or more.
     */
    private fun hasRealWord(value: String): Boolean =
        value.split(' ').any { word -> word.count { it.isLetter() } >= 3 }

    private fun letters(value: String): Int = value.count { it.isLetter() }

    private fun letterShare(value: String): Double {
        val visible = value.count { !it.isWhitespace() }
        if (visible == 0) return 0.0
        return letters(value).toDouble() / visible
    }

    private fun isPublisher(value: String): Boolean {
        val lower = value.lowercase()
        return publisherWords.any { lower.contains(it) }
    }
}
