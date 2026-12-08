package com.paperink.core.data.metadata

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import java.io.InputStream
import java.net.URLDecoder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reads an EPUB's own metadata: the OPF package document inside the zip. Works for
 * EPUB 2 and EPUB 3 with the JDK only. A missing field stays null.
 */
class EpubMetadataReader {

    fun read(file: File): BookMetadata {
        return try {
            ZipFile(file).use { zip -> readZip(zip) }
        } catch (_: Throwable) {
            BookMetadata(source = BookMetadata.SOURCE_EPUB)
        }
    }

    private fun readZip(zip: ZipFile): BookMetadata {
        val opfPath = rootFilePath(zip)
            ?: entries(zip).firstOrNull { it.name.endsWith(".opf", ignoreCase = true) }?.name
            ?: return BookMetadata(source = BookMetadata.SOURCE_EPUB)
        val opfEntry = zip.getEntry(opfPath) ?: return BookMetadata(source = BookMetadata.SOURCE_EPUB)
        val doc = zip.getInputStream(opfEntry).use { parse(it) }
            ?: return BookMetadata(source = BookMetadata.SOURCE_EPUB)

        val baseDir = opfPath.substringBeforeLast('/', "")
        val title = firstText(doc, DC, "title")
        val creators = allTexts(doc, DC, "creator").filter { it.isNotBlank() }
        val description = firstText(doc, DC, "description")
            ?.let { stripMarkup(it) }
            ?.takeIf { it.isNotBlank() }
            ?.take(2000)
        val publisher = firstText(doc, DC, "publisher")?.takeIf { it.isNotBlank() }
        val language = firstText(doc, DC, "language")?.takeIf { it.isNotBlank() }
        val identifier = identifier(doc)
        val year = publicationYear(doc)

        val coverHref = coverHref(doc)
        var coverBytes: ByteArray? = null
        var coverMime: String? = null
        if (coverHref != null) {
            val entry = zipEntry(zip, resolve(baseDir, coverHref))
            if (entry != null) {
                val size = entry.size
                if (size in 1..MAX_COVER_BYTES) {
                    coverBytes = zip.getInputStream(entry).use { it.readBytes() }
                    coverMime = coverMimeFor(entry.name)
                }
            }
        }

        return BookMetadata(
            title = title,
            author = creators.takeIf { it.isNotEmpty() }?.joinToString(", "),
            description = description,
            publisher = publisher,
            publishedYear = year,
            language = language,
            identifier = identifier,
            coverBytes = coverBytes,
            coverMime = coverMime,
            source = BookMetadata.SOURCE_EPUB,
        )
    }

    private fun entries(zip: ZipFile): List<ZipEntry> =
        zip.entries().asSequence().toList()

    private fun zipEntry(zip: ZipFile, path: String): ZipEntry? =
        zip.getEntry(path)
            ?: entries(zip).firstOrNull { it.name.equals(path, ignoreCase = true) }

    private fun rootFilePath(zip: ZipFile): String? {
        val entry = zip.getEntry("META-INF/container.xml") ?: return null
        val doc = zip.getInputStream(entry).use { parse(it) } ?: return null
        val rootfiles = doc.getElementsByTagNameNS(CONTAINER, "rootfile")
        for (i in 0 until rootfiles.length) {
            val path = (rootfiles.item(i) as? Element)?.getAttribute("full-path")
            if (!path.isNullOrBlank()) return path
        }
        val byTag = doc.getElementsByTagName("rootfile")
        for (i in 0 until byTag.length) {
            val path = (byTag.item(i) as? Element)?.getAttribute("full-path")
            if (!path.isNullOrBlank()) return path
        }
        return null
    }

    private fun parse(stream: InputStream): Document? = try {
        // Capped and hardened: an OPF or container entry is untrusted input, and both its size
        // and its entities are the archive's to choose.
        val bytes = com.paperink.core.data.xml.SafeXml.readCapped(stream, MAX_XML_BYTES) ?: return null
        com.paperink.core.data.xml.SafeXml.parse(bytes, namespaceAware = true)
    } catch (_: Throwable) {
        null
    }

