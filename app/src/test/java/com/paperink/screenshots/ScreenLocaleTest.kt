package com.paperink.screenshots

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every screen follows the app's language, checked one screen at a time.
 *
 * The screenshots in `snapshots/images` are rendered in Arabic and in English for each screen. A
 * screen that stopped following the language would render the same picture twice, and the
 * renderer writes the same bytes for the same picture, so identical files mean the screen drew
 * the same thing in both languages. This is the per-screen half of the language tests; the
 * activity tests cover the switching itself.
 */
class ScreenLocaleTest {

    private val images = File("src/test/snapshots/images")

    private fun shots(): List<File> =
        images.listFiles { file -> file.name.endsWith(".png") }?.sortedBy { it.name } ?: emptyList()

    /** `..._home_home_light_ar.png` and `..._home_home_light_en.png` are one screen, two languages. */
    private fun baseOf(name: String): String? = when {
        name.endsWith("_ar.png") -> name.removeSuffix("_ar.png")
        name.endsWith("_en.png") -> name.removeSuffix("_en.png")
        else -> null
    }

    @Test
    fun `every screen that has both languages renders them differently`() {
        val byBase = shots()
            .mapNotNull { file -> baseOf(file.name)?.let { it to file } }
            .groupBy({ it.first }, { it.second })
        val pairs = byBase.filter { (_, files) ->
            files.any { it.name.endsWith("_ar.png") } && files.any { it.name.endsWith("_en.png") }
        }
        assertTrue("no Arabic and English pairs to compare", pairs.isNotEmpty())
        pairs.forEach { (base, files) ->
            val arabic = files.first { it.name.endsWith("_ar.png") }
            val english = files.first { it.name.endsWith("_en.png") }
            assertTrue(
                "$base renders the same in Arabic and English, so it is not following the language",
                !arabic.readBytes().contentEquals(english.readBytes()),
            )
        }
    }

    @Test
    fun `every screen rendered in english is also rendered in arabic`() {
        val names = shots().map { it.name }
        assertTrue("no screenshots at all", names.isNotEmpty())
        val missing = names
            .filter { it.endsWith("_en.png") }
            .map { it.removeSuffix("_en.png") }
            .filter { base -> names.none { it == "${base}_ar.png" } }
        assertTrue("screens with no Arabic render: ${missing.joinToString(", ")}", missing.isEmpty())
    }
}
