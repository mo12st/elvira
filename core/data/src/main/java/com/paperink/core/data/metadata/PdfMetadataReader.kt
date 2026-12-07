package com.paperink.core.data.metadata

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reads what a PDF says about itself. Two sources, in order of reliability: an XMP
 * metadata packet, then the Info dictionary. PDF metadata is often empty, so an empty
 * result is normal and means the caller falls back to the file name.
 */
class PdfMetadataReader {

    fun read(file: File): BookMetadata {
        val bytes = scanBytes(file) ?: return BookMetadata(source = BookMetadata.SOURCE_NONE)
        val encrypted = ENCRYPT_REFERENCE.containsMatchIn(String(bytes, Charsets.ISO_8859_1))
        // An encrypted file's strings are ciphertext. Without a handler that can decrypt them
        // there is nothing here worth showing, so the file's own name is the answer.
        security = if (encrypted) PdfSecurity.of(bytes) else null
        if (encrypted && security == null) return BookMetadata(source = BookMetadata.SOURCE_NONE)
        val xmp = readXmp(bytes)
        if (xmp.hasAnything) return xmp.copy(source = BookMetadata.SOURCE_PDF_XMP)
        val info = readInfo(bytes)
        return if (info.hasAnything) info.copy(source = BookMetadata.SOURCE_PDF_INFO) else BookMetadata(source = BookMetadata.SOURCE_NONE)
    }

    private fun scanBytes(file: File): ByteArray? = try {
        val length = file.length()
        if (length <= MAX_SCAN) {
            file.readBytes()
        } else {
            val head = ByteArray(MAX_SCAN.toInt())
            val tail = ByteArray(MAX_SCAN.toInt())
            file.inputStream().use { input ->
                var read = 0
                while (read < head.size) {
                    val n = input.read(head, read, head.size - read)
                    if (n <= 0) break
                    read += n
                }
            }
            java.io.RandomAccessFile(file, "r").use { raf ->
                raf.seek(length - tail.size)
                raf.readFully(tail)
            }
            head + tail
        }
    } catch (_: Throwable) {
        null
    }

    /**
     * The XMP packet is XML in the file's own bytes. It is cut out as bytes and parsed as
     * bytes: viewing the file as ISO-8859-1 and encoding that view back to UTF-8 doubles every
     * non-ASCII byte, which is how an Arabic title turns into "Ù‚Ø§Ø¨ÙˆØ³".
     */
    private fun readXmp(bytes: ByteArray): BookMetadata {
        val start = indexOf(bytes, XMP_START) ?: return BookMetadata(source = BookMetadata.SOURCE_NONE)
        val endAt = indexOf(bytes, XMP_END, start) ?: return BookMetadata(source = BookMetadata.SOURCE_NONE)
        val packet = bytes.copyOfRange(start, endAt + XMP_END.size)
        val doc = parse(packet) ?: return BookMetadata(source = BookMetadata.SOURCE_NONE)

        val title = firstListItem(doc, DC, "title")?.takeIf { !PdfText.looksWrong(it) }
        val creators = listItems(doc, DC, "creator").filter { !PdfText.looksWrong(it) }
        val description = firstListItem(doc, DC, "description")?.takeIf { !PdfText.looksWrong(it) }
        val publisher = firstListItem(doc, DC, "publisher")?.takeIf { !PdfText.looksWrong(it) }
        val date = firstListItem(doc, DC, "date")
            ?: attributeValue(doc, XMP, "CreateDate")
            ?: attributeValue(doc, PDF, "CreationDate")

        return BookMetadata(
            title = title,
            author = creators.takeIf { it.isNotEmpty() }?.joinToString(", "),
            description = description?.take(2000),
            publisher = publisher,
            publishedYear = date?.let { YEAR.find(it)?.value?.toIntOrNull() },
            language = firstListItem(doc, DC, "language")?.takeIf { !PdfText.looksWrong(it) },
            identifier = firstListItem(doc, DC, "identifier")?.takeIf { !PdfText.looksWrong(it) },
            source = BookMetadata.SOURCE_PDF_XMP,
        )
    }

    /** Decrypts when the file is encrypted, then decodes; null when the result is not text. */
    private fun decodeBytes(raw: ByteArray): String? {
        val handler = security ?: return PdfText.decode(raw)
        val number = infoObjectNumber ?: return null
        val clear = handler.decrypt(number, 0, raw) ?: return null
        return PdfText.decode(clear)
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray, from: Int = 0): Int? {
        if (needle.isEmpty() || haystack.size < needle.size) return null
        var i = from.coerceAtLeast(0)
        while (i <= haystack.size - needle.size) {
            var j = 0
            while (j < needle.size && haystack[i + j] == needle[j]) j++
            if (j == needle.size) return i
            i++
        }
        return null
    }

