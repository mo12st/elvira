package com.paperink.core.data.ocr

import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/**
 * What one page read as: the text, how sure the model was (0 to 100), and the layout of the lines
 * it read, which is what the quality gate and the paragraph rule actually want.
 */
data class OcrPageText(
    val text: String,
    val confidence: Int,
    val layout: String = "",
)

/**
 * One Tesseract instance, reading pages one at a time.
 *
 * A Tesseract instance holds its model in native memory and is not thread safe, so one instance
 * belongs to one worker and is used from that worker only. Loading the model is the slow part, so
 * an instance is kept for as long as its worker lives.
 */
/** What a page reader has to be able to do, so the pipeline can be tested without Tesseract. */
fun interface OcrEngine {
    fun read(bitmap: Bitmap): OcrPageText?
}

class PageOcrEngine(private val dataDir: File, private val language: String = "ara") : OcrEngine {

    private var api: TessBaseAPI? = null

    val isReady: Boolean get() = api != null

    fun start(): Boolean {
        if (api != null) return true
        val engine = TessBaseAPI()
        val loaded = runCatching { engine.init(dataDir.absolutePath, language) }.getOrDefault(false)
        if (!loaded) {
            runCatching { engine.recycle() }
            return false
        }
        runCatching { engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO) }
        api = engine
        return true
    }

    /** Reads one page image. Returns null when the model is not loaded or the read threw. */
    override fun read(bitmap: Bitmap): OcrPageText? {
        val engine = api ?: return null
        return runCatching {
            engine.setImage(bitmap)
            val text = engine.getUTF8Text().orEmpty()
            val confidence = engine.meanConfidence()
            val layout = OcrLayout.encode(readLines(engine))
            engine.clear()
            OcrPageText(text, confidence, layout)
        }.getOrNull()
    }

    /**
     * The words the engine read, gathered into the lines they sit on.
     *
     * Tesseract hands words one at a time with a box and a confidence each. A line is the run of
     * words whose boxes share a band vertically, which is how the engine laid them out in the
     * first place. Nothing here decides what a word is; it only keeps what the read produced.
     */
    private fun readLines(engine: TessBaseAPI): List<OcrLine> {
        val iterator = runCatching { engine.resultIterator }.getOrNull() ?: return emptyList()
        data class BoxedWord(val left: Int, val top: Int, val right: Int, val bottom: Int, val confidence: Int)
        val words = mutableListOf<BoxedWord>()
        while (runCatching {
                iterator.next(TessBaseAPI.PageIteratorLevel.RIL_WORD)
            }.getOrDefault(false)
        ) {
            val box = runCatching { iterator.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_WORD) }
                .getOrNull() ?: continue
            if (box.size < 4) continue
            val text = runCatching { iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD) }
                .getOrNull().orEmpty().trim()
            if (text.isEmpty()) continue
            val confidence = runCatching { iterator.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD) }
                .getOrDefault(0f).toInt()
            words += BoxedWord(box[0], box[1], box[2], box[3], confidence)
        }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<OcrLine>()
        var current = mutableListOf<BoxedWord>()
        fun flush() {
            if (current.isEmpty()) return
            lines += OcrLine(
                left = current.minOf { it.left },
                top = current.minOf { it.top },
                right = current.maxOf { it.right },
                bottom = current.maxOf { it.bottom },
                confidences = current.map { it.confidence },
            )
            current = mutableListOf()
        }
        for (word in words) {
            val reference = current.lastOrNull()
            if (reference == null) {
                current += word
                continue
            }
            // Same line while the word's middle sits inside the band the line already covers.
            val middle = (word.top + word.bottom) / 2
            val bandTop = current.minOf { it.top }
            val bandBottom = current.maxOf { it.bottom }
            if (middle in bandTop..bandBottom) current += word else { flush(); current += word }
        }
        flush()
        return lines
    }

    fun close() {
        val engine = api ?: return
        api = null
        runCatching { engine.recycle() }
    }
}
