package com.paperink.core.data.metadata

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater

/**
 * Asks a PDF whether it carries a text layer.
 *
 * A scanned book is a book: its pages are pictures of text, so the reader OCRs it page by page,
 * which works but costs time. Knowing before he opens it is the difference between a book with
 * a cost and a book that looks broken. This counts the text-showing operators (`Tj`, `TJ`) in
 * the streams it can read; a PDF whose streams hold none of them is a scan.
 *
 * It reads the head of the file, not all of it, so a large book may carry its text layer past
 * what was read. The answer is therefore "no text found in what was read", and the caller is
 * told that rather than being told the file has no text at all.
 */
object PdfTextProbe {

    /** What one look at a PDF found. */
    data class Result(
        val textOperators: Int,
        val streamsRead: Int,
        val compressedStreams: Int,
    ) {
        /**
         * True when text was found. A PDF with no readable stream at all is not called a scan:
         * nothing was learned, and guessing "scan" would put a cost on a book that may not
         * have one.
         */
        val hasTextLayer: Boolean? get() = if (streamsRead == 0) null else textOperators > 0
    }

    fun probe(file: File): Result = probeBytes(readHead(file))

    fun probeBytes(bytes: ByteArray): Result {
        var operators = 0
        var streams = 0
        var compressed = 0
        var from = 0
        while (streams < MAX_STREAMS) {
            val at = indexOf(bytes, STREAM, from)
            if (at < 0) break
            // "stream" also sits inside "endstream"; that one ends a stream, it does not start one.
            if (at >= 3 && bytes[at - 3] == 'e'.code.toByte() && bytes[at - 2] == 'n'.code.toByte() &&
                bytes[at - 1] == 'd'.code.toByte()
            ) {
                from = at + STREAM.size
                continue
            }
            var dataStart = at + STREAM.size
            if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) dataStart++
            val end = indexOf(bytes, ENDSTREAM, dataStart)
            if (end < 0) break
            streams++
            val dictionaryFrom = (at - 200).coerceAtLeast(0)
            val dictionary = String(bytes, dictionaryFrom, at - dictionaryFrom, Charsets.ISO_8859_1)
            val raw = bytes.copyOfRange(dataStart, end)
            val inflated = if (dictionary.contains("FlateDecode")) {
                compressed++
                inflate(raw)
            } else {
                raw
            }
            // An image stream is the picture on the page, not text on it. Inflating one and
            // looking for operators inside raw pixels is how a scan gets counted as text.
            val isImage = dictionary.contains("/Image") || dictionary.contains("/DCTDecode")
            if (!isImage && inflated != null && inflated.isNotEmpty()) {
                operators += countTextOperators(inflated)
            }
            from = end + ENDSTREAM.size
        }
        return Result(textOperators = operators, streamsRead = streams, compressedStreams = compressed)
    }

    /**
     * Counts real text-showing operators, not the two letters wherever they appear.
     *
     * `Tj` and `TJ` only mean something when they follow their operand: a string for `Tj`, an
     * array for `TJ`. Bare substrings turn up in font programs and in pixel data by chance, and
     * a coincidence there would call a scan a text book.
     */
    private fun countTextOperators(data: ByteArray): Int {
        var count = 0
        var i = 0
        while (i < data.size - 1) {
            val a = data[i]
            if (a == 'T'.code.toByte()) {
                val b = data[i + 1]
                if (b == 'j'.code.toByte() && precedingNonSpace(data, i) == ')'.code.toByte()) count++
                if (b == 'J'.code.toByte() && precedingNonSpace(data, i) == ']'.code.toByte()) count++
            }
            i++
        }
        return count
    }

    private fun precedingNonSpace(data: ByteArray, at: Int): Byte? {
        var i = at - 1
        while (i >= 0) {
            val c = data[i]
            if (c != ' '.code.toByte() && c != '\n'.code.toByte() && c != '\r'.code.toByte() &&
                c != '\t'.code.toByte()
            ) {
                return c
            }
            i--
        }
        return null
    }

    private fun inflate(raw: ByteArray): ByteArray? = try {
        val inflater = Inflater()
        try {
            inflater.setInput(raw)
            val out = ByteArrayOutputStream(raw.size * 2 + 64)
            val buffer = ByteArray(16 * 1024)
            while (!inflater.finished()) {
                val read = inflater.inflate(buffer)
                if (read == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buffer, 0, read)
                    if (out.size() > MAX_STREAM_BYTES) break
                }
            }
            out.toByteArray()
        } finally {
            inflater.end()
        }
    } catch (_: Throwable) {
        null
    }

    private fun readHead(file: File): ByteArray = try {
        val length = file.length().coerceAtMost(MAX_PROBE_BYTES)
        val out = ByteArray(length.toInt())
        file.inputStream().use { input ->
            var read = 0
            while (read < out.size) {
                val n = input.read(out, read, out.size - read)
                if (n <= 0) break
                read += n
            }
            if (read < out.size) out.copyOf(read) else out
        }
    } catch (_: Throwable) {
        ByteArray(0)
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray, from: Int = 0): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        var i = from.coerceAtLeast(0)
        val last = haystack.size - needle.size
        while (i <= last) {
            var j = 0
            while (j < needle.size && haystack[i + j] == needle[j]) j++
            if (j == needle.size) return i
            i++
        }
        return -1
    }

    private const val MAX_PROBE_BYTES = 8L * 1024 * 1024
    private const val MAX_STREAM_BYTES = 2 * 1024 * 1024
    private const val MAX_STREAMS = 60
    private val STREAM = "stream".toByteArray(Charsets.ISO_8859_1)
    private val ENDSTREAM = "endstream".toByteArray(Charsets.ISO_8859_1)
}
