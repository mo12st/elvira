package com.paperink.app

import android.content.Context
import com.paperink.core.data.db.PaperDatabase
import com.paperink.core.data.prefs.PreferencesRepository
import com.paperink.core.data.repo.BookRepository
import com.paperink.core.data.repo.CollectionRepository
import com.paperink.core.data.metadata.CoverStore
import com.paperink.core.data.metadata.MetadataExtractor
import com.paperink.core.data.repo.LibraryImporter
import com.paperink.core.data.local.LocalBookFinder
import com.paperink.core.data.local.MediaStoreScanner
import com.paperink.core.data.local.SafTreeWalker
import com.paperink.core.data.ocr.TessData
import com.paperink.core.data.reader.BookFiles
import com.paperink.core.data.online.Wiktionary
import com.paperink.core.data.repo.KnowledgeRepository
import com.paperink.core.data.repo.NoteRepository
import com.paperink.core.data.translate.TranslationService
import com.paperink.core.data.prefs.AppPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class AppContainer(context: Context) {
    /**
     * Work that has to outlive a screen: saving a setting, for instance, must survive the
     * activity being rebuilt, which is exactly what changing the language does.
     */
    val appScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate,
    )
    private val appContext = context.applicationContext
    private val database = PaperDatabase.build(appContext)

    val books = BookRepository(database.bookDao())

    /** The words he looked up and the passages he kept: his own reading, kept on this phone. */
    val knowledge = KnowledgeRepository(database.knowledgeDao(), database.noteDao())

    /** Notes he writes himself, apart from the passages he keeps. */
    val notes = NoteRepository(database.noteDao())

    /** The dictionary. The only thing it is ever given is one word. */
    val dictionary = Wiktionary()

    /** The public catalogue, asked about one book at a time and only when the file said nothing. */
    val outside = com.paperink.core.data.online.OpenLibrary()
    val collections = CollectionRepository(database.collectionDao())
    val preferences = PreferencesRepository(appContext)

    /**
     * The stored settings, or null until the store has answered.
     *
     * Null is not the same as "the default settings": a screen that read null as defaults would
     * apply the phone's language on every rebuild and fight the choice that is stored. Collected
     * from the application's own start, so a screen almost always finds the answer already here.
     */
    val stored: StateFlow<AppPreferences?> =
        preferences.preferences.stateIn(appScope, SharingStarted.Eagerly, null)
    val covers = CoverStore(appContext)
    private val extractor = MetadataExtractor(appContext)
    val importer = LibraryImporter(appContext, books, extractor, covers)

    init {
        // A library built by an earlier version can hold files the reader cannot open. Clearing
        // them once, off the main thread, keeps the shelf to books that can actually be read.
        appScope.launch { importer.markUnopenableAsJunk() }
    }

    /** Finds the books already on the phone, through a folder the person grants once. */
    val treeWalker = SafTreeWalker(appContext)
    val finder = LocalBookFinder(treeWalker)

    /** Finds books on the phone through its own file index, so nobody has to pick a folder. */
    val phoneScanner = MediaStoreScanner(appContext)

    /** The reader's own copy of a book, kept in app storage after the first open. */
    val bookFiles = BookFiles(appContext)

    /** Translation, run on the phone. No book text is ever sent anywhere. */
    val translator = TranslationService(appContext)

    /** The page text OCR reads out of scanned books, and the model it reads with. */
    val ocrDao = database.ocrDao()
    val tessData = TessData(appContext)

    /** Reading a whole book in the background: started, watched and stopped here. */
    val ocrJobs = com.paperink.core.data.ocr.OcrJobs(appContext)

    /** Settings' "scan now" raises this and the Library picks it up, so the button really scans. */
    val scanRequest = kotlinx.coroutines.flow.MutableStateFlow(false)
}