    private fun firstText(doc: Document, namespace: String, name: String): String? {
        val nodes = doc.getElementsByTagNameNS(namespace, name)
        for (i in 0 until nodes.length) {
            val text = nodes.item(i)?.textContent?.trim()
            if (!text.isNullOrBlank()) return text
        }
        val prefixed = doc.getElementsByTagName("dc:$name")
        for (i in 0 until prefixed.length) {
            val text = prefixed.item(i)?.textContent?.trim()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun allTexts(doc: Document, namespace: String, name: String): List<String> {
        val out = mutableListOf<String>()
        val nodes = doc.getElementsByTagNameNS(namespace, name)
        for (i in 0 until nodes.length) {
            nodes.item(i)?.textContent?.trim()?.takeIf { it.isNotBlank() }?.let { out += it }
        }
        if (out.isEmpty()) {
            val prefixed = doc.getElementsByTagName("dc:$name")
            for (i in 0 until prefixed.length) {
                prefixed.item(i)?.textContent?.trim()?.takeIf { it.isNotBlank() }?.let { out += it }
            }
        }
        return out
    }

    private fun identifier(doc: Document): String? {
        val ids = allTexts(doc, DC, "identifier")
        if (ids.isEmpty()) return null
        val isbn = ids.firstOrNull { it.replace("-", "").matches(ISBN13) || it.replace("-", "").matches(ISBN10) }
        if (isbn != null) return isbn
        val packageElement = doc.documentElement
        val uniqueId = packageElement?.getAttribute("unique-identifier")
        if (!uniqueId.isNullOrBlank()) {
            val byId = doc.getElementById(uniqueId)
            val text = byId?.textContent?.trim()
            if (!text.isNullOrBlank()) return text
        }
        return ids.first()
    }

    private fun publicationYear(doc: Document): Int? {
        val dates = doc.getElementsByTagNameNS(DC, "date")
        var fallback: Int? = null
        for (i in 0 until dates.length) {
            val element = dates.item(i) as? Element ?: continue
            val event = element.getAttributeNS(OPF, "event")
            val text = element.textContent?.trim() ?: continue
            val year = YEAR.find(text)?.value?.toIntOrNull() ?: continue
            if (event == "publication") return year
            if (fallback == null) fallback = year
        }
        if (fallback != null) return fallback
        return allTexts(doc, DC, "date").firstNotNullOfOrNull { YEAR.find(it)?.value?.toIntOrNull() }
    }

    private fun coverHref(doc: Document): String? {
        val items = manifestItems(doc)
        // EPUB 3: the item that declares itself the cover image.
        items.firstOrNull { (it.getAttribute("properties").orEmpty().split(' ').contains("cover-image")) }
            ?.getAttribute("href")
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }

        // EPUB 2: <meta name="cover" content="item-id"/>
        val metas = doc.getElementsByTagNameNS(OPF, "meta")
        for (i in 0 until metas.length) {
            val meta = metas.item(i) as? Element ?: continue
            if (meta.getAttribute("name").equals("cover", ignoreCase = true)) {
                val id = meta.getAttribute("content")
                val match = items.firstOrNull { it.getAttribute("id") == id }
                val href = match?.getAttribute("href")
                if (!href.isNullOrBlank()) return href
            }
        }
        // Last resort: an image whose id or href says cover.
        return items.firstOrNull {
            it.getAttribute("media-type").startsWith("image/") &&
                (it.getAttribute("id").contains("cover", true) || it.getAttribute("href").contains("cover", true))
        }?.getAttribute("href")?.takeIf { it.isNotBlank() }
    }

    private fun manifestItems(doc: Document): List<Element> {
        val nodes = doc.getElementsByTagNameNS(OPF, "item")
        val out = mutableListOf<Element>()
        for (i in 0 until nodes.length) (nodes.item(i) as? Element)?.let { out += it }
        if (out.isEmpty()) {
            val byTag = doc.getElementsByTagName("item")
            for (i in 0 until byTag.length) (byTag.item(i) as? Element)?.let { out += it }
        }
        return out
    }

    private fun resolve(baseDir: String, href: String): String {
        val clean = href.substringBefore('#').let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        val parts = (if (baseDir.isBlank()) emptyList() else baseDir.split('/')) + clean.split('/')
        val stack = ArrayDeque<String>()
        for (part in parts) {
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(part)
            }
        }
        return stack.joinToString("/")
    }

    private fun coverMimeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

    private fun stripMarkup(value: String): String {
        val withoutTags = value.replace(TAG, " ")
        val unescaped = withoutTags
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
        return unescaped.replace(WHITESPACE, " ").trim()
    }

    private companion object {
        /** An OPF or container document larger than this is not one anybody wrote by hand. */
        const val MAX_XML_BYTES = 4 * 1024 * 1024

        const val DC = "http://purl.org/dc/elements/1.1/"
        const val OPF = "http://www.idpf.org/2007/opf"
        const val CONTAINER = "urn:oasis:names:tc:opendocument:xmlns:container"
        const val MAX_COVER_BYTES = 8L * 1024 * 1024
        val YEAR = Regex("(\\d{4})")
        val ISBN13 = Regex("\\d{13}")
        val ISBN10 = Regex("\\d{9}[\\dXx]")
        val TAG = Regex("<[^>]*>")
        val WHITESPACE = Regex("\\s+")
    }
}
