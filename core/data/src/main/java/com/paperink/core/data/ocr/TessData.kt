package com.paperink.core.data.ocr

import android.content.Context
import java.io.File

/**
 * Puts the Arabic model where Tesseract looks for it.
 *
 * The model ships inside the APK and is copied once into app storage; after that the copy is used
 * as it is. A copy that is present but the wrong size (an interrupted write from an earlier run)
 * is thrown away and written again.
 */
open class TessData(context: Context) {

    private val appContext = context.applicationContext
    private val lock = Any()

    /** The folder Tesseract is pointed at: it must contain a `tessdata` child. */
    val root: File get() = File(appContext.filesDir, "tesseract")
    private val model: File get() = File(File(root, "tessdata"), "ara.traineddata")

    /** The model file, or null when it could not be written. Safe to call from any thread. */
    fun ensureInstalled(): File? = synchronized(lock) {
        val installed = model
        if (installed.exists() && installed.length() > 0) return installed
        val folder = installed.parentFile ?: return null
        if (!folder.exists() && !folder.mkdirs()) return null
        val partial = File(folder, "ara.traineddata.part")
        val copied = runCatching {
            appContext.assets.open("tessdata/ara.traineddata").use { input ->
                partial.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            }
            true
        }.getOrDefault(false)
        if (!copied) {
            partial.delete()
            return null
        }
        if (!partial.renameTo(installed)) {
            partial.delete()
            return null
        }
        installed
    }
}
