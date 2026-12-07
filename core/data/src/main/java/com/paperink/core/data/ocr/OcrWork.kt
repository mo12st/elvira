package com.paperink.core.data.ocr

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.paperink.core.data.db.OcrDao
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The pieces the background OCR job needs, handed to it by the application.
 *
 * WorkManager builds its workers itself, so they cannot be given constructor arguments. This is
 * the smallest way to give the job the same database and the same Tesseract model the reading
 * screen uses: the job must not open a second database of its own.
 */
object OcrWorkDependencies {
    @Volatile
    var dao: OcrDao? = null

    @Volatile
    var tessData: TessData? = null

    fun isReady(): Boolean = dao != null && tessData != null
}

/** How far the background reading of one book has got, as the screens see it. */
data class OcrJobState(
    val enqueued: Boolean = false,
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Boolean = false,
)

/**
 * Reads a whole book's pages in the background.
 *
 * It survives leaving the reader, backgrounding the app and a reboot, because WorkManager keeps
 * the request on disk. It stops when the phone's battery is low (a constraint, so WorkManager
 * stops it and runs it again when the battery recovers), and it stops itself when the phone is
 * too hot to be doing this.
 */
class OcrBookWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val bookId = inputData.getLong(KEY_BOOK_ID, -1L)
        val path = inputData.getString(KEY_FILE_PATH)
        val pages = inputData.getInt(KEY_PAGES, 0)
        val dao = OcrWorkDependencies.dao ?: return Result.failure()
        val tessData = OcrWorkDependencies.tessData ?: return Result.failure()
        if (bookId < 0 || path.isNullOrBlank() || pages <= 0) return Result.failure()

        if (tooHotToWork()) return Result.retry()

        val model = tessData.ensureInstalled() ?: return Result.failure()
        val engine = PageOcrEngine(tessData.root)
        if (!engine.start()) return Result.failure()

        val renderer = PdfPageRenderer(File(path))
        var done = 0
        var failed = 0
        try {
            for (page in 0 until pages) {
                if (isStopped) return Result.success()
                if (tooHotToWork()) return Result.retry()
                if (batteryIsLow()) return Result.retry()
                if (dao.get(bookId, page) != null) {
                    done++
                    continue
                }
                val row = OcrPageReader.read(bookId, page, dao, engine, renderer)
                if (row == null) failed++ else done++
                setProgress(workDataOf(KEY_DONE to done, KEY_TOTAL to pages, KEY_FAILED to failed))
            }
        } finally {
            engine.close()
            renderer.close()
        }
        return Result.success()
    }

    /**
     * The phone's own thermal state, where the system reports it. A hot phone is asked to wait
     * rather than to read a book faster than it should.
     */
    /** The same rule the request was planned with, checked again while it runs. */
    private fun batteryIsLow(): Boolean {
        val manager = applicationContext.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
            ?: return false
        if (manager.isCharging) return false
        val percent = manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return percent in 0..100 && percent < OcrWorkPlan.LOW_BATTERY_PERCENT
    }

    private fun tooHotToWork(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return false
        val power = applicationContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            ?: return false
        return power.currentThermalStatus >= android.os.PowerManager.THERMAL_STATUS_SEVERE
    }

    companion object {
        const val KEY_BOOK_ID = "bookId"
        const val KEY_FILE_PATH = "filePath"
        const val KEY_PAGES = "pages"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_FAILED = "failed"

        fun uniqueName(bookId: Long): String = "ocr-book-$bookId"
    }
}

/**
 * How a request for the whole book should be made, given the phone's battery.
 *
 * WorkManager refuses to build an expedited request that carries a battery constraint: expedited
 * work may only be constrained by network and storage. So the choice is made here, once, and it
 * is the same rule either way: a phone with a low battery does not read a book.
 */
data class OcrWorkPlan(val expedited: Boolean, val requiresBatteryNotLow: Boolean) {
    companion object {
        /** Below this share of the battery, the job waits instead of running now. */
        const val LOW_BATTERY_PERCENT = 15

        fun forBattery(percent: Int?, charging: Boolean): OcrWorkPlan {
            val low = !charging && percent != null && percent < LOW_BATTERY_PERCENT
            return if (low) {
                // Waits for the battery, and WorkManager runs it when the constraint is met.
                OcrWorkPlan(expedited = false, requiresBatteryNotLow = true)
            } else {
                // Now, with no battery constraint to conflict with expedited, and the job itself
                // stops and retries if the battery drops while it reads.
                OcrWorkPlan(expedited = true, requiresBatteryNotLow = false)
            }
        }
    }
}

/**
 * Starting, watching and stopping the background reading of a book.
 *
 * One request per book, and asking twice does not make a second one: the work is unique by name
 * and an existing request is kept. That is what stops him opening the book again from starting a
 * second reader over the same pages.
 */
class OcrJobs(private val context: Context) {

    private val workManager: WorkManager get() = WorkManager.getInstance(context)

    fun enqueue(bookId: Long, file: File, pages: Int) {
        if (!OcrWorkDependencies.isReady()) return
        val plan = OcrWorkPlan.forBattery(batteryPercent(), isCharging())
        val builder = OneTimeWorkRequestBuilder<OcrBookWorker>()
            .setInputData(
                workDataOf(
                    OcrBookWorker.KEY_BOOK_ID to bookId,
                    OcrBookWorker.KEY_FILE_PATH to file.absolutePath,
                    OcrBookWorker.KEY_PAGES to pages,
                ),
            )
            // On-device work: the resource that matters is the battery, not the network.
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
        if (plan.requiresBatteryNotLow) {
            builder.setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
        }
        if (plan.expedited) {
            builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
        workManager.enqueueUniqueWork(
            OcrBookWorker.uniqueName(bookId),
            ExistingWorkPolicy.KEEP,
            builder.build(),
        )
    }

    private fun batteryPercent(): Int? {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
            ?: return null
        val value = manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return value.takeIf { it in 0..100 }
    }

    private fun isCharging(): Boolean {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
            ?: return false
        return manager.isCharging
    }

    fun cancel(bookId: Long) {
        workManager.cancelUniqueWork(OcrBookWorker.uniqueName(bookId))
    }

    fun observe(bookId: Long): Flow<OcrJobState> =
        workManager.getWorkInfosForUniqueWorkFlow(OcrBookWorker.uniqueName(bookId))
            .map { infos -> infos.firstOrNull().toState() }

    private fun WorkInfo?.toState(): OcrJobState {
        if (this == null) return OcrJobState()
        return OcrJobState(
            enqueued = state == WorkInfo.State.ENQUEUED,
            running = state == WorkInfo.State.RUNNING,
            done = progress.getInt(OcrBookWorker.KEY_DONE, 0),
            total = progress.getInt(OcrBookWorker.KEY_TOTAL, 0),
            failed = state == WorkInfo.State.FAILED,
        )
    }
}
