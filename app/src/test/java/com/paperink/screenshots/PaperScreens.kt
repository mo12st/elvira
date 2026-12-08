package com.paperink.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.LayoutDirection
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.designsystem.theme.ThemeMode
import com.paperink.core.data.repo.LibraryStats
import com.paperink.core.model.BookFormat
import com.paperink.core.model.ReadingStatus
import com.paperink.feature.collections.CollectionDetailScreen
import com.paperink.feature.collections.CollectionDetailState
import com.paperink.feature.collections.CollectionsScreen
import com.paperink.feature.collections.CollectionsState
import com.paperink.feature.details.BookDetailsScreen
import com.paperink.feature.details.BookDetailsState
import com.paperink.feature.home.Greeting
import com.paperink.feature.home.HomeScreen
import com.paperink.feature.home.HomeState
import com.paperink.feature.library.BookEditorScreen
import com.paperink.feature.library.BookFolder
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import com.paperink.app.BottomBar
import com.paperink.app.ProfileScreen
import com.paperink.app.ProfileState
import com.paperink.app.NoteItem
import com.paperink.app.NotesScreen
import com.paperink.app.VocabularyLookup
import com.paperink.app.QuoteItem
import com.paperink.app.QuotesScreen
import com.paperink.app.SettingsScreen
import com.paperink.app.SettingsState
import com.paperink.app.AppTextScale
import com.paperink.app.VocabularyItem
import com.paperink.app.VocabularyScreen
import com.paperink.app.reader.ReaderContent
import com.paperink.app.reader.ReaderProblem
import com.paperink.app.reader.ReaderScreen
import com.paperink.app.reader.ReaderState
import com.paperink.core.data.reader.ReaderDocument
import com.paperink.feature.library.ScanMessage
import com.paperink.feature.library.LibraryScope
import com.paperink.feature.library.BookEditorState
import com.paperink.feature.library.ImportProgress
import com.paperink.feature.library.LibraryScreen
import com.paperink.feature.library.LibrarySort
import com.paperink.feature.library.LibraryState
import com.paperink.feature.library.LibraryView
import org.junit.Rule
import org.junit.Test

/**
 * Renders every Phase 1 screen at the phone's size (411dp wide, 891dp tall)
 * in both themes and both languages, straight from the real composables.
 */
