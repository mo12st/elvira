package com.paperink.app

import android.app.Application

class PaperInkApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // The background OCR job is built by WorkManager, so it cannot be handed these. It gets
        // the same database and the same model the reading screen uses, not copies of them.
        com.paperink.core.data.ocr.OcrWorkDependencies.dao = container.ocrDao
        com.paperink.core.data.ocr.OcrWorkDependencies.tessData = container.tessData
    }
}
