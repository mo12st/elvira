package com.paperink.core.data.ocr

import android.graphics.Bitmap
import com.paperink.core.data.db.OcrDao
import com.paperink.core.data.db.OcrPageEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Draws one page of a book as an image for OCR. The reader supplies this. */
fun interface OcrPageRenderer {
    suspend fun render(page: Int, dpi: Int): Bitmap?
}

/** How far along the OCR of one book is. */
data class OcrProgress(
    val total: Int = 0,
    val done: Int = 0,
    val failed: Int = 0,
    val queued: Int = 0,
    val running: Boolean = false,
    val wholeBook: Boolean = false,
)

/**
 * Reads a PDF's pages with Tesseract while the person reads.
 *
 * The rule the pipeline follows is his: read the first pages as the book opens so the name and
 * author appear at once, then stay a few pages ahead of wherever he is, keep every page's text
 * for good, and read the whole book only when he asks for it. Reading stops when the app is not
 * in the foreground. Two workers run only where the phone has the cores for it.
 */
class OcrPipeline(
    private val bookId: Long,
    private val pageCount: Int,
    private val dao: OcrDao,
    private val tessData: TessData,
    private val renderer: OcrPageRenderer,
    private val workers: Int = defaultWorkers(),
    private val defaultDpi: Int = 180,
    private val retryDpi: Int = 260,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queue = ArrayDeque<Int>()
    private val claimed = mutableSetOf<Int>()
    private val lock = Mutex()
    private val foreground = MutableStateFlow(true)

    private val _progress = MutableStateFlow(OcrProgress(total = pageCount))
    val progress: StateFlow<OcrProgress> = _progress.asStateFlow()

    private var workersRunning = 0
    private var closed = false

    /** Reads up to [count] pages from the front and returns their text, in page order. */
    suspend fun readFrontPages(count: Int): List<String> {
        if (closed) return emptyList()
        val wanted = (0 until minOf(count, pageCount)).toList()
        if (wanted.isEmpty()) return emptyList()
        val cached = withContext(Dispatchers.IO) { dao.pages(bookId, wanted) }
        val have = cached.map { it.pageIndex }.toSet()
        val missing = wanted.filter { it !in have }
        if (missing.isNotEmpty()) {
            val model = withContext(Dispatchers.IO) { tessData.ensureInstalled() }
            if (model != null) {
                val engine = PageOcrEngine(tessData.root)
                if (engine.start()) {
                    try {
                        for (page in missing) readPage(engine, page)
                    } finally {
                        engine.close()
                    }
                }
            }
        }
        val rows = withContext(Dispatchers.IO) { dao.pages(bookId, wanted) }
        return texts(wanted, rows)
    }

    /** Reads the name and author from the first pages, or null when nothing usable came back. */
    suspend fun readIdentity(count: Int = 3): OcrTitleExtractor.Identity? =
        OcrTitleExtractor.extract(readFrontPages(count))

    /** Keeps the pages just ahead of [page] read, without touching the rest of the book. */
    fun startAhead(page: Int, ahead: Int = 3) {
        if (closed) return
        val from = (page + 1).coerceAtLeast(0)
        val to = minOf(pageCount - 1, from + ahead - 1)
        if (from > to) return
        scope.launch {
            for (index in from..to) enqueue(index)
            pump()
        }
    }

    /** Reads the whole book. Only ever called from a control he presses. */
    fun startWholeBook() {
        if (closed) return
        scope.launch {
            _progress.value = _progress.value.copy(wholeBook = true)
            for (index in 0 until pageCount) enqueue(index)
            pump()
        }
    }

    fun setForeground(value: Boolean) {
        foreground.value = value
    }

    fun close() {
        closed = true
        scope.cancel()
    }

    private suspend fun enqueue(page: Int) {
        if (page < 0 || page >= pageCount) return
        val stored = withContext(Dispatchers.IO) { dao.get(bookId, page) != null }
        if (stored) return
        lock.withLock {
            if (page !in claimed && page !in queue) queue.addLast(page)
            _progress.value = _progress.value.copy(queued = queue.size)
        }
    }

    private suspend fun pump() {
        if (closed) return
        while (true) {
            val start = lock.withLock {
                if (queue.isEmpty() || workersRunning >= workers) {
                    false
                } else {
                    workersRunning++
                    true
                }
            }
            if (!start) return
            scope.launch { workerLoop() }
        }
    }

    private suspend fun workerLoop() {
        try {
            val model = withContext(Dispatchers.IO) { tessData.ensureInstalled() }
            if (model == null) return
            val engine = PageOcrEngine(tessData.root)
            if (!engine.start()) return
            try {
                while (scope.isActive) {
                    foreground.first { it }
                    val page = takeNext() ?: break
                    readPage(engine, page)
                }
            } finally {
                engine.close()
            }
        } finally {
            lock.withLock { workersRunning-- }
            _progress.value = _progress.value.copy(running = workersRunning > 0)
        }
    }

    private suspend fun takeNext(): Int? = lock.withLock {
        while (queue.isNotEmpty()) {
            val page = queue.removeFirst()
            _progress.value = _progress.value.copy(queued = queue.size)
            if (page !in claimed) {
                claimed += page
                return@withLock page
            }
        }
        null
    }

    private suspend fun readPage(engine: PageOcrEngine, page: Int) {
        val already = withContext(Dispatchers.IO) { dao.get(bookId, page) }
        if (already != null) return
        var result = attempt(engine, page, defaultDpi)
        var usedDpi = defaultDpi
        if (result == null || !OcrSanity.acceptable(result.text)) {
            val retry = attempt(engine, page, retryDpi)
            if (retry != null && (result == null || retry.text.length > result.text.length)) {
                result = retry
                usedDpi = retryDpi
            }
        }
        if (result == null) {
            _progress.value = _progress.value.copy(failed = _progress.value.failed + 1)
            return
        }
        val read = result
        withContext(Dispatchers.IO) {
            dao.insert(
                OcrPageEntity(
                    bookId = bookId,
                    pageIndex = page,
                    text = read.text,
                    confidence = read.confidence,
                    dpi = usedDpi,
                    createdAt = System.currentTimeMillis(),
                    layout = read.layout,
                ),
            )
        }
        _progress.value = _progress.value.copy(done = _progress.value.done + 1)
    }

    private suspend fun attempt(engine: PageOcrEngine, page: Int, dpi: Int): OcrPageText? {
        val bitmap = runCatching { renderer.render(page, dpi) }.getOrNull() ?: return null
        val result = withContext(Dispatchers.Default) { engine.read(bitmap) }
        runCatching { bitmap.recycle() }
        return result
    }

    private fun texts(wanted: List<Int>, rows: List<OcrPageEntity>): List<String> {
        val byPage = rows.associateBy { it.pageIndex }
        return wanted.mapNotNull { byPage[it]?.text }
    }

    companion object {
        fun defaultWorkers(): Int = if (Runtime.getRuntime().availableProcessors() >= 4) 2 else 1

        /** Waits for a run to finish, so a caller can report what it produced. */
        suspend fun awaitIdle(progress: StateFlow<OcrProgress>, timeoutMs: Long = 15 * 60_000L) {
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < timeoutMs) {
                val now = progress.value
                if (now.queued == 0 && !now.running) return
                delay(200)
            }
        }
    }
}