class PaperScreens {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("en", rtl = false),
        theme = "android:Theme.Material.NoActionBar",
    )

    private fun phone(locale: String, rtl: Boolean) = DeviceConfig(
        screenWidth = 822,
        screenHeight = 1782,
        xdpi = 320,
        ydpi = 320,
        density = Density.XHIGH,
        locale = locale,
        layoutDirection = if (rtl) LayoutDirection.RTL else LayoutDirection.LTR,
    )

    private fun shoot(screen: String, content: @Composable (dark: Boolean) -> Unit) {
        for (dark in listOf(false, true)) {
            for ((locale, rtl) in listOf("en" to false, "ar" to true)) {
                paparazzi.unsafeUpdateConfig(deviceConfig = phone(locale, rtl))
                val mode = if (dark) "dark" else "light"
                paparazzi.snapshot(name = "${screen}_${mode}_$locale") {
                    PaperTheme(mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                        content(dark)
                    }
                }
            }
        }
    }

    private val books = Fixtures.books()
    private val imported = Fixtures.importedEpub()
    private val collections = Fixtures.collections()

    @Test
    fun home() = shoot("home") { dark ->
        HomeScreen(
            state = HomeState(
                isLoading = false,
                greeting = Greeting.EVENING,
                todayMillis = 1_796_500_000_000L,
                currentlyReading = books.first(),
                recentlyAdded = books.take(8),
                favorites = books.filter { it.favorite },
                recentlyFinished = books.filter { it.status == ReadingStatus.FINISHED },
                collections = collections,
                totalBooks = books.size,
            ),
            isDark = dark,
            onOpenBook = {},
            onOpenLibrary = {},
            onOpenCollection = {},
            onAddBook = {},
            onToggleTheme = {},
        )
    }

    @Test
    fun homeEmpty() = shoot("home_empty") { dark ->
        HomeScreen(
            state = HomeState(isLoading = false, greeting = Greeting.MORNING, todayMillis = 1_796_500_000_000L),
            isDark = dark,
            onOpenBook = {},
            onOpenLibrary = {},
            onOpenCollection = {},
            onAddBook = {},
            onToggleTheme = {},
        )
    }

    @Test
    fun libraryGrid() = shoot("library_grid") { _ -> Library(state(LibraryView.GRID)) }

    @Test
    fun libraryImportProgress() = shoot("library_import_progress") { _ ->
        Library(state(LibraryView.GRID).copy(importProgress = ImportProgress(2, 5, "alice.epub")))
    }

    @Test
    fun libraryScanPrompt() = shoot("library_scan_prompt") { _ -> Library(state(LibraryView.GRID)) }

    @Test
    fun libraryScanFolder() = shoot("library_scan_folder") { _ ->
        Library(
            state(LibraryView.GRID).copy(
                folder = BookFolder(uri = "content://com.android.externalstorage.documents/tree/primary%3ADownload", name = "Download"),
                scanning = true,
                scanFound = 12,
            ),
        )
    }

    /**
     * The chips for scans and unreadable files, and the mark on a scanned book.
     *
     * This frame exists to look at the row itself: that a scan chip appears only when there are
     * scans, that the junk chip appears only when something was recorded as unreadable, and that
     * the first chip is not cut off at the edge.
     */
    @Test
    fun libraryScanAndJunkChips() = shoot("library_scan_junk_chips") { _ ->
        val withScans = books.mapIndexed { index, book ->
            if (index < 2) book.copy(bookClass = com.paperink.core.model.BookClass.SCAN) else book
        }
        Library(
            state(LibraryView.GRID, withScans).copy(
                scanCount = 2,
                junkCount = 1,
                scope = LibraryScope.SCANS,
            ),
        )
    }

    @Test
    fun libraryList() = shoot("library_list") { _ -> Library(state(LibraryView.LIST)) }

    @Test
    fun libraryShelf() = shoot("library_shelf") { _ -> Library(state(LibraryView.SHELF)) }

    private fun state(
        view: LibraryView,
        books: List<com.paperink.core.model.Book> = this.books,
        missingMetadata: Int = 0,
    ) = LibraryState(
        isLoading = false,
        books = books,
        totalCount = books.size,
        missingMetadata = missingMetadata,
        sort = LibrarySort.RECENT,
        view = view,
        collections = collections,
    )

    @Composable
    private fun Library(state: LibraryState) {
        LibraryScreen(
            state = state,
            onOpenBook = {},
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
            phoneAccess = true,
            onRequestPhoneAccess = {},
        )
    }

    @Test
    fun profile() = shoot("profile") { _ ->
        ProfileScreen(
            state = ProfileState(name = "Reader", avatarPath = null),
            onEditName = {},
            onOpenSettings = {},
        )
    }

    @Test
    fun profileEmpty() = shoot("profile_empty") { _ ->
        ProfileScreen(state = ProfileState(), onEditName = {}, onOpenSettings = {})
    }

    @Test
    fun settings() = shoot("settings") { _ ->
        SettingsScreen(
            state = SettingsState(
                language = "system", theme = "light", fontScale = "default",
                folderName = "Download", versionName = "0.6.0", packageName = "com.paperink",
                hasAvatar = false,
            ),
            onLanguage = {}, onTheme = {}, onFontScale = {}, 
            onScanFolder = {}, onChangePicture = {}, onBack = {},
        )
    }

    /** The built settings screen, as he sees it: Arabic, right to left, with the real values. */
    @Test
    fun settingsArabic() {
        paparazzi.unsafeUpdateConfig(deviceConfig = phone("ar", rtl = true))
        paparazzi.snapshot(name = "settings_built_ar") {
            PaperTheme(mode = ThemeMode.LIGHT) {
                SettingsScreen(
                    state = SettingsState(
                        language = "system", theme = "system", fontScale = "default",
                        folderName = null, versionName = "0.7.6", packageName = "com.paperink",
                        hasAvatar = false,
                    ),
                    onLanguage = {}, onTheme = {}, onFontScale = {}, 
                    onScanFolder = {}, onChangePicture = {}, onBack = {},
                )
            }
        }
    }

    /** The picker behind the language row: the options, the current one marked. */
    @Test
    fun settingsPicker() {
        paparazzi.unsafeUpdateConfig(deviceConfig = phone("ar", rtl = true))
        paparazzi.snapshot(name = "settings_built_picker_ar") {
            PaperTheme(mode = ThemeMode.LIGHT) {
                // The real screen behind the real sheet, so the dimming is what he will see.
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().fillMaxHeight()) {
                    SettingsScreen(
                        state = SettingsState(
                            language = "system", theme = "system", fontScale = "default",
                            folderName = null, versionName = "0.7.6", packageName = "com.paperink",
                            hasAvatar = false,
                        ),
                        onLanguage = {}, onTheme = {}, onFontScale = {}, 
                        onScanFolder = {}, onChangePicture = {}, onBack = {},
                    )
                    com.paperink.app.PickerSheet(
                        title = "اللغة",
                        options = listOf("system" to "حسب النظام", "en" to "English", "ar" to "العربية"),
                        current = "system",
                        onPick = {},
                        onClose = {},
                    )
                }
            }
        }
    }

    @Test
    fun libraryEmpty() = shoot("library_empty") { _ ->
        Library(
            LibraryState(
                isLoading = false,
                books = emptyList(),
                totalCount = 0,
                sort = LibrarySort.RECENT,
                view = LibraryView.GRID,
                // A fresh install: no folder chosen, nothing on the shelf.
                folder = null,
            ),
        )
    }

    @Test
    fun libraryScanReport() = shoot("library_scan_report") { _ ->
        Library(
            state(LibraryView.GRID).copy(
                folder = BookFolder(
                    uri = "content://com.android.externalstorage.documents/tree/primary%3ADownload",
                    name = "Download",
                ),
                scanMessage = ScanMessage(
                    folder = "Download",
                    found = 0,
                    added = 0,
                    duplicates = 0,
                    seen = 14,
                    skipped = 14,
                    skippedNames = listOf("IMG_2041.jpg", "invoice.pdf.zip", "notes.docx"),
                    unreadableFolders = 0,
                    hiddenFolders = 1,
                    tooDeepFolders = 0,
                    heldNothing = false,
                    nothingCouldBeRead = false,
                ),
            ),
        )
    }

    @Test
    fun readerText() = shoot("reader_text") { _ ->
        ReaderScreen(
            state = ReaderState(
                content = ReaderContent.Text(
                    title = "Alice's Adventures in Wonderland",
                    document = alice(),
                    startOffset = 0,
                ),
                fontScale = "default",
            ),
            onBack = {},
            onParagraphVisible = {},
            onPageChanged = {},
        )
    }

    @Test
    fun readerPdf() = shoot("reader_pdf") { _ ->
        ReaderScreen(
            state = ReaderState(
                content = ReaderContent.Pdf(
                    title = "IMG_0001.pdf",
                    file = java.io.File("/tmp/none.pdf"),
                    pages = 126,
                    startPage = 0,
                ),
                page = 0,
                ocr = com.paperink.core.data.ocr.OcrProgress(total = 126, done = 19),
            ),
            onBack = {},
            onParagraphVisible = {},
            onPageChanged = {},
        )
    }

    @Test
    fun readerTextLarge() = shoot("reader_text_large") { _ ->
        ReaderScreen(
            state = ReaderState(
                content = ReaderContent.Text(
                    title = "Alice's Adventures in Wonderland",
                    document = alice(),
                    startOffset = 0,
                ),
                fontScale = "large",
            ),
            onBack = {},
            onParagraphVisible = {},
            onPageChanged = {},
        )
    }

    @Test
    fun readerFailed() = shoot("reader_failed") { _ ->
        ReaderScreen(
            state = ReaderState(content = ReaderContent.Failed(ReaderProblem.UNREADABLE)),
            onBack = {},
            onParagraphVisible = {},
            onPageChanged = {},
        )
    }


    /**
     * A passage he kept, painted on the page when he reopens the book.
     *
     * The quote is real text from the test EPUB at the offset it was kept at, so the frame shows
     * the same mechanism the reader uses: the stored place, found again and marked.
     */
    @Test
    fun readerTextWithQuote() = shoot("reader_text_quote") { _ ->
        val document = alice()
        val paragraph = document.paragraphs.firstOrNull { it.text.length > 200 }
            ?: document.paragraphs.first()
        val from = paragraph.text.indexOf(',')
        val passage = paragraph.text.substring(
            if (from > 0) from + 1 else 0,
            minOf(paragraph.text.length, (if (from > 0) from + 1 else 0) + 60),
        ).trim()
        ReaderScreen(
            state = ReaderState(
                content = ReaderContent.Text(
                    title = "Alice's Adventures in Wonderland",
                    document = document,
                    startOffset = 0,
                ),
                fontScale = "default",
                keptQuotes = listOf(
                    com.paperink.core.data.reader.QuoteHighlights.Kept(
                        text = passage,
                        position = paragraph.start + paragraph.text.indexOf(passage),
                        positionKind = com.paperink.core.data.reader.QuoteHighlights.KeptRules.OFFSET,
                    ),
                ),
            ),
            onBack = {},
            onParagraphVisible = {},
            onPageChanged = {},
        )
    }

    /**
     * The translation sheet in the state that asks before downloading anything: the original
     * sentence is real text from the test EPUB, and no translation is shown because none exists.
     */
    @Test
    fun translationSheet() {
        val document = com.paperink.core.data.reader.EpubTextExtractor.read(aliceFile())
        val paragraph = document?.paragraphs?.getOrNull(1)?.text.orEmpty()
        listOf("en" to false, "ar" to true).forEach { (locale, rtl) ->
            paparazzi.unsafeUpdateConfig(deviceConfig = phone(locale, rtl))
            paparazzi.snapshot(name = "reader_translation_$locale") {
                PaperTheme(mode = ThemeMode.LIGHT) {
                    com.paperink.app.reader.TranslationSheet(
                        state = com.paperink.app.reader.TranslationState(
                            original = paragraph,
                            problem = com.paperink.app.reader.TranslationProblem.NEEDS_WIFI,
                        ),
                        onClose = {},
                        onRetry = {},
                    )
                }
            }
        }
    }


    /**
     * The vocabulary that grows out of his reading, with real words and their real meanings. The
     * places are pages of the book in the fixtures, so a row's line reads the way it will read.
     */
    @Test
    fun vocabularyScreen() {
        val words = listOf(
            VocabularyItem(
                id = 1L,
                bookId = 3L,
                term = "curious",
                translation = "متشوق للمعرفة",
                bookTitle = "Alice's Adventures in Wonderland",
                position = 4,
                positionKind = "page",
                lookups = 3,
            ),
            VocabularyItem(
                id = 2L,
                bookId = 3L,
                term = "remarkable",
                translation = "جدير بالملاحظة",
                bookTitle = "Alice's Adventures in Wonderland",
                position = 11,
                positionKind = "page",
                lookups = 1,
            ),
            VocabularyItem(
                id = 3L,
                bookId = null,
                term = "melancholy",
                translation = "سواد المزاج",
                bookTitle = "",
                position = 0,
                positionKind = "none",
                lookups = 1,
            ),
        )
        shoot("vocabulary") { _ ->
            VocabularyScreen(
                words = words,
                lookup = VocabularyLookup(),
                onWordChange = {},
                onLookup = {},
                onOpen = {},
                onDelete = {},
                onBack = {},
            )
        }
    }

    /** A word looked up from the vocabulary screen itself, with the meanings it gave back. */
    @Test
    fun vocabularyLookupScreen() {
        val words = listOf(
            VocabularyItem(
                id = 1L,
                bookId = 3L,
                term = "curious",
                translation = "متشوق للمعرفة",
                bookTitle = "Alice's Adventures in Wonderland",
                position = 4,
                positionKind = "page",
                lookups = 3,
            ),
        )
        val lookup = VocabularyLookup(
            word = "melancholy",
            lookedUp = "melancholy",
            senses = listOf(
                com.paperink.core.data.online.Definition("noun", "سواد المزاج، حزن بلا سبب ظاهر"),
                com.paperink.core.data.online.Definition("adjective", "كئيب، يبعث على الحزن"),
            ),
        )
        shoot("vocabulary_lookup") { _ ->
            VocabularyScreen(
                words = words,
                lookup = lookup,
                onWordChange = {},
                onLookup = {},
                onOpen = {},
                onDelete = {},
                onBack = {},
            )
        }
    }


    /** Notes in his own words, each with the book and the place he wrote it at. */
    @Test
    fun notesScreen() {
        val notes = listOf(
            NoteItem(
                id = 1L,
                bookId = 3L,
                bookTitle = "Alice's Adventures in Wonderland",
                text = "The rabbit is late for something and never says what. That is the whole engine of the book.",
                position = 6,
                positionKind = "page",
                createdAt = 1_763_000_000_000L,
                quoteId = 7L,
            ),
            NoteItem(
                id = 2L,
                bookId = null,
                bookTitle = "",
                text = "A thought with no book attached.",
                position = 0,
                positionKind = "none",
                createdAt = 1_763_400_000_000L,
            ),
        )
        shoot("notes") { _ -> NotesScreen(notes = notes, onOpen = {}, onEdit = { _, _ -> }, onDelete = {}, onBack = {}) }
    }

    /** The passages he kept, taken word for word from the test EPUB, one of them with his note. */
    @Test
    fun quotesScreen() {
        val document = com.paperink.core.data.reader.EpubTextExtractor.read(aliceFile())
        val paragraphs = document?.paragraphs.orEmpty()
        // Real narrative from the test EPUB, not its front matter, its contents or its licence.
        val prose = paragraphs.map { it.text }
            .filter { it.length > 150 && !it.contains("gutenberg", ignoreCase = true) && !it.startsWith("CHAPTER") }
        val first = prose.getOrNull(0).orEmpty()
        val second = prose.getOrNull(2).orEmpty()
        val quotes = listOf(
            QuoteItem(
                id = 1L,
                bookId = 3L,
                bookTitle = "Alice's Adventures in Wonderland",
                bookAuthor = "Lewis Carroll",
                text = first,
                note = "",
                position = 4,
                positionKind = "page",
            ),
            QuoteItem(
                id = 2L,
                bookId = 3L,
                bookTitle = "Alice's Adventures in Wonderland",
                bookAuthor = "Lewis Carroll",
                text = second,
                note = "this is the sentence I want to remember",
                position = 12,
                positionKind = "page",
            ),
        )
        shoot("quotes") { _ -> QuotesScreen(quotes = quotes, onOpen = {}, onNote = { _, _ -> }, onDelete = {}, onBack = {}) }
    }


    /**
     * The knowledge section of Settings, on a screen tall enough to hold it, with counts in them.
     * The phone's own height cuts the block off, so this frame is taller on purpose: the point is
     * to see the two rows, not to pretend a phone is that tall.
     */
    @Test
    fun settingsKnowledge() {
        listOf("en" to false, "ar" to true).forEach { (locale, rtl) ->
            paparazzi.unsafeUpdateConfig(
                deviceConfig = phone(locale, rtl).copy(screenHeight = 2600),
            )
            paparazzi.snapshot(name = "settings_knowledge_$locale") {
                PaperTheme(mode = ThemeMode.LIGHT) {
                    SettingsScreen(
                        state = SettingsState(
                            language = if (locale == "ar") "ar" else "en",
                            theme = "light",
                            fontScale = "default",
                            folderName = "Download",
                            versionName = "0.7.9",
                            packageName = "com.paperink",
                            hasAvatar = false,
                            vocabularyCount = 12,
                            quoteCount = 5,
                        ),
                        onLanguage = {},
                        onTheme = {},
                        onFontScale = {},
                        
                        onScanFolder = {},
                        onChangePicture = {},
                        onBack = {},
                    )
                }
            }
        }
    }

    /** The contents sheet, filled from the real table of contents of the test EPUB. */
    @Test
    fun contentsSheet() {
        val document = com.paperink.core.data.reader.EpubTextExtractor.read(aliceFile())
        val chapters = document?.chapters.orEmpty()
        // Both languages, like every other screen: a sheet that ignores the app's language is
        // exactly what this pair is here to catch.
        listOf("en" to false, "ar" to true).forEach { (locale, rtl) ->
            paparazzi.unsafeUpdateConfig(deviceConfig = phone(locale, rtl))
            paparazzi.snapshot(name = "reader_contents_$locale") {
                PaperTheme(mode = ThemeMode.LIGHT) {
                    com.paperink.app.reader.ContentsSheet(
                        chapters = chapters,
                        onPick = {},
                        onClose = {},
                    )
                }
            }
        }
    }

    /**
     * The PDF contents sheet while a background job is reading the book.
     *
     * The line says the reading continues after he leaves the screen, and stopping it is on the
     * same line. 126 is the page count of the book this sheet is showing; no pages read yet.
     */
    @Test
    fun contentsSheetReadingInBackground() {
        listOf("en" to false, "ar" to true).forEach { (locale, rtl) ->
            paparazzi.unsafeUpdateConfig(deviceConfig = phone(locale, rtl))
            paparazzi.snapshot(name = "reader_contents_ocr_background_$locale") {
                PaperTheme(mode = ThemeMode.LIGHT) {
                    com.paperink.app.reader.ContentsSheet(
                        chapters = emptyList(),
                        onPick = {},
                        onClose = {},
                        ocr = com.paperink.core.data.ocr.OcrProgress(
                            total = 126,
                            done = 0,
                            wholeBook = true,
                            background = true,
                        ),
                        onWholeBook = {},
                        onStop = {},
                    )
                }
            }
        }
    }

    private fun aliceFile(): java.io.File {
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream("alice.epub"))
        val file = java.io.File.createTempFile("alice", ".epub").apply { deleteOnExit() }
        stream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        return file
    }

    /**
     * The phone section of settings, scrolled to it: the scan row, the online-details row, and the
     * two notes under them. The switch is shown off here, because the off state is the one that has
     * to read honestly.
     */
    @Test
    fun settingsPhoneSection() {
        listOf("en" to false, "ar" to true).forEach { (locale, rtl) ->
            paparazzi.unsafeUpdateConfig(deviceConfig = phone(locale, rtl))
            paparazzi.snapshot(name = "settings_phone_$locale") {
                PaperTheme(mode = ThemeMode.LIGHT) {
                    SettingsScreen(
                        state = SettingsState(
                            language = if (locale == "ar") "ar" else "en",
                            theme = "light",
                            fontScale = "default",
                            folderName = null,
                            versionName = "0.7.13",
                            packageName = "com.paperink",
                            hasAvatar = false,
                            onlineMetadata = false,
                        ),
                        onLanguage = {}, onTheme = {}, onFontScale = {},
                        onScanFolder = {}, onChangePicture = {}, onBack = {},
                        initialScroll = 820,
                    )
                }
            }
        }
    }

    /** The sepia reading palette, on the screen that offers it. No books, no numbers. */
    @Test
    fun settingsSepia() {
        listOf("en" to false, "ar" to true).forEach { (locale, rtl) ->
            paparazzi.unsafeUpdateConfig(deviceConfig = phone(locale, rtl))
            paparazzi.snapshot(name = "settings_sepia_$locale") {
                PaperTheme(mode = ThemeMode.SEPIA) {
                    SettingsScreen(
                        state = SettingsState(
                            language = "system", theme = "sepia", fontScale = "default",
                            folderName = "Download", versionName = "0.6.0", packageName = "com.paperink",
                            hasAvatar = false,
                        ),
                        onLanguage = {}, onTheme = {}, onFontScale = {}, 
                        onScanFolder = {}, onChangePicture = {}, onBack = {},
                    )
                }
            }
        }
    }

    @Test
    fun settingsTextLarge() = shoot("settings_large_text") { _ ->
        AppTextScale("large") {
            SettingsScreen(
                state = SettingsState(
                    language = "system", theme = "light", fontScale = "large",
                    folderName = "Download", versionName = "0.6.0", packageName = "com.paperink",
                    hasAvatar = false,
                ),
                onLanguage = {}, onTheme = {}, onFontScale = {}, 
                onScanFolder = {}, onChangePicture = {}, onBack = {},
            )
        }
    }

    /** A few real paragraphs, so the reading frame shows the type and not a placeholder. */
    private fun alice(): ReaderDocument = ReaderDocument.build(
        listOf(
            "CHAPTER I. Down the Rabbit-Hole" to true,
            "Alice was beginning to get very tired of sitting by her sister on the bank, and of " +
                "having nothing to do: once or twice she had peeped into the book her sister was " +
                "reading, but it had no pictures or conversations in it, and what is the use of a " +
                "book, thought Alice, without pictures or conversations?" to false,
            "So she was considering in her own mind whether the pleasure of making a daisy-chain " +
                "would be worth the trouble of getting up and picking the daisies, when suddenly a " +
                "White Rabbit with pink eyes ran close by her." to false,
            "There was nothing so very remarkable in that; nor did Alice think it so very much out " +
                "of the way to hear the Rabbit say to itself, Oh dear! Oh dear! I shall be late!" to false,
        ),
    )

    /** The same shape in Arabic, so the right-to-left reading frame is real text. */
    private val arabicDocument: ReaderDocument by lazy {
        ReaderDocument.build(
            listOf(
                "الفصل الأول: النزول في جحر الأرنب" to true,
                "بدأت أليس تتعب من الجلوس بجانب أختها على ضفة النهر، ومن ألا تجد ما تفعله. " +
                    "نظرت مرة أو مرتين في الكتاب الذي كانت تقرأه أختها، فلم تجد فيه صورًا ولا حوارًا." to false,
                "وكانت تفكر في نفسها إن كان عناء النهوض وقطف الأقحوان يستحق متعة صنع إكليل منه، " +
                    "حين مرّ بجانبها أرنب أبيض بعينين ورديتين مسرعًا." to false,
            ),
        )
    }

    @Test
    fun readerArabic() = shoot("reader_arabic") { _ ->
        ReaderScreen(
            state = ReaderState(
                content = ReaderContent.Text(
                    title = "أليس في بلاد العجائب",
                    document = arabicDocument,
                    startOffset = 0,
                ),
                fontScale = "default",
            ),
            onBack = {},
            onParagraphVisible = {},
            onPageChanged = {},
        )
    }

    @Test
    fun bottomBar() = shoot("bottom_bar") { _ ->
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            BottomBar(current = "library", onSelect = {})
        }
    }

    @Test
    fun bookDetails() = shoot("book_details") { _ -> Details(BookDetailsState(isLoading = false, book = books.first(), collectionsWithBook = collections.take(1), allCollections = collections)) }

    @Test
    fun importedBookDetails() = shoot("book_details_imported") { _ ->
        Details(
            BookDetailsState(
                isLoading = false,
                book = imported,
                collectionsWithBook = emptyList(),
                allCollections = collections,
            ),
        )
    }

    @Test
    fun importedLibraryGrid() = shoot("library_grid_imported") { _ ->
        Library(
            state(
                LibraryView.GRID,
                books = listOf(imported) + books,
                missingMetadata = 0,
            ),
        )
    }

    @Test
    fun bookDetailsReview() = shoot("book_details_review") { _ ->
        Details(
            BookDetailsState(
                isLoading = false,
                book = books.first(),
                collectionsWithBook = collections.take(1),
                allCollections = collections,
                editingReview = true,
                reviewDraft = "Read twenty pages a night. The entries about other people's faults are the ones that keep landing.",
                tagsDraft = "stoicism, re-read",
                ratingDraft = 45,
            ),
        )
    }

    @Composable
    private fun Details(state: BookDetailsState) {
        BookDetailsScreen(
            state = state,
            onBack = {},
            onEdit = {},
            onRescan = {},
            onRate = {},
            onToggleFavorite = {},
            onStatus = {},
            onStartReview = {},
            onReviewDraft = {},
            onTagsDraft = {},
            onRatingDraft = {},
            onSaveReview = {},
            onCancelReview = {},
            onToggleCollectionPicker = {},
            onAddToCollection = {},
            onRemoveFromCollection = {},
            onRequestDelete = {},
            onCancelDelete = {},
            onConfirmDelete = {},
        )
    }

    @Test
    fun collections() = shoot("collections") { _ ->
        CollectionsScreen(
            state = CollectionsState(isLoading = false, collections = collections, totalBooks = books.size),
            onOpenCollection = {},
            onNewCollection = {},
        )
    }

    @Test
    fun collectionDetail() = shoot("collection_detail") { _ ->
        CollectionDetailScreen(
            state = CollectionDetailState(
                isLoading = false,
                collection = collections.first().copy(bookCount = 3),
                books = books.take(3),
                availableBooks = books.drop(3),
            ),
            onBack = {},
            onEdit = {},
            onTogglePicker = {},
            onTogglePick = {},
            onAddPicks = {},
            onToggleSelection = {},
            onRemoveSelected = {},
            onClearSelection = {},
            onRequestDelete = {},
            onCancelDelete = {},
            onConfirmDelete = {},
            onOpenBook = {},
        )
    }

    @Test
    fun addBook() = shoot("add_book") { _ ->
        BookEditorScreen(
            state = BookEditorState(
                isNew = true,
                isLoading = false,
                title = "The Book of Disquiet",
                author = "Fernando Pessoa",
                genre = "Fiction",
                status = ReadingStatus.WANT_TO_READ,
                format = BookFormat.EPUB,
            ),
            onBack = {},
            onTitle = {},
            onAuthor = {},
            onGenre = {},
            onPublisher = {},
            onYear = {},
            onPages = {},
            onLanguage = {},
            onIsbn = {},
            onFormat = {},
            onDescription = {},
            onTags = {},
            onStatus = {},
            onSave = {},
            onSaveAnyway = {},
        )
    }
}
