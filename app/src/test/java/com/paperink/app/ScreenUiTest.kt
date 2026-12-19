package com.paperink.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.designsystem.theme.ThemeMode
import com.paperink.core.model.Book
import com.paperink.core.model.ReadingStatus
import com.paperink.feature.library.LibraryScope
import com.paperink.feature.library.LibraryScreen
import com.paperink.feature.library.LibrarySort
import com.paperink.feature.library.LibraryState
import com.paperink.feature.library.LibraryView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The screens, driven rather than described.
 *
 * Every test here composes the real screen from the real module with real state and then looks
 * at what the person would see and touch. A test that only reads source and asserts on strings
 * proves nothing about whether a screen works, which is exactly the trap that was set last night.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
class ScreenUiTest {

    @get:Rule
    val compose = createComposeRule()

    private fun book(id: Long, title: String, status: ReadingStatus, favorite: Boolean = false) =
        Book(id = id, title = title, author = "Marcus Aurelius", status = status, favorite = favorite)

    private fun library(state: LibraryState, onOpen: (Long) -> Unit = {}) {
        compose.setContent {
            PaperTheme(mode = ThemeMode.LIGHT) {
                LibraryScreen(
                    state = state,
                    onOpenBook = onOpen,
                    onToggleSelection = {},
                    onClearSelection = {},
                    onQueryChange = {},
                    onToggleSearch = {},
                    onFilter = { _, _ -> },
                    onSort = {},
                    onView = {},
                    onOpenMenu = {},
                    onOpenPanel = {},
                    onApplyStatus = {},
                    onAddToCollection = {},
                    onDelete = {},
                    onAddBook = {},
                    onImport = {},
                    onDismissMessage = {},
                    onRescanMissing = {},
                )
            }
        }
    }

    @Test
    fun `the library shows the books it was given`() {
        library(
            LibraryState(
                isLoading = false,
                books = listOf(
                    book(1, "Meditations", ReadingStatus.READING),
                    book(2, "The Prophet", ReadingStatus.WANT_TO_READ),
                ),
                totalCount = 2,
            ),
        )
        compose.onNodeWithText("Meditations").assertIsDisplayed()
        compose.onNodeWithText("The Prophet").assertIsDisplayed()
    }

    @Test
    fun `tapping a book on the shelf opens that book`() {
        var opened: Long? = null
        library(
            LibraryState(
                isLoading = false,
                books = listOf(book(7, "Walden", ReadingStatus.READING)),
                totalCount = 1,
            ),
        ) { id -> opened = id }
        compose.onNodeWithText("Walden").performClick()
        assertEquals(7L, opened)
    }

    @Test
    fun `an empty library says so instead of showing nothing`() {
        library(LibraryState(isLoading = false, books = emptyList(), totalCount = 0))
        compose.onNodeWithText("مفيش حاجة هنا لسه", substring = true).assertExists()
    }

    @Test
    fun `the settings row for online details turns it off when tapped`() {
        var asked: Boolean? = null
        compose.setContent {
            PaperTheme(mode = ThemeMode.LIGHT) {
                SettingsScreen(
                    state = SettingsState(
                        language = "ar",
                        theme = "light",
                        onlineMetadata = true,
                        versionName = "0.7.14",
                        packageName = "com.paperink",
                    ),
                    onLanguage = {},
                    onTheme = {},
                    onFontScale = {},
                    onScanFolder = {},
                    onOnlineMetadata = { value -> asked = value },
                    onChangePicture = {},
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText("بيانات الكتب من الإنترنت").performClick()
        assertEquals(false, asked)
    }

    @Test
    fun `the liked shelf is on the library and opening it asks for liked books`() {
        var asked: LibraryScope? = null
        compose.setContent {
            PaperTheme(mode = ThemeMode.LIGHT) {
                LibraryScreen(
                    state = LibraryState(
                        isLoading = false,
                        books = listOf(book(1, "Meditations", ReadingStatus.READING, favorite = true)),
                        totalCount = 1,
                        likedCount = 1,
                        statusCounts = mapOf(ReadingStatus.READING to 1),
                    ),
                    onOpenBook = {},
                    onToggleSelection = {},
                    onClearSelection = {},
                    onQueryChange = {},
                    onToggleSearch = {},
                    onFilter = { _, scope -> asked = scope },
                    onSort = {},
                    onView = {},
                    onOpenMenu = {},
                    onOpenPanel = {},
                    onApplyStatus = {},
                    onAddToCollection = {},
                    onDelete = {},
                    onAddBook = {},
                    onImport = {},
                    onDismissMessage = {},
                    onRescanMissing = {},
                )
            }
        }
        // The chip is the one on the filter row; if a title on the shelf happens to contain the
        // same word, the row's chip is the first of them in reading order.
        compose.onAllNodesWithText("عجبني", substring = true)[0].performClick()
        assertEquals(LibraryScope.LIKED, asked)
    }
}
