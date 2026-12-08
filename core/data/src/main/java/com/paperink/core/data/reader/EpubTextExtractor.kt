package com.paperink.core.data.reader

import java.io.File
import java.net.URLDecoder
import com.paperink.core.data.xml.SafeXml
import java.util.zip.ZipFile
import org.w3c.dom.Document
import org.w3c.dom.Element

/**
 * Reads an EPUB's text in spine order, with the JDK only. It keeps headings and paragraphs
 * and drops everything else: images, styles, scripts, tables' layout. That is deliberate and it
 * is the limit of this reader: no footnote links, no CSS, no images inside the text.
 */
object EpubTextExtractor {

    private const val MAX_CHAPTER_BYTES = 6L * 1024 * 1024

    /** A container or package document larger than this is not one anybody wrote by hand. */
    private const val MAX_XML_BYTES = 4 * 1024 * 1024
    private const val MAX_TOTAL_CHARS = 8_000_000

    fun read(file: File): ReaderDocument? = try {
        ZipFile(file).use { zip -> readZip(zip) }
    } catch (_: Throwable) {
        null
    }

    private fun readZip(zip: ZipFile): ReaderDocument? {
        val container = zip.getEntry("META-INF/container.xml") ?: return null
        val containerBytes = zip.getInputStream(container).use { SafeXml.readCapped(it, MAX_XML_BYTES) }
            ?: return null
        val containerDoc = parseXml(containerBytes) ?: return null
        val opfPath = containerDoc.getElementsByTagName("rootfile").item(0)
            ?.let { (it as Element).getAttribute("full-path") }
            ?.takeIf { it.isNotBlank() } ?: return null
        val opfBytes = zip.getEntry(opfPath)?.let { entry ->
            zip.getInputStream(entry).use { SafeXml.readCapped(it, MAX_XML_BYTES) }
        } ?: return null
        val opf = parseXml(opfBytes) ?: return null
        val base = opfPath.substringBeforeLast('/', "")

        val manifest = HashMap<String, String>()
        val manifestHref = HashMap<String, String>()
        val navIds = ArrayList<String>()
        var ncxPath: String? = null
        val items = opf.getElementsByTagName("item")
        for (i in 0 until items.length) {
            val e = items.item(i) as Element
            val id = e.getAttribute("id")
            val href = e.getAttribute("href")
            manifest[id] = href
            manifestHref[id] = href
            if (e.getAttribute("properties").split(' ').contains("nav")) navIds += id
            if (e.getAttribute("media-type") == "application/x-dtbncx+xml") ncxPath = resolve(base, href)
        }
        val spine = opf.getElementsByTagName("itemref")
        val paragraphs = ArrayList<Pair<String, Boolean>>()
        // Where each spine file starts in the whole text, so contents entries can point at it.
        val startOfFile = HashMap<String, Int>()
        var total = 0
        for (i in 0 until spine.length) {
            val id = (spine.item(i) as Element).getAttribute("idref")
            val href = manifest[id] ?: continue
            val path = resolve(base, href.substringBefore('#'))
            val entry = zip.getEntry(path) ?: zip.getEntry(URLDecoder.decode(path, "UTF-8")) ?: continue
            if (entry.size > MAX_CHAPTER_BYTES) continue
            // The declared size is the archive's claim, so the read itself is capped too: an
            // entry that inflates past the limit is skipped rather than loaded into memory.
            val chapterBytes = zip.getInputStream(entry).use { SafeXml.readCapped(it, MAX_CHAPTER_BYTES.toInt()) }
                ?: continue
            val html = String(chapterBytes, Charsets.UTF_8)
            startOfFile[path] = paragraphs.sumOf { it.first.length + 1 }
            for (p in htmlToParagraphs(html)) {
                paragraphs += p
                total += p.first.length
            }
            if (total > MAX_TOTAL_CHARS) break
        }
        if (paragraphs.isEmpty()) return null
        val chapters = readContents(zip, base, navIds.mapNotNull { manifestHref[it] }.firstOrNull(), ncxPath, startOfFile)
        return ReaderDocument.build(paragraphs, chapters)
    }