    private fun parse(bytes: ByteArray): Document? = try {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
        }
        factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    } catch (_: Throwable) {
        null
    }

    private fun firstListItem(doc: Document, namespace: String, name: String): String? =
        listItems(doc, namespace, name).firstOrNull()

    private fun listItems(doc: Document, namespace: String, name: String): List<String> {
        val containers = doc.getElementsByTagNameNS(namespace, name)
        val out = mutableListOf<String>()
        for (i in 0 until containers.length) {
            val container = containers.item(i) as? Element ?: continue
            val items = container.getElementsByTagNameNS(RDF, "li")
            for (j in 0 until items.length) {
                items.item(j)?.textContent?.trim()?.takeIf { it.isNotBlank() }?.let { out += it }
            }
        }
        return out
    }

    private fun attributeValue(doc: Document, namespace: String, name: String): String? {
        val nodes = doc.getElementsByTagNameNS(namespace, name)
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as? Element ?: continue
            val value = element.textContent
            if (!value.isNullOrBlank()) return value.trim()
        }
        return null
    }

    private fun readInfo(bytes: ByteArray): BookMetadata {
        val text = String(bytes, Charsets.ISO_8859_1)
        val dictionary = infoDictionary(text) ?: return BookMetadata(source = BookMetadata.SOURCE_NONE)
        infoObjectNumber = INFO_REFERENCE.findAll(text).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
        val title = pdfStringAfter(dictionary, "/Title")
        val author = pdfStringAfter(dictionary, "/Author")
        val subject = pdfStringAfter(dictionary, "/Subject")
        return BookMetadata(
            title = title?.takeIf { it.isNotBlank() },
            author = author?.takeIf { it.isNotBlank() },
            description = subject?.takeIf { it.isNotBlank() }?.take(2000),
            // A creation date says when the file was written, not when the book was
            // published, so it is deliberately not turned into a publication year.
            source = BookMetadata.SOURCE_PDF_INFO,
        )
    }

    /**
     * The trailer names the Info object, and only that object's dictionary counts. Scanning
     * the whole file for /Title would pick up outline entries and annotations, which is how
     * a document with no metadata ends up with an invented title.
     */
    private fun infoDictionary(text: String): String? {
        val references = INFO_REFERENCE.findAll(text).toList()
        if (references.isEmpty()) return null
        val objectNumber = references.last().groupValues[1]
        val objectPattern = Regex("(?s)(?<![0-9])" + objectNumber + "\\s+0\\s+obj(.*?)endobj")
        return objectPattern.findAll(text).lastOrNull()?.groupValues?.get(1)
    }

    private fun pdfStringAfter(text: String, key: String): String? {
        var index = text.lastIndexOf(key)
        while (index >= 0) {
            val value = parseBytesAt(text, index + key.length)?.let { decodeBytes(it) }
            if (!value.isNullOrBlank() && !PdfText.looksWrong(value)) return value.trim()
            index = if (index == 0) -1 else text.lastIndexOf(key, index - 1)
        }
        return null
    }

    /**
     * The raw bytes of a PDF string, in either form: a literal `( ... )` with escapes, or a
     * `< ... >` hex string. Bytes, not chars, because the bytes are what carries the encoding.
     * The text is an ISO-8859-1 view of the file, so every char is exactly one byte.
     */
    internal fun parseBytesAt(text: String, from: Int): ByteArray? {
        var i = from
        while (i < text.length && text[i].isWhitespace()) i++
        if (i >= text.length) return null
        return when (text[i]) {
            '(' -> {
                val out = java.io.ByteArrayOutputStream()
                var depth = 1
                i++
                while (i < text.length && depth > 0) {
                    val c = text[i]
                    when {
                        c == '\\' && i + 1 < text.length -> {
                            val next = text[i + 1]
                            when (next) {
                                'n' -> out.write('\n'.code)
                                'r' -> out.write('\r'.code)
                                't' -> out.write('\t'.code)
                                'b' -> out.write('\b'.code)
                                'f' -> out.write(0x0C)
                                '(', ')', '\\' -> out.write(next.code)
                                in '0'..'7' -> {
                                    val oct = StringBuilder()
                                    var j = i + 1
                                    while (j < text.length && j < i + 4 && text[j] in '0'..'7') {
                                        oct.append(text[j]); j++
                                    }
                                    out.write((oct.toString().toIntOrNull(8) ?: 0) and 0xFF)
                                    i = j - 2
                                }
                                // A backslash before a line break joins the lines.
                                '\n' -> Unit
                                '\r' -> if (i + 2 < text.length && text[i + 2] == '\n') i++
                                else -> out.write(next.code and 0xFF)
                            }
                            i += 2
                        }
                        c == '(' -> { depth++; out.write(c.code); i++ }
                        c == ')' -> { depth--; if (depth > 0) out.write(c.code); i++ }
                        else -> { out.write(c.code and 0xFF); i++ }
                    }
                }
                out.toByteArray()
            }
            '<' -> {
                val close = text.indexOf('>', i)
                if (close < 0) return null
                val hex = text.substring(i + 1, close).filter { !it.isWhitespace() }
                if (hex.length < 2) return null
                ByteArray(hex.length / 2) { idx ->
                    hex.substring(idx * 2, idx * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
                }
            }
            else -> null
        }
    }

    /** Set for the length of one read: the file's security handler, when it has one. */
    private var security: PdfSecurity? = null
    private var infoObjectNumber: Int? = null

    private companion object {
        val ENCRYPT_REFERENCE = Regex("/Encrypt\\s+\\d+\\s+\\d+\\s+R")
        const val MAX_SCAN = 6L * 1024 * 1024
        const val DC = "http://purl.org/dc/elements/1.1/"
        const val XMP = "http://ns.adobe.com/xap/1.0/"
        const val PDF = "http://ns.adobe.com/pdf/1.3/"
        const val RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#"
        val YEAR = Regex("(\\d{4})")
        val INFO_REFERENCE = Regex("/Info\\s+(\\d+)\\s+0\\s+R")
        val XMP_START = "<x:xmpmeta".toByteArray(Charsets.ISO_8859_1)
        val XMP_END = "</x:xmpmeta>".toByteArray(Charsets.ISO_8859_1)
    }
}
