package com.paperink.app

import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * A language change on a real activity, the way the phone does it: the framework rebuilds the
 * screen, and what must not happen is the rebuild putting the old language back.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = PaperInkApplication::class)
class LocaleChangeTest {

    private val app: PaperInkApplication
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        runBlocking { app.container.preferences.setLanguage("system") }
    }

    @After
    fun tearDown() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        runBlocking { app.container.preferences.setLanguage("system") }
    }

    private fun settle() {
        repeat(5) { shadowOf(Looper.getMainLooper()).idle() }
    }

    /**
     * The regression this exists for: the store answers a moment after the screen is built, and
     * an unanswered store must not be read as "follow the phone". When it was, the rebuild
     * applied the phone's language, which cleared the choice, which the next rebuild applied
     * again, and the language flipped back and forth for ever.
     */
    @Test
    fun `a stored english choice is applied at launch and holds across a rebuild`() {
        runBlocking { app.container.preferences.setLanguage("en") }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()
        assertEquals("en", AppCompatDelegate.getApplicationLocales().toLanguageTags())

        controller.recreate()
        settle()
        assertEquals("en", AppCompatDelegate.getApplicationLocales().toLanguageTags())

        controller.recreate()
        settle()
        assertEquals("en", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        controller.pause().stop().destroy()
    }

    @Test
    fun `choosing arabic keeps arabic after the app rebuilds`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()

        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        settle()

        assertEquals("ar", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        controller.pause().stop().destroy()
    }

    @Test
    fun `going back to english keeps english`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()

        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        settle()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        settle()

        assertEquals("en", AppCompatDelegate.getApplicationLocales().toLanguageTags())
        controller.pause().stop().destroy()
    }
}