    /**
     * The book's own contents: a navigation document when the EPUB has one, else the older NCX.
     * An entry is kept only when its file was read, so a contents line never points at nothing.
     */
    private fun readContents(
        zip: ZipFile,
        base: String,
        navHref: String?,
        ncxPath: String?,
        startOfFile: Map<String, Int>,
    ): List<Chapter> {
        val out = ArrayList<Chapter>()
        if (navHref != null) {
            val navPath = resolve(base, navHref.substringBefore('#'))
            val navEntry = zip.getEntry(navPath) ?: zip.getEntry(URLDecoder.decode(navPath, "UTF-8"))
            if (navEntry != null) {
                val folder = navPath.substringBeforeLast('/', "")
                val navBytes = zip.getInputStream(navEntry).use { SafeXml.readCapped(it, MAX_XML_BYTES) }
                if (navBytes != null) {
                    val html = String(navBytes, Charsets.UTF_8)
                    for (m in navLink.findAll(html)) {
                        val title = decode(m.groupValues[2].replace(Regex("<[^>]*>"), ""))
                            .replace(Regex("\\s+"), " ").trim()
                        val target = resolve(folder, m.groupValues[1].substringBefore('#'))
                        val start = startOfFile[target] ?: continue
                        if (title.isNotEmpty()) out += Chapter(title, start)
                    }
                }
            }
        }
        if (out.isEmpty() && ncxPath != null) {
            val entry = zip.getEntry(ncxPath)
            if (entry != null) {
                val doc = zip.getInputStream(entry).use { SafeXml.readCapped(it, MAX_XML_BYTES) }
                    ?.let { parseXml(it) }
                val points = doc?.getElementsByTagName("navPoint")
                if (points != null) {
                    val folder = ncxPath.substringBeforeLast('/', "")
                    for (i in 0 until points.length) {
                        val point = points.item(i) as Element
                        val title = point.getElementsByTagName("text").item(0)
                            ?.textContent?.trim().orEmpty()
                        val src = (point.getElementsByTagName("content").item(0) as? Element)
                            ?.getAttribute("src")?.substringBefore('#') ?: continue
                        val target = resolve(folder, src)
                        val start = startOfFile[target] ?: continue
                        if (title.isNotEmpty()) out += Chapter(title, start)
                    }
                }
            }
        }
        return out
    }

    private val navLink = Regex("<a\\b[^>]*href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>", RegexOption.IGNORE_CASE)

    private val blockRegex = Regex(
        "<(h[1-6]|p|li|blockquote|div|br)\\b[^>]*>|</(h[1-6]|p|li|blockquote|div)>",
        RegexOption.IGNORE_CASE,
    )

    /** Splits chapter HTML into (text, isHeading) pairs. */
    fun htmlToParagraphs(html: String): List<Pair<String, Boolean>> {
        var body = html
        val bodyStart = Regex("<body\\b[^>]*>", RegexOption.IGNORE_CASE).find(body)
        if (bodyStart != null) body = body.substring(bodyStart.range.last + 1)
        body = body.replace(Regex("<(script|style)\\b[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE), " ")
        val out = ArrayList<Pair<String, Boolean>>()
        var heading = false
        var last = 0
        fun flush(to: Int) {
            if (to <= last) return
            val text = decode(body.substring(last, to).replace(Regex("<[^>]*>"), ""))
                .replace(Regex("\\s+"), " ").trim()
            if (text.isNotEmpty()) out += text to heading
        }
        for (m in blockRegex.findAll(body)) {
            flush(m.range.first)
            last = m.range.last + 1
            val tag = m.groupValues[1].ifEmpty { m.groupValues[2] }.lowercase()
            heading = m.value[1] != '/' && tag.length == 2 && tag[0] == 'h'
        }
        heading = false
        flush(body.length)
        return out
    }

    private fun decode(s: String): String {
        var r = s.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'")
        r = Regex("&#x([0-9a-fA-F]+);").replace(r) { String(Character.toChars(it.groupValues[1].toInt(16))) }
        r = Regex("&#(\\d+);").replace(r) { String(Character.toChars(it.groupValues[1].toInt())) }
        return r.replace("&amp;", "&")
    }

    private fun resolve(base: String, href: String): String {
        val parts = ArrayList<String>()
        if (base.isNotEmpty()) parts.addAll(base.split('/'))
        for (seg in href.split('/')) when (seg) {
            "", "." -> Unit
            ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
            else -> parts += seg
        }
        return parts.joinToString("/")
    }

    /** Every XML read in an EPUB goes through the hardened parser: DOCTYPEs and entities are refused. */
    private fun parseXml(bytes: ByteArray): Document? = SafeXml.parse(bytes, namespaceAware = false)
}
