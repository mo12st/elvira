package com.paperink.core.data.metadata

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubStructureTest {

    private val container = """
        <?xml version="1.0" encoding="UTF-8"?>
        <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
          <rootfiles>
            <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
          </rootfiles>
        </container>
    """.trimIndent()

    private fun opf(spine: String, manifest: String) = """
        <?xml version="1.0" encoding="UTF-8"?>
        <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">
          <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
            <dc:title>A Book</dc:title><dc:identifier id="id">urn:uuid:1</dc:identifier>
          </metadata>
          <manifest>$manifest</manifest>
          <spine>$spine</spine>
        </package>
    """.trimIndent()

    private fun archive(vararg entries: Pair<String, String>): ZipFile {
        val file = File.createTempFile("epub-structure", ".epub")
        file.deleteOnExit()
        ZipOutputStream(file.outputStream()).use { out ->
            for ((name, body) in entries) {
                out.putNextEntry(ZipEntry(name))
                out.write(body.toByteArray())
                out.closeEntry()
            }
        }
        return ZipFile(file)
    }

    private fun valid(): ZipFile = archive(
        "mimetype" to "application/epub+zip",
        "META-INF/container.xml" to container,
        "OEBPS/content.opf" to opf(
            spine = """<itemref idref="ch1"/>""",
            manifest = """<item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>""",
        ),
        "OEBPS/chapter1.xhtml" to "<html><body><p>Text</p></body></html>",
    )

    @Test
    fun `a real epub passes`() {
        assertTrue(EpubStructure.validate(valid()))
    }

    @Test
    fun `a zip of html with no container is refused`() {
        assertFalse(EpubStructure.validate(archive("book.html" to "<html><body>x</body></html>")))
    }

    @Test
    fun `a container naming a missing package document is refused`() {
        assertFalse(EpubStructure.validate(archive("META-INF/container.xml" to container)))
    }

    @Test
    fun `a package document with no spine is refused`() {
        assertFalse(
            EpubStructure.validate(
                archive(
                    "META-INF/container.xml" to container,
                    "OEBPS/content.opf" to opf(
                        spine = "",
                        manifest = """<item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>""",
                    ),
                    "OEBPS/chapter1.xhtml" to "<html/>",
                ),
            ),
        )
    }

    @Test
    fun `a spine pointing at a document that is not in the archive is refused`() {
        assertFalse(
            EpubStructure.validate(
                archive(
                    "META-INF/container.xml" to container,
                    "OEBPS/content.opf" to opf(
                        spine = """<itemref idref="ch1"/>""",
                        manifest = """<item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>""",
                    ),
                ),
            ),
        )
    }

    @Test
    fun `a spine naming an id that is not in the manifest is refused`() {
        assertFalse(
            EpubStructure.validate(
                archive(
                    "META-INF/container.xml" to container,
                    "OEBPS/content.opf" to opf(
                        spine = """<itemref idref="ghost"/>""",
                        manifest = """<item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>""",
                    ),
                    "OEBPS/chapter1.xhtml" to "<html/>",
                ),
            ),
        )
    }

    @Test
    fun `an archive with too many entries is refused before anything is parsed`() {
        val many = (0..EpubStructure.MAX_ENTRIES).map { "part/$it.txt" to "x" }.toTypedArray()
        assertFalse(EpubStructure.validate(archive(*many)))
    }

    @Test
    fun `an epub whose package document is not well formed is refused`() {
        assertFalse(
            EpubStructure.validate(
                archive(
                    "META-INF/container.xml" to container,
                    "OEBPS/content.opf" to "<package><manifest>",
                    "OEBPS/chapter1.xhtml" to "<html/>",
                ),
            ),
        )
    }
}
