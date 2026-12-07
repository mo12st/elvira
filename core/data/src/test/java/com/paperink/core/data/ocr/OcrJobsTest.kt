package com.paperink.core.data.ocr

import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * One job per book: asking twice does not start a second reader over the same pages, and stopping
 * it stops it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OcrJobsTest {

    private lateinit var workManager: WorkManager
    private lateinit var jobs: OcrJobs
    private val bookId = 42L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        jobs = OcrJobs(context)
        // The job refuses to start without these; the test only checks enqueueing and stopping.
        OcrWorkDependencies.dao = null
        OcrWorkDependencies.tessData = null
    }

    private fun infos() = workManager.getWorkInfosForUniqueWork(OcrBookWorker.uniqueName(bookId)).get()

    @Test
    fun `asking for the whole book twice leaves one job`() {
        OcrWorkDependencies.dao = FakeOcrDao()
        OcrWorkDependencies.tessData = null
        // isReady() needs both, so give it a model holder that is never used by this test.
        OcrWorkDependencies.tessData = TessData(ApplicationProvider.getApplicationContext())
        jobs.enqueue(bookId, File("/tmp/book.pdf"), pages = 120)
        jobs.enqueue(bookId, File("/tmp/book.pdf"), pages = 120)
        assertEquals(1, infos().size)
    }

    @Test
    fun `stopping the job cancels it`() {
        OcrWorkDependencies.dao = FakeOcrDao()
        OcrWorkDependencies.tessData = TessData(ApplicationProvider.getApplicationContext())
        jobs.enqueue(bookId, File("/tmp/book.pdf"), pages = 120)
        jobs.cancel(bookId)
        val states = infos().map { it.state }
        assertFalse("job still waiting after stop: $states", states.contains(WorkInfo.State.ENQUEUED))
    }
}
