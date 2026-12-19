package com.paperink.app.reader

import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperink.core.data.db.OcrDao
import com.paperink.core.data.ocr.OcrPipeline
import com.paperink.core.data.ocr.OcrProgress
import com.paperink.core.data.ocr.TessData
import com.paperink.core.data.prefs.PreferencesRepository
import com.paperink.core.data.reader.BookFiles
import com.paperink.core.data.reader.EpubTextExtractor
import com.paperink.core.data.reader.QuoteHighlights
import com.paperink.core.data.reader.ReaderDocument
import com.paperink.core.data.reader.ReadingPositionRules
import com.paperink.core.data.reflow.ReflowPage
import com.paperink.core.data.reader.TextDecoder
import com.paperink.core.data.online.Definition
import com.paperink.core.data.online.Wiktionary
import com.paperink.core.data.repo.KnowledgeRepository
import com.paperink.core.data.repo.NoteRepository
import com.paperink.core.data.db.VocabularyEntity
import com.paperink.core.data.translate.LookupRules
import com.paperink.core.data.translate.TranslationOutcome
import com.paperink.core.data.translate.TranslationService
import com.paperink.core.data.repo.BookRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Why a book could not be opened. Each one has its own line on screen. */
enum class ReaderProblem { NOT_FOUND, NO_FILE, UNREADABLE, TOO_LARGE, EMPTY, UNSUPPORTED, PDF_FAILED }

/** Why a translation did not produce a result. Each one has its own line on screen. */
enum class TranslationProblem { NO_TEXT, SAME_LANGUAGE, FAILED, NEEDS_WIFI, NO_NETWORK }

/**
 * The lookup sheet's state: what he selected, what came back, and what he decided to keep.
 *
 * [original] is the selection and nothing else: it is the only text this sheet ever holds, so it
 * is the only text that could ever be sent anywhere.
 */
data class TranslationState(
    val original: String = "",
    val result: String? = null,
    val busy: Boolean = false,
    val problem: TranslationProblem? = null,
    /** The word's meanings from the dictionary, when he asked for them. */
    val definitions: List<Definition> = emptyList(),
    /** True while the dictionary is being asked. */
    val defining: Boolean = false,
    /** True when the selection is not one word, so no dictionary request was made at all. */
    val notAWord: Boolean = false,
    /** True when the dictionary could not be reached or had nothing for this word. */
    val dictionaryEmpty: Boolean = false,
    /** True once this passage is in his quotes. */
    val quoteSaved: Boolean = false,
)

/** What the reader is showing. */
sealed interface ReaderContent {
    data object Loading : ReaderContent
    data class Text(
        val title: String,
        val document: ReaderDocument,
        val startOffset: Int,
    ) : ReaderContent

    data class Pdf(
        val title: String,
        val file: File,
        val pages: Int,
        val startPage: Int,
    ) : ReaderContent

    data class Failed(val problem: ReaderProblem, val detail: String? = null) : ReaderContent
}

data class ReaderState(
    val content: ReaderContent = ReaderContent.Loading,
    /** The book's own title and author, for the vocabulary and the quotes that come out of it. */
    val bookTitle: String = "",
    val bookAuthor: String = "",
    val fontScale: String = "default",
    /** The page a PDF reader is on now, kept here so the same save path covers both formats. */
    val page: Int = 0,
    /** The name OCR read off the title page, when it read one. */
    val ocrTitle: String? = null,
    /** The author OCR read off the title page, when it read one. */
    val ocrAuthor: String? = null,
    /** How far the reading of the pages has got, for the line under the page. */
    val ocr: OcrProgress = OcrProgress(),
    /** auto, portrait or landscape: what the reading screen asked the phone to do. */
    val orientation: String = "auto",
    /** system, dim or bright: what the reading screen asked the window to do. */
    val brightness: String = "system",
    /** The place he marked on purpose, if any. */
    val mark: Int? = null,
    /** True when he is standing on the mark, so the control offers to remove it. */
    val atMark: Boolean = false,
    /** The translation sheet, when it is open. */
    val translation: TranslationState? = null,
    /**
     * The page's paragraphs when its OCR is clean enough to read as text, or null when the page
     * is only worth seeing as the scan. Null is what keeps a bad page from being offered as text.
     */
    val reflow: List<String>? = null,
    /** True when he is reading the text of the page rather than looking at the scan. */
    val textView: Boolean = false,
    /** True while he is writing a note of his own about this book. */
    val writingNote: Boolean = false,
    /** What he has written so far. */
    val noteDraft: String = "",
    /** The passages he kept from this book, painted where they belong. */
    val keptQuotes: List<QuoteHighlights.Kept> = emptyList(),
    /** A place the reading surface should scroll to, and a counter so asking twice works. */
    val jumpTarget: Int? = null,
    val jumpNonce: Int = 0,
)

