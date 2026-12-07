package com.paperink.core.data.metadata

import java.security.MessageDigest

/**
 * The standard security handler, for files whose strings are encrypted.
 *
 * A PDF can be encrypted with an empty user password: anyone may open it, but every string in
 * the file is ciphertext until it is decrypted with a key derived from the document's own
 * parameters. Handing that ciphertext to a text decoder is what turns a title into rubble, so
 * the reader decrypts first and refuses the metadata outright when it cannot.
 *
 * Only the RC4 revisions are handled here (V1, V2, and V4 with the RC4 crypt filter). AES
 * files return null, and the caller falls back to the file name rather than showing noise.
 */
internal class PdfSecurity private constructor(
    private val key: ByteArray,
    private val revision: Int,
) {

    fun decrypt(objectNumber: Int, generation: Int, data: ByteArray): ByteArray? {
        if (data.isEmpty()) return ByteArray(0)
        val objectKey = objectKey(objectNumber, generation)
        return rc4(objectKey, data)
    }

    private fun objectKey(objectNumber: Int, generation: Int): ByteArray {
        val extra = byteArrayOf(
            (objectNumber and 0xFF).toByte(),
            ((objectNumber shr 8) and 0xFF).toByte(),
            ((objectNumber shr 16) and 0xFF).toByte(),
            (generation and 0xFF).toByte(),
            ((generation shr 8) and 0xFF).toByte(),
        )
        val digest = MessageDigest.getInstance("MD5")
        digest.update(key)
        digest.update(extra)
        val hash = digest.digest()
        val length = minOf(hash.size, minOf(key.size + 5, 16))
        return hash.copyOf(length)
    }

    private fun rc4(key: ByteArray, data: ByteArray): ByteArray {
        val s = IntArray(256) { it }
        var j = 0
        for (i in 0 until 256) {
            j = (j + s[i] + (key[i % key.size].toInt() and 0xFF)) and 0xFF
            val tmp = s[i]; s[i] = s[j]; s[j] = tmp
        }
        val out = ByteArray(data.size)
        var a = 0
        var b = 0
        for (k in data.indices) {
            a = (a + 1) and 0xFF
            b = (b + s[a]) and 0xFF
            val tmp = s[a]; s[a] = s[b]; s[b] = tmp
            out[k] = (data[k].toInt() xor s[(s[a] + s[b]) and 0xFF]).toByte()
        }
        return out
    }

    companion object {
        /** The padding string every PDF password is padded with, per the specification. */
        private val PAD = byteArrayOf(
            0x28, 0xBF.toByte(), 0x4E, 0x5E, 0x4E, 0x75, 0x8A.toByte(), 0x41,
            0x64, 0x00, 0x4E, 0x56, 0xFF.toByte(), 0xFA.toByte(), 0x01, 0x08,
            0x2E, 0x2E, 0x00, 0xB6.toByte(), 0xD0.toByte(), 0x68, 0x3E, 0x80.toByte(),
            0x2F, 0x0C, 0xA9.toByte(), 0xFE.toByte(), 0x64, 0x53, 0x69, 0x7A,
        )

        /** Null when the file is not encrypted, or is encrypted in a way not handled here. */
        fun of(fileBytes: ByteArray): PdfSecurity? {
            val text = String(fileBytes, Charsets.ISO_8859_1)
            val reference = Regex("/Encrypt\\s+(\\d+)\\s+(\\d+)\\s+R").find(text) ?: return null
            val objectNumber = reference.groupValues[1]
            val dictionary = Regex(
                "(?s)(?<![0-9])" + objectNumber + "\\s+0\\s+obj(.*?)endobj",
            ).findAll(text).lastOrNull()?.groupValues?.get(1) ?: return null

            if (!Regex("/Filter\\s*/Standard").containsMatchIn(dictionary)) return null
            val v = number(dictionary, "V") ?: 0
            val r = number(dictionary, "R") ?: return null
            if (r !in 2..4) return null
            if (v == 4 && !Regex("/CFM\\s*/V2").containsMatchIn(dictionary)) return null
            if (v == 4 && Regex("/CFM\\s*/AESV2").containsMatchIn(dictionary)) return null

            val o = hex(dictionary, "O") ?: return null
            val p = number(dictionary, "P") ?: return null
            val id = Regex("/ID\\s*\\[\\s*<([0-9A-Fa-f\\s]+)>").find(text)
                ?.groupValues?.get(1)?.let { fromHex(it) } ?: return null
            val keyLength = when (r) {
                2 -> 5
                else -> ((number(dictionary, "Length") ?: 40) / 8).coerceIn(5, 16)
            }

            val digest = MessageDigest.getInstance("MD5")
            digest.update(PAD)
            digest.update(o)
            digest.update(
                byteArrayOf(
                    (p and 0xFF).toByte(),
                    ((p shr 8) and 0xFF).toByte(),
                    ((p shr 16) and 0xFF).toByte(),
                    ((p shr 24) and 0xFF).toByte(),
                ),
            )
            digest.update(id)
            var key = digest.digest()
            if (r >= 3) {
                repeat(50) {
                    val round = MessageDigest.getInstance("MD5")
                    round.update(key.copyOf(keyLength))
                    key = round.digest()
                }
            }
            return PdfSecurity(key.copyOf(keyLength), r)
        }

        private fun number(text: String, name: String): Int? =
            Regex("/$name\\s+(-?\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()

        private fun hex(text: String, name: String): ByteArray? =
            Regex("/$name\\s*<([0-9A-Fa-f\\s]+)>").find(text)?.groupValues?.get(1)?.let { fromHex(it) }

        private fun fromHex(value: String): ByteArray {
            val clean = value.filter { !it.isWhitespace() }
            return ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }
    }
}
