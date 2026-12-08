package com.paperink.core.data.metadata

import com.paperink.core.data.xml.SafeXml
import java.util.zip.ZipFile

/**
 * Whether a zip really is an EPUB that the reader can show.
 *
 * A zip that happens to contain an HTML file is not a book, and neither is one with a
 * container.xml pointing at nothing. This walks the structure the format actually requires:
 * the container, the package document it names, that document's metadata, manifest and spine,
 * and then that at least one document in the spine is really in the archive.
 *
 * The walk is bounded: an archive with too many entries, or one whose declared contents add up
 * past a limit, is refused rather than trusted, because both are what a zip bomb looks like.
 */
object EpubStructure {

    /** One archive this large is not a book anybody reads on a phone. */
    const val MAX_ENTRIES = 5_000

    /** Total uncompressed size across the archive. */
    const val MAX_TOTAL_BYTES = 400L * 1024 * 1024

    /** The container and the package document are small files; these are the ceilings. */
    private const val MAX_XML_BYTES = 4 * 1024 * 1024

    fun validate(zip: ZipFile): Boolean {
        var entries = 0
        var total = 0L
        val names = HashSet<String>()
        for (entry in zip.entries()) {
            entries++
            if (entries > MAX_ENTRIES) return false
            if (!entry.isDirectory) {
                val size = entry.size
                if (size > 0) total += size
                if (total > MAX_TOTAL_BYTES) return false
            }
            names += entry.name
        }
        if (!names.contains(CONTAINER)) return false

        val containerDoc = readXml(zip, CONTAINER) ?: return false
        val opfPath = containerDoc.getElementsByTagName("rootfile").item(0)
            ?.let { (it as? org.w3c.dom.Element)?.getAttribute("full-path") }
            ?.takeIf { it.isNotBlank() } ?: return false
        if (!names.contains(opfPath)) return false

        val opf = readXml(zip, opfPath) ?: return false
        val manifestItems = opf.getElementsByTagName("item")
        if (manifestItems.length == 0) return false

        // Every id in the manifest, so a spine reference can be resolved to a real document.
        val byId = HashMap<String, String>()
        for (i in 0 until manifestItems.length) {
            val item = manifestItems.item(i) as? org.w3c.dom.Element ?: continue
            val id = item.getAttribute("id")
            val href = item.getAttribute("href")
            if (id.isNotBlank() && href.isNotBlank()) byId[id] = href
        }

        val spineItems = opf.getElementsByTagName("itemref")
        if (spineItems.length == 0) return false
        val base = opfPath.substringBeforeLast('/', "")
        var documentsFound = 0
        for (i in 0 until spineItems.length) {
            val idref = (spineItems.item(i) as? org.w3c.dom.Element)?.getAttribute("idref") ?: continue
            val href = byId[idref] ?: continue
            val path = resolve(base, href.substringBefore('#'))
            if (names.contains(path)) documentsFound++
        }
        // One readable document in the spine is the floor for calling this a book.
        return documentsFound > 0
    }

    private fun readXml(zip: ZipFile, name: String): org.w3c.dom.Document? = try {
        val entry = zip.getEntry(name) ?: return null
        val bytes = zip.getInputStream(entry).use { SafeXml.readCapped(it, MAX_XML_BYTES) } ?: return null
        SafeXml.parse(bytes, namespaceAware = false)
    } catch (_: Throwable) {
        null
    }

    /** Joins a relative href to the folder the package document sits in. */
    private fun resolve(base: String, href: String): String {
        val parts = ArrayList<String>()
        if (base.isNotEmpty()) parts.addAll(base.split('/'))
        for (segment in href.split('/')) when (segment) {
            "", "." -> Unit
            ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
            else -> parts += segment
        }
        return parts.joinToString("/")
    }

    private const val CONTAINER = "META-INF/container.xml"
}