/**
 * Opens one book and remembers the place.
 *
 * The save discipline is the one that was worth keeping from the older build: a scroll writes
 * after 800 ms of quiet, the write happens at once when the screen stops or is thrown away,
 * and a write that throws rolls the remembered place back so the next scroll tries again
 * instead of silently losing where the person was.
 */
class ReaderViewModel(
    private val bookId: Long,
    private val books: BookRepository,
    private val files: BookFiles,
    private val preferences: PreferencesRepository,
    private val ocrDao: OcrDao,
    private val tessData: TessData,
    private val translator: TranslationService,
    private val ocrJobs: com.paperink.core.data.ocr.OcrJobs,
    private val knowledge: KnowledgeRepository? = null,
    private val dictionary: Wiktionary? = null,
    private val notes: NoteRepository? = null,
    /** A place to open at, when he came here from a word or a quote he kept. */
    private val startAt: Int? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(ReaderState())
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    /** The page reader for this book, made when a PDF opens and thrown away with the screen. */
    private var ocr: OcrPipeline? = null

    /** The read of the current page's text, so a fast page turn does not keep an old answer. */
    private var reflowJob: Job? = null

    /** Watches the background reading of this book. */
    private var jobObserver: Job? = null

    private var lastSaved: Int? = null
    private var pending: Int? = null
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.preferences.collect { prefs ->
                _state.update {
                    it.copy(
                        fontScale = prefs.fontScale,
                        orientation = prefs.readerOrientation,
                        brightness = prefs.readerBrightness,
                    )
                }
            }
        }
        load()
        if (knowledge != null) {
            viewModelScope.launch {
                knowledge.quotesForBook(bookId).collect { quotes ->
                    _state.update {
                        it.copy(
                            keptQuotes = quotes.map { quote ->
                                QuoteHighlights.Kept(
                                    text = quote.text,
                                    position = quote.position,
                                    positionKind = quote.positionKind,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    fun load() {
        _state.update { it.copy(content = ReaderContent.Loading) }
        viewModelScope.launch {
            val book = withContext(Dispatchers.IO) { books.getBook(bookId) }
                ?: return@launch fail(ReaderProblem.NOT_FOUND)
            val uriString = book.fileUri?.takeIf { it.isNotBlank() }
                ?: book.localPath?.takeIf { it.isNotBlank() }
                ?: return@launch fail(ReaderProblem.NO_FILE)
            val extension = uriString.substringAfterLast('.', "").lowercase()
            val local = withContext(Dispatchers.IO) {
                files.ensureLocal(bookId, Uri.parse(uriString), extension, book.localPath)
            } ?: return@launch fail(ReaderProblem.UNREADABLE)
            if (book.localPath != local.absolutePath) {
                withContext(Dispatchers.IO) { books.saveLocalPath(bookId, local.absolutePath) }
            }
            lastSaved = book.readOffset
            val mark = book.bookmarkOffset.takeIf { it > 0 }
            _state.update { it.copy(mark = mark, bookTitle = book.title, bookAuthor = book.author) }
            val start = startAt ?: book.readOffset
            when (extension) {
                "txt" -> openText(book.title, local, start)
                "epub" -> openEpub(book.title, local, start)
                "pdf" -> openPdf(book.title, local, start)
                else -> fail(ReaderProblem.UNSUPPORTED)
            }
        }
    }

    private suspend fun openText(title: String, file: File, offset: Int) {
        val size = withContext(Dispatchers.IO) { file.length() }
        if (size > MAX_TEXT_BYTES) {
            return fail(ReaderProblem.TOO_LARGE, megabytes(size))
        }
        val text = withContext(Dispatchers.IO) {
            runCatching { TextDecoder.decode(file.readBytes()) }.getOrNull()
        } ?: return fail(ReaderProblem.UNREADABLE)
        if (text.isBlank()) return fail(ReaderProblem.EMPTY)
        val document = ReaderDocument.fromPlainText(text)
        if (document.paragraphs.isEmpty()) return fail(ReaderProblem.EMPTY)
        _state.update {
            it.copy(
                content = ReaderContent.Text(
                    title = title,
                    document = document,
                    startOffset = ReadingPositionRules.clampOffset(offset, document.length),
                ),
            )
        }
    }

    private suspend fun openEpub(title: String, file: File, offset: Int) {
        val document = withContext(Dispatchers.IO) { EpubTextExtractor.read(file) }
            ?: return fail(ReaderProblem.UNREADABLE)
        if (document.paragraphs.isEmpty()) return fail(ReaderProblem.EMPTY)
        _state.update {
            it.copy(
                content = ReaderContent.Text(
                    title = title,
                    document = document,
                    startOffset = ReadingPositionRules.clampOffset(offset, document.length),
                ),
            )
        }
    }

    private suspend fun openPdf(title: String, file: File, offset: Int) {
        val pages = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                    PdfRenderer(descriptor).use { it.pageCount }
                }
            }.getOrNull()
        }
        if (pages == null || pages <= 0) return fail(ReaderProblem.PDF_FAILED, file.name)
        val page = offset.coerceIn(0, pages - 1)
        lastSaved = page
        _state.update {
            it.copy(content = ReaderContent.Pdf(title, file, pages, page), page = page)
        }
        startOcr(file, pages, page, title)
        loadReflow(page)
        observeWholeBookJob()
    }

    /**
     * Whether the first pages have to be read just to learn the name of the book.
     *
     * When the file already carried a real title there is nothing to learn, and three pages of
     * OCR at open are three pages of a slow phone's time spent for nothing.
     */
    private fun needsIdentityFromPages(title: String, file: File): Boolean {
        val name = file.nameWithoutExtension
        return title.isBlank() || title.trim().equals(name, ignoreCase = true) ||
            title.trim().equals(file.name, ignoreCase = true)
    }

    /** The job's own progress, so the screen can say it is still reading the book. */
    private fun observeWholeBookJob() {
        jobObserver?.cancel()
        jobObserver = viewModelScope.launch {
            ocrJobs.observe(bookId).collect { job ->
                val active = job.enqueued || job.running
                // The pages on disk are the honest count, whichever reader put them there.
                val stored = ocrDao.count(bookId)
                _state.update { state ->
                    state.copy(
                        ocr = state.ocr.copy(
                            wholeBook = active,
                            background = active,
                            running = state.ocr.running || job.running,
                            done = maxOf(state.ocr.done, stored),
                            total = if (job.total > 0) job.total else state.ocr.total,
                        ),
                    )
                }
            }
        }
    }

    /**
     * Starts reading the pages while he reads the book: the first three pages first, so the name
     * and author can appear, then the pages just ahead of him. The whole book only on his word.
     */
    private fun startOcr(file: File, pages: Int, page: Int, title: String) {
        ocr?.close()
        val pipeline = OcrPipeline(
            bookId = bookId,
            pageCount = pages,
            dao = ocrDao,
            tessData = tessData,
            renderer = PdfOcrRenderer(file),
        )
        ocr = pipeline
        viewModelScope.launch {
            // The job, not this screen, owns the whole-book flag: a page read here must not
            // wipe out the line that says the book is still being read in the background.
            pipeline.progress.collect { progress ->
                _state.update {
                    it.copy(
                        ocr = progress.copy(
                            wholeBook = it.ocr.wholeBook,
                            background = it.ocr.background,
                            // Pages already read stay read: the count never goes backwards when
                            // the other reader has got further than this screen's own pipeline.
                            done = maxOf(progress.done, it.ocr.done),
                        ),
                    )
                }
            }
        }
        // The pages just ahead of him start being read first, because those are the ones he will
        // look at next. Reading the front pages for a name and author waits its turn: doing it
        // first is what made a scanned book feel like it was hanging before it opened.
        pipeline.startAhead(page)
        if (needsIdentityFromPages(title, file)) {
            viewModelScope.launch {
                val identity = withContext(Dispatchers.Default) { pipeline.readIdentity(3) }
                if (identity != null) {
                    _state.update { it.copy(ocrTitle = identity.title, ocrAuthor = identity.author) }
                }
            }
        }
    }

    /** Where he is now: a page number in a PDF, a character offset in text. */
    private fun currentPosition(): Int = when (val content = _state.value.content) {
        is ReaderContent.Pdf -> _state.value.page
        is ReaderContent.Text -> pending ?: lastSaved ?: content.startOffset
        else -> 0
    }

    /** Marks the place he is on, or removes the mark when he is already standing on it. */
    fun toggleMark() {
        val here = currentPosition()
        val existing = _state.value.mark
        val next = if (existing != null && existing == here) 0 else here
        _state.update { it.copy(mark = next.takeIf { value -> value > 0 }, atMark = next > 0) }
        viewModelScope.launch { books.saveBookmark(bookId, next) }
    }

    /** Translates a paragraph he held down. The text never leaves the phone. */
    fun translateText(text: String) {
        if (text.isBlank()) {
            _state.update {
                it.copy(translation = TranslationState(problem = TranslationProblem.NO_TEXT))
            }
            return
        }
        _state.update { it.copy(translation = TranslationState(original = text, busy = true)) }
        runTranslation(text, allowDownload = false)
    }

    /** Translates the page he is on, using the text OCR read from it. */
    fun translatePage() {
        val content = _state.value.content
        if (content !is ReaderContent.Pdf) return
        val page = _state.value.page
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { ocrDao.get(bookId, page)?.text }
            if (stored.isNullOrBlank()) {
                _state.update {
                    it.copy(translation = TranslationState(problem = TranslationProblem.NO_TEXT))
                }
            } else {
                _state.update {
                    it.copy(translation = TranslationState(original = stored, busy = true))
                }
                runTranslation(stored, allowDownload = false)
            }
        }
    }

    /** Tries the same translation again, this time allowing the model download. */
    fun retryTranslation(allowDownload: Boolean) {
        val original = _state.value.translation?.original.orEmpty()
        if (original.isBlank()) return
        _state.update { it.copy(translation = TranslationState(original = original, busy = true)) }
        runTranslation(original, allowDownload)
    }

    /**
     * Asks the dictionary what the selected word means.
     *
     * Only a single word is ever sent: [LookupRules.singleWord] refuses anything longer here, and
     * the dictionary refuses it again before it builds a request. A phrase or a sentence shows the
     * line that says so instead of being sent.
     */
    fun defineSelection() {
        val sheet = _state.value.translation ?: return
        val word = LookupRules.singleWord(sheet.original)
        if (word == null) {
            _state.update {
                it.copy(translation = sheet.copy(notAWord = true, definitions = emptyList()))
            }
            return
        }
        val source = dictionary ?: return
        val language = LookupRules.scriptLanguage(word).ifBlank { "en" }
        _state.update {
            it.copy(
                translation = sheet.copy(
                    defining = true,
                    notAWord = false,
                    dictionaryEmpty = false,
                    definitions = emptyList(),
                ),
            )
        }
        viewModelScope.launch {
            val senses = withContext(Dispatchers.IO) { source.define(word, language) }
            _state.update { state ->
                val current = state.translation ?: return@update state
                state.copy(
                    translation = current.copy(
                        defining = false,
                        definitions = senses,
                        dictionaryEmpty = senses.isEmpty(),
                    ),
                )
            }
            if (senses.isNotEmpty()) {
                recordLookup(word, language, senses.first().meaning)
            }
        }
    }

    /** Opens the note he is about to write about this place in the book. */
    fun openNote() {
        _state.update { it.copy(writingNote = true, noteDraft = "") }
    }

    fun setNoteDraft(text: String) {
        _state.update { it.copy(noteDraft = text) }
    }

    fun closeNote() {
        _state.update { it.copy(writingNote = false, noteDraft = "") }
    }

    /** Writes the note down. An empty note is not stored, and closes without leaving a row. */
    fun saveNote() {
        val repo = notes ?: return
        val state = _state.value
        val text = state.noteDraft
        val kind = if (state.content is ReaderContent.Pdf) {
            VocabularyEntity.POSITION_PAGE
        } else {
            VocabularyEntity.POSITION_OFFSET
        }
        val position = currentPosition()
        val title = state.bookTitle
        _state.update { it.copy(writingNote = false, noteDraft = "") }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.add(
                    text = text,
                    bookId = bookId,
                    bookTitle = title,
                    position = position,
                    positionKind = kind,
                )
            }
        }
    }

    /** Keeps the passage he selected as a quote, with the book and the place he met it. */
    fun saveQuote() {
        val sheet = _state.value.translation ?: return
        val text = sheet.original.trim()
        if (text.isEmpty()) return
        val repo = knowledge ?: return
        val state = _state.value
        val kind = if (state.content is ReaderContent.Pdf) {
            VocabularyEntity.POSITION_PAGE
        } else {
            VocabularyEntity.POSITION_OFFSET
        }
        val position = currentPosition()
        val title = state.bookTitle
        val author = state.bookAuthor
        _state.update { it.copy(translation = sheet.copy(quoteSaved = true)) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.saveQuote(
                    bookId = bookId,
                    bookTitle = title,
                    bookAuthor = author,
                    text = text,
                    position = position,
                    positionKind = kind,
                )
            }
        }
    }

    /** Adds one lookup to the vocabulary that grows out of his reading. */
    private suspend fun recordLookup(term: String, language: String, translation: String) {
        val repo = knowledge ?: return
        val state = _state.value
        val kind = if (state.content is ReaderContent.Pdf) {
            VocabularyEntity.POSITION_PAGE
        } else {
            VocabularyEntity.POSITION_OFFSET
        }
        withContext(Dispatchers.IO) {
            repo.recordLookup(
                term = term,
                language = language,
                translation = translation,
                bookId = bookId,
                bookTitle = state.bookTitle,
                position = currentPosition(),
                positionKind = kind,
            )
        }
    }

    fun closeTranslation() {
        _state.update { it.copy(translation = null) }
    }

    private fun runTranslation(text: String, allowDownload: Boolean) {
        val target = java.util.Locale.getDefault().language.ifBlank { "en" }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.Default) {
                translator.translate(text, target, allowDownload)
            }
            _state.update { state ->
                val sheet = state.translation ?: return@update state
                val next = when (outcome) {
                    is TranslationOutcome.Done -> sheet.copy(result = outcome.text, busy = false)
                    TranslationOutcome.SameLanguage ->
                        sheet.copy(busy = false, problem = TranslationProblem.SAME_LANGUAGE)
                    is TranslationOutcome.NeedsDownload ->
                        sheet.copy(busy = false, problem = TranslationProblem.NEEDS_WIFI)
                    TranslationOutcome.NeedsWifi ->
                        sheet.copy(busy = false, problem = TranslationProblem.NEEDS_WIFI)
                    TranslationOutcome.NoNetwork ->
                        sheet.copy(busy = false, problem = TranslationProblem.NO_NETWORK)
                    TranslationOutcome.Failed ->
                        sheet.copy(busy = false, problem = TranslationProblem.FAILED)
                }
                state.copy(translation = next)
            }
            if (outcome is TranslationOutcome.Done) {
                recordLookup(text, outcome.from, outcome.text)
            }
        }
    }

    /** Scrolls to a place in the text, used by the table of contents. */
    fun jumpTo(offset: Int) {
        _state.update { it.copy(jumpTarget = offset, jumpNonce = it.jumpNonce + 1) }
    }

    /** Goes back to the marked place. */
    fun goToMark() {
        val mark = _state.value.mark ?: return
        when (_state.value.content) {
            is ReaderContent.Pdf -> onPageChanged(mark)
            is ReaderContent.Text -> _state.update {
                it.copy(jumpTarget = mark, jumpNonce = it.jumpNonce + 1)
            }
            else -> Unit
        }
    }

    /** Cycles the reading screen's brightness: the phone's own, then dim, then bright. */
    fun cycleBrightness() {
        val next = when (_state.value.brightness) {
            "system" -> "dim"
            "dim" -> "bright"
            else -> "system"
        }
        _state.update { it.copy(brightness = next) }
        viewModelScope.launch { preferences.setReaderBrightness(next) }
    }

    /** Cycles the screen's orientation lock: auto, then portrait, then landscape. */
    fun cycleOrientation() {
        val next = when (_state.value.orientation) {
            "auto" -> "portrait"
            "portrait" -> "landscape"
            else -> "auto"
        }
        _state.update { it.copy(orientation = next) }
        viewModelScope.launch { preferences.setReaderOrientation(next) }
    }

    /** Reads every page of the book. Only runs when he presses it. */
    /**
     * Reading the whole book is a job, not a screen: it keeps going when he leaves the reader,
     * when the app goes to the background, and after a reboot. Asking twice does not start a
     * second one, and opening the book again does not stop it.
     */
    fun ocrWholeBook() {
        val pdf = _state.value.content as? ReaderContent.Pdf ?: return
        ocrJobs.enqueue(bookId, pdf.file, pdf.pages)
    }

    /** Stops the background job. Pages already read stay read. */
    fun stopWholeBookOcr() {
        ocrJobs.cancel(bookId)
        _state.update {
            it.copy(ocr = it.ocr.copy(wholeBook = false, background = false))
        }
    }

    /** Reading stops when the app is not in front of him. */
    fun setForeground(foreground: Boolean) {
        ocr?.setForeground(foreground)
    }

    private fun fail(problem: ReaderProblem, detail: String? = null) {
        _state.update { it.copy(content = ReaderContent.Failed(problem, detail)) }
    }

    /** A paragraph scrolled into view. The offset is where it starts in the whole text. */
    fun onParagraphVisible(offset: Int) {
        _state.update { it.copy(atMark = it.mark == offset) }
        if (lastSaved == offset) return
        pending = offset
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DELAY_MS)
            write()
        }
    }

    fun onPageChanged(page: Int) {
        _state.update { it.copy(page = page, atMark = it.mark == page) }
        onParagraphVisible(page)
        ocr?.startAhead(page)
        loadReflow(page)
    }

    /**
     * Switches between the text of the page and the scan of it.
     *
     * The page number is the place, and switching the view is not a move: it is read from the
     * same page either way, and a page with no readable text cannot be switched to text at all.
     */
    fun setTextView(on: Boolean) {
        _state.update { ReflowViewRules.afterSwitch(it, on) }
    }

    /** Reads this page's OCR, and decides once whether it is worth offering as text. */
    private fun loadReflow(page: Int) {
        reflowJob?.cancel()
        reflowJob = viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { ocrDao.get(bookId, page) }
            val paragraphs = stored?.let { entity ->
                if (ReflowPage.worthReading(entity.text, entity.confidence, entity.layout)) {
                    ReflowPage.paragraphs(entity.text, entity.layout)
                } else {
                    null
                }
            }?.takeIf { it.isNotEmpty() }
            _state.update {
                // A page that cannot be read as text falls back to the scan rather than showing
                // an empty page, and the choice is remembered for the pages that can.
                it.copy(reflow = paragraphs, textView = it.textView && paragraphs != null)
            }
        }
    }

    /** Writes the place now: called when the screen stops, and when it is thrown away. */
    fun flush() {
        saveJob?.cancel()
        viewModelScope.launch { write() }
    }

    private suspend fun write() {
        val target = pending ?: return
        pending = null
        val previous = lastSaved
        lastSaved = target
        val failure = withContext(Dispatchers.IO) {
            runCatching { books.saveReadOffset(bookId, target) }.exceptionOrNull()
        }
        if (failure != null) lastSaved = previous
    }

    override fun onCleared() {
        ocr?.close()
        ocr = null
        val target = pending
        pending = null
        if (target != null && target != lastSaved) {
            // The screen is gone and no coroutine can run here, so the last write is made on a
            // thread of its own. It is one small UPDATE and it is the difference between the
            // place being kept and being lost.
            val id = bookId
            val daoWrite = books
            Thread {
                kotlinx.coroutines.runBlocking {
                    runCatching { daoWrite.saveReadOffset(id, target) }
                }
            }.start()
        }
        super.onCleared()
    }

    companion object {
        const val SAVE_DELAY_MS = 800L
        const val MAX_TEXT_BYTES = 8L * 1024 * 1024

        fun megabytes(bytes: Long): String = "%.1f MB".format(bytes / (1024.0 * 1024.0))
    }
}
