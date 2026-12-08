package com.paperink.app

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.paperink.core.data.online.Definition
import com.paperink.core.data.translate.LookupRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.navigation.compose.rememberNavController
import com.paperink.core.data.prefs.AppPreferences
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.IconBooks
import com.paperink.core.designsystem.component.IconHome
import com.paperink.core.designsystem.component.IconLayers
import com.paperink.core.designsystem.component.IconPerson
import com.paperink.core.data.repo.LibraryStats
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.designsystem.theme.ThemeMode
import com.paperink.feature.collections.CollectionDetailScreen
import com.paperink.feature.collections.CollectionDetailViewModel
import com.paperink.feature.collections.CollectionEditorScreen
import com.paperink.feature.collections.CollectionEditorViewModel
import com.paperink.feature.collections.CollectionsScreen
import com.paperink.feature.collections.CollectionsViewModel
import com.paperink.feature.details.BookDetailsScreen
import com.paperink.feature.details.BookDetailsViewModel
import com.paperink.feature.home.HomeScreen
import com.paperink.feature.home.HomeViewModel
import com.paperink.feature.library.BookEditorScreen
import com.paperink.feature.library.BookEditorViewModel
import com.paperink.feature.library.LibraryScreen
import com.paperink.feature.library.LibraryViewModel
import com.paperink.app.reader.ReaderScreen
import com.paperink.app.reader.ReaderViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val COLLECTIONS = "collections"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val BOOK = "book/{bookId}"
    const val BOOK_EDIT = "book-edit/{bookId}"
    const val COLLECTION = "collection/{collectionId}"
    const val COLLECTION_EDIT = "collection-edit/{collectionId}"
    const val VOCABULARY = "vocabulary"
    const val QUOTES = "quotes"
    const val NOTES = "notes"
    const val READER = "reader/{bookId}?position={position}"

    fun book(id: Long) = "book/$id"
    fun bookEdit(id: Long) = "book-edit/$id"
    fun collection(id: Long) = "collection/$id"
    fun collectionEdit(id: Long) = "collection-edit/$id"
    fun reader(id: Long, position: Int? = null) = "reader/$id?position=${position ?: -1}"
}

@Composable
fun PaperInkApp(container: AppContainer) {
    // Nothing is read out of the store before the store has answered. `stored` is null until
    // then, and null never means "follow the phone": applying that cleared the choice on every
    // rebuild, and the phone's own language then took it back, which is the language flipping
    // back and forth. The settings below fall back to their defaults for drawing only.
    val stored by container.stored.collectAsState()
    val preferences = stored ?: AppPreferences()
    val themeMode = when (preferences.themeMode) {
        "light" -> ThemeMode.LIGHT
        "dark" -> ThemeMode.DARK
        "sepia" -> ThemeMode.SEPIA
        else -> ThemeMode.SYSTEM
    }

    // The one place a language is applied. It applies the stored choice, and only once the store
    // has given one.
    LaunchedEffect(stored?.language) {
        val storedLanguage = LanguagePolicy.startupLanguage(stored?.language) ?: return@LaunchedEffect
        applyLanguage(storedLanguage)
    }

    AppTextScale(preferences.fontScale) {
    PaperTheme(mode = themeMode) {
        val palette = PaperTheme.palette
        SystemBars(isDark = palette.isDark)

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val route = backStackEntry?.destination?.route
        val showBar = route == Routes.HOME || route == Routes.LIBRARY || route == Routes.COLLECTIONS ||
            route == Routes.PROFILE
        val scope = rememberCoroutineScope()

        Column(Modifier.fillMaxSize().background(palette.background)) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.weight(1f),
            ) {
                composable(Routes.HOME) {
                    val vm: HomeViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { HomeViewModel(container.books, container.collections, container.preferences) }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    HomeScreen(
                        state = state,
                        isDark = palette.isDark,
                        onOpenBook = { navController.navigate(Routes.book(it)) },
                        onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
                        onOpenCollection = { navController.navigate(Routes.collection(it)) },
                        onAddBook = { navController.navigate(Routes.bookEdit(0L)) },
                        onToggleTheme = {
                            scope.launch {
                                container.preferences.setThemeMode(if (palette.isDark) "light" else "dark")
                            }
                        },
                    )
                }

                composable(Routes.LIBRARY) {
                    val vm: LibraryViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                LibraryViewModel(
                                    container.books,
                                    container.collections,
                                    container.preferences,
                                    container.importer,
                                    container.finder,
                                    container.phoneScanner,
                                    container.scanRequest,
                                )
                            }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    val pickFiles = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenMultipleDocuments(),
                    ) { uris -> vm.importFiles(uris) }
                    val context = LocalContext.current
                    val pickFolder = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocumentTree(),
                    ) { uri ->
                        if (uri != null) {
                            try {
                                context.contentResolver.takePersistableUriPermission(
                                    uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            } catch (_: SecurityException) {
                                // A provider may refuse to persist the grant; the scan still runs now.
                            }
                            vm.chooseFolder(uri)
                        }
                    }

                    // The books on the phone are found through its own index, so the only step is
                    // the system's "all files" screen. Coming back from it, the answer is read
                    // again and a scan starts only when the access was really granted.
                    val phoneAccess = remember { mutableStateOf(container.phoneScanner.canRead()) }
                    val askForFiles = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission(),
                    ) { granted ->
                        scope.launch { container.preferences.setPhoneScanDone(true) }
                        phoneAccess.value = container.phoneScanner.canRead()
                        if (granted) vm.scanPhone()
                    }
                    val openAllFiles = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult(),
                    ) {
                        phoneAccess.value = container.phoneScanner.canRead()
                        if (phoneAccess.value) {
                            scope.launch { container.preferences.setPhoneScanDone(true) }
                            vm.scanPhone()
                        }
                    }
                    val requestPhoneAccess = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            val intent = Intent(
                                android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                android.net.Uri.parse("package:" + context.packageName),
                            )
                            runCatching { openAllFiles.launch(intent) }
                                .onFailure {
                                    openAllFiles.launch(
                                        Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                                    )
                                }
                        } else {
                            askForFiles.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                        Unit
                    }
                    LaunchedEffect(Unit) {
                        val prefs = container.preferences.current()
                        if (prefs.phoneScanDone) return@LaunchedEffect
                        if (container.phoneScanner.canRead()) {
                            container.preferences.setPhoneScanDone(true)
                            vm.scanPhone()
                        } else if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
                            // Before Android 11 the one storage permission can be asked for
                            // directly, so it is asked once on the first open.
                            askForFiles.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                        // From Android 11 the grant lives on the system's own screen; the shelf
                        // carries the one action that opens it, so nothing is asked behind his back.
                    }

                    LibraryScreen(
                        state = state,
                        onOpenBook = { navController.navigate(Routes.book(it)) },
                        onToggleSelection = vm::toggleSelection,
                        onClearSelection = vm::clearSelection,
                        onQueryChange = vm::setQuery,
                        onToggleSearch = vm::toggleSearch,
                        onFilter = vm::setFilter,
                        onSort = vm::setSort,
                        onView = vm::setView,
                        onOpenMenu = vm::openMenu,
                        onOpenPanel = vm::openPanel,
                        onApplyStatus = vm::applyStatus,
                        onAddToCollection = vm::addSelectionToCollection,
                        onDelete = vm::deleteSelection,
                        onAddBook = { navController.navigate(Routes.bookEdit(0L)) },
                        onImport = {
                            pickFiles.launch(
                                arrayOf(
                                    "application/epub+zip",
                                    "application/pdf",
                                    "text/plain",
                                    "application/octet-stream",
                                ),
                            )
                        },
                        onDismissMessage = vm::clearMessage,
                        onRescanMissing = vm::rescanMissing,
                        phoneAccess = phoneAccess.value,
                        onRequestPhoneAccess = requestPhoneAccess,
                        onScanPhone = vm::scanPhone,
                    )
                }

                composable(Routes.COLLECTIONS) {
                    val vm: CollectionsViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { CollectionsViewModel(container.books, container.collections) }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    CollectionsScreen(
                        state = state,
                        onOpenCollection = { navController.navigate(Routes.collection(it)) },
                        onNewCollection = { navController.navigate(Routes.collectionEdit(0L)) },
                    )
                }

                composable(Routes.PROFILE) {
                    val prefs by container.preferences.preferences.collectAsState(initial = AppPreferences())
                    val editing = androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf(false)
                    }
                    ProfileScreen(
                        state = ProfileState(name = prefs.profileName, avatarPath = prefs.avatarPath),
                        onEditName = { editing.value = true },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    )
                    if (editing.value) {
                        val draft = androidx.compose.runtime.remember {
                            androidx.compose.runtime.mutableStateOf(prefs.profileName)
                        }
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { editing.value = false },
                            title = { androidx.compose.material3.Text(stringResource(R.string.profile_name_prompt)) },
                            text = {
                                androidx.compose.material3.OutlinedTextField(
                                    value = draft.value,
                                    onValueChange = { draft.value = it },
                                    singleLine = true,
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        scope.launch { container.preferences.setProfileName(draft.value.trim()) }
                                        editing.value = false
                                    },
                                ) { androidx.compose.material3.Text(stringResource(R.string.action_save)) }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = { editing.value = false }) {
                                    androidx.compose.material3.Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }
                }

                composable(Routes.SETTINGS) {
                    val prefs by container.preferences.preferences.collectAsState(initial = AppPreferences())
                    val context = LocalContext.current
                    val stats = androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf(LibraryStats())
                    }
                    androidx.compose.runtime.LaunchedEffect(Unit) { stats.value = container.books.stats() }
                    val wordCount by container.knowledge.vocabularyCount()
                        .collectAsStateWithLifecycle(initialValue = 0)
                    val quoteCount by container.knowledge.quoteCount()
                        .collectAsStateWithLifecycle(initialValue = 0)
                    val noteCount by container.notes.count()
                        .collectAsStateWithLifecycle(initialValue = 0)
                    val pickAvatar = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.GetContent(),
                    ) { uri ->
                        if (uri != null) {
                            scope.launch {
                                val target = java.io.File(context.filesDir, "avatar.img")
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    target.outputStream().use { output -> input.copyTo(output) }
                                }
                                container.preferences.setAvatarPath(target.absolutePath)
                            }
                        }
                    }
                    val version = androidx.compose.runtime.remember {
                        runCatching {
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName
                        }.getOrNull().orEmpty()
                    }
                    val pickFolder = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocumentTree(),
                    ) { uri ->
                        if (uri != null) {
                            try {
                                context.contentResolver.takePersistableUriPermission(
                                    uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            } catch (_: SecurityException) {
                                // A provider may refuse to persist the grant.
                            }
                            scope.launch {
                                val name = runCatching {
                                    android.provider.DocumentsContract.getTreeDocumentId(uri)
                                }.getOrNull()?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
                                    ?: uri.lastPathSegment.orEmpty()
                                container.preferences.setBookFolder(uri.toString(), name)
                            }
                        }
                    }
                    SettingsScreen(
                        state = SettingsState(
                            language = prefs.language,
                            theme = prefs.themeMode,
                            fontScale = prefs.fontScale,
                            folderName = prefs.bookFolderName,
                            versionName = version,
                            packageName = context.packageName,
                            hasAvatar = prefs.avatarPath != null,
                            vocabularyCount = wordCount,
                            quoteCount = quoteCount,
                            noteCount = noteCount,
                            onlineMetadata = prefs.onlineMetadata,
                        ),
                        // Only the preference is written here. The root effect above is the one
                        // place that applies a language, and it does it once the choice is
                        // stored, so a rebuild cannot race a write that never landed.
                        onLanguage = { value ->
                            // The write belongs to the app, not to this screen: the language
                            // change rebuilds the screen, and a rebuild must not cancel it.
                            container.appScope.launch {
                                LanguagePolicy.choose(
                                    language = value,
                                    shownTag = AppCompatDelegate.getApplicationLocales().toLanguageTags(),
                                    store = { container.preferences.setLanguage(it) },
                                    apply = { applyLanguage(it) },
                                )
                            }
                        },
                        onTheme = { value -> scope.launch { container.preferences.setThemeMode(value) } },
                        onFontScale = { value -> scope.launch { container.preferences.setFontScale(value) } },
                        onOnlineMetadata = { value ->
                            scope.launch { container.preferences.setOnlineMetadata(value) }
                        },
                        onScanFolder = {
                            container.scanRequest.value = true
                            navController.navigate(Routes.LIBRARY)
                        },
                        onChangePicture = { pickAvatar.launch("image/*") },
                        onOpenVocabulary = { navController.navigate(Routes.VOCABULARY) },
                        onOpenQuotes = { navController.navigate(Routes.QUOTES) },
                        onOpenNotes = { navController.navigate(Routes.NOTES) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.VOCABULARY) {
                    val words by container.knowledge.vocabulary()
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    var lookupWord by remember { mutableStateOf("") }
                    var lookingUp by remember { mutableStateOf(false) }
                    var lookedUp by remember { mutableStateOf<String?>(null) }
                    var refused by remember { mutableStateOf(false) }
                    var senses by remember { mutableStateOf<List<Definition>>(emptyList()) }
                    VocabularyScreen(
                        lookup = VocabularyLookup(
                            word = lookupWord,
                            busy = lookingUp,
                            lookedUp = lookedUp,
                            refused = refused,
                            senses = senses,
                        ),
                        onWordChange = {
                            lookupWord = it
                            refused = false
                        },
                        onLookup = {
                            // The gate is the same one the reader uses: one word, checked before
                            // a request exists, so a pasted passage never leaves the phone.
                            val term = LookupRules.singleWord(lookupWord)
                            if (term == null) {
                                refused = true
                                lookedUp = null
                                senses = emptyList()
                            } else {
                                scope.launch {
                                    lookingUp = true
                                    refused = false
                                    val language = LookupRules.scriptLanguage(term).ifBlank { "en" }
                                    val found = withContext(Dispatchers.IO) {
                                        container.dictionary.define(term, language)
                                    }
                                    lookingUp = false
                                    senses = found
                                    lookedUp = term
                                    if (found.isNotEmpty()) {
                                        withContext(Dispatchers.IO) {
                                            container.knowledge.recordLookup(
                                                term = term,
                                                language = language,
                                                translation = found.first().meaning,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        words = words.map {
                            VocabularyItem(
                                id = it.id,
                                bookId = it.bookId,
                                term = it.term,
                                translation = it.translation,
                                bookTitle = it.bookTitle,
                                position = it.position,
                                positionKind = it.positionKind,
                                lookups = it.lookups,
                            )
                        },
                        onOpen = { word ->
                            word.bookId?.let { navController.navigate(Routes.reader(it, word.position)) }
                        },
                        onDelete = { word -> scope.launch { container.knowledge.removeWord(word.id) } },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.QUOTES) {
                    val quotes by container.knowledge.quotes()
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    // One note per passage, read from the notes table, so the archive and the
                    // notes list show the same words and neither can drift from the other.
                    val quoteNotes by container.knowledge.notesOnQuotes()
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val noteByQuote = quoteNotes.associateBy { it.quoteId }
                    QuotesScreen(
                        quotes = quotes.map {
                            QuoteItem(
                                id = it.id,
                                bookId = it.bookId,
                                bookTitle = it.bookTitle,
                                bookAuthor = it.bookAuthor,
                                text = it.text,
                                note = noteByQuote[it.id]?.text.orEmpty(),
                                position = it.position,
                                positionKind = it.positionKind,
                            )
                        },
                        onOpen = { quote ->
                            navController.navigate(Routes.reader(quote.bookId, quote.position))
                        },
                        onNote = { quote, note ->
                            scope.launch {
                                container.knowledge.saveQuoteNote(
                                    quoteId = quote.id,
                                    bookId = quote.bookId,
                                    bookTitle = quote.bookTitle,
                                    position = quote.position,
                                    positionKind = quote.positionKind,
                                    note = note,
                                )
                            }
                        },
                        onDelete = { quote -> scope.launch { container.knowledge.removeQuote(quote.id) } },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.NOTES) {
                    val notes by container.notes.notes()
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    NotesScreen(
                        notes = notes.map {
                            NoteItem(
                                id = it.id,
                                bookId = it.bookId,
                                bookTitle = it.bookTitle,
                                text = it.text,
                                position = it.position,
                                positionKind = it.positionKind,
                                createdAt = it.createdAt,
                                quoteId = it.quoteId,
                            )
                        },
                        onOpen = { note ->
                            note.bookId?.let { navController.navigate(Routes.reader(it, note.position)) }
                        },
                        onEdit = { note, text ->
                            scope.launch { container.notes.edit(note.id, text) }
                        },
                        onDelete = { note -> scope.launch { container.notes.remove(note.id) } },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.BOOK) { entry ->
                    val bookId = entry.arguments?.getString("bookId")?.toLongOrNull() ?: 0L
                    val vm: BookDetailsViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                BookDetailsViewModel(
                                    container.books,
                                    container.collections,
                                    container.importer,
                                    container.outside,
                                    container.preferences,
                                    bookId,
                                )
                            }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    BookDetailsScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.bookEdit(bookId)) },
                        onRescan = vm::rescan,
                        onRate = vm::setRating,
                        onToggleFavorite = vm::toggleFavorite,
                        onStatus = vm::setStatus,
                        onStartReview = vm::startReview,
                        onReviewDraft = vm::setReviewDraft,
                        onTagsDraft = vm::setTagsDraft,
                        onRatingDraft = vm::setRatingDraft,
                        onSaveReview = vm::saveReview,
                        onCancelReview = vm::cancelReview,
                        onToggleCollectionPicker = vm::toggleCollectionPicker,
                        onAddToCollection = vm::addToCollection,
                        onRemoveFromCollection = vm::removeFromCollection,
                        onRequestDelete = vm::requestDelete,
                        onCancelDelete = vm::cancelDelete,
                        onConfirmDelete = vm::confirmDelete,
                        onRead = { navController.navigate(Routes.reader(bookId)) },
                    )
                }

                composable(
                    route = Routes.READER,
                    arguments = listOf(
                        androidx.navigation.navArgument("position") {
                            type = androidx.navigation.NavType.IntType
                            defaultValue = -1
                        },
                    ),
                ) { entry ->
                    val bookId = entry.arguments?.getString("bookId")?.toLongOrNull() ?: 0L
                    val vm: ReaderViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                val startAt = entry.arguments?.getString("position")?.toIntOrNull()
                                    ?.takeIf { it >= 0 }
                                ReaderViewModel(
                                    bookId = bookId,
                                    books = container.books,
                                    files = container.bookFiles,
                                    preferences = container.preferences,
                                    ocrDao = container.ocrDao,
                                    tessData = container.tessData,
                                    translator = container.translator,
                                    ocrJobs = container.ocrJobs,
                                    knowledge = container.knowledge,
                                    dictionary = container.dictionary,
                                    notes = container.notes,
                                    startAt = startAt,
                                )
                            }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
                    androidx.compose.runtime.DisposableEffect(lifecycle, vm) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                                    vm.flush()
                                    vm.setForeground(false)
                                }
                                androidx.lifecycle.Lifecycle.Event.ON_START -> vm.setForeground(true)
                                else -> Unit
                            }
                        }
                        lifecycle.addObserver(observer)
                        onDispose {
                            lifecycle.removeObserver(observer)
                            vm.flush()
                        }
                    }
                    ReaderScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onParagraphVisible = vm::onParagraphVisible,
                        onPageChanged = vm::onPageChanged,
                        onTextView = vm::setTextView,
                        onRetry = vm::load,
                        onOcrWholeBook = vm::ocrWholeBook,
                        onStopOcr = vm::stopWholeBookOcr,
                        onOrientation = vm::cycleOrientation,
                        onMark = vm::toggleMark,
                        onGoToMark = vm::goToMark,
                        onBrightness = vm::cycleBrightness,
                        onJumpTo = vm::jumpTo,
                        onTranslate = vm::translateText,
                        onTranslatePage = vm::translatePage,
                        onCloseTranslation = vm::closeTranslation,
                        onRetryTranslation = vm::retryTranslation,
                        onDefine = vm::defineSelection,
                        onSaveQuote = vm::saveQuote,
                        onOpenNote = vm::openNote,
                        onNoteDraft = vm::setNoteDraft,
                        onSaveNote = vm::saveNote,
                        onCloseNote = vm::closeNote,
                    )
                }

                composable(Routes.BOOK_EDIT) { entry ->
                    val bookId = entry.arguments?.getString("bookId")?.toLongOrNull() ?: 0L
                    val vm: BookEditorViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { BookEditorViewModel(container.books, bookId) }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    androidx.compose.runtime.LaunchedEffect(state.finished) {
                        if (state.finished) navController.popBackStack()
                    }
                    BookEditorScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onTitle = vm::setTitle,
                        onAuthor = vm::setAuthor,
                        onGenre = vm::setGenre,
                        onPublisher = vm::setPublisher,
                        onYear = vm::setYear,
                        onPages = vm::setPages,
                        onLanguage = vm::setLanguage,
                        onIsbn = vm::setIsbn,
                        onFormat = vm::setFormat,
                        onDescription = vm::setDescription,
                        onTags = vm::setTags,
                        onStatus = vm::setStatus,
                        onSave = { vm.save() },
                        onSaveAnyway = { vm.save(confirmDuplicate = true) },
                    )
                }

                composable(Routes.COLLECTION) { entry ->
                    val collectionId = entry.arguments?.getString("collectionId")?.toLongOrNull() ?: 0L
                    val vm: CollectionDetailViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                CollectionDetailViewModel(container.books, container.collections, collectionId)
                            }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    CollectionDetailScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.collectionEdit(collectionId)) },
                        onTogglePicker = vm::togglePicker,
                        onTogglePick = vm::togglePick,
                        onAddPicks = vm::addPicks,
                        onToggleSelection = vm::toggleSelection,
                        onRemoveSelected = vm::removeSelected,
                        onClearSelection = vm::clearSelection,
                        onRequestDelete = vm::requestDeleteCollection,
                        onCancelDelete = vm::cancelDeleteCollection,
                        onConfirmDelete = vm::deleteCollection,
                        onOpenBook = { navController.navigate(Routes.book(it)) },
                    )
                }

                composable(Routes.COLLECTION_EDIT) { entry ->
                    val collectionId = entry.arguments?.getString("collectionId")?.toLongOrNull() ?: 0L
                    val vm: CollectionEditorViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { CollectionEditorViewModel(container.collections, collectionId) }
                        },
                    )
                    val state by vm.state.collectAsStateWithLifecycle()
                    androidx.compose.runtime.LaunchedEffect(state.finished) {
                        if (state.finished) navController.popBackStack()
                    }
                    CollectionEditorScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onName = vm::setName,
                        onDescription = vm::setDescription,
                        onColor = vm::setColor,
                        onSave = vm::save,
                    )
                }
            }

            if (showBar) {
                BottomBar(
                    current = route,
                    onSelect = { target ->
                        navController.navigate(target) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        }
    }
    }
}

/**
 * The app-wide text size. It changes the density's font scale rather than swapping styles, so
 * every sp in the app moves together: the screens, the bar, the labels and the reading text
 * alike. Small is 0.88, default is 1, large is 1.15.
 */
@Composable
fun AppTextScale(fontScale: String, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val factor = when (fontScale) {
        "small" -> 0.88f
        "large" -> 1.15f
        else -> 1f
    }
    CompositionLocalProvider(LocalDensity provides Density(base.density, base.fontScale * factor)) {
        content()
    }
}

/**
 * Switches the whole app to a language, right to left included.
 *
 * On API 33 and up this is the platform's own per-app locale. Below 33, which includes the
 * Android 10 phone this is for, the framework has no per-app locale store, so AppCompat keeps
 * the choice itself and rebuilds the activity with a locale-wrapped context; the layout
 * direction follows because the configuration's locale is what Compose reads for it.
 */
fun applyLanguage(language: String) {
    val tag = when (language) {
        "ar" -> "ar"
        "en" -> "en"
        else -> ""
    }
    val wanted = if (tag.isEmpty()) {
        LocaleListCompat.getEmptyLocaleList()
    } else {
        LocaleListCompat.forLanguageTags(tag)
    }
    if (AppCompatDelegate.getApplicationLocales().toLanguageTags() == wanted.toLanguageTags()) return
    AppCompatDelegate.setApplicationLocales(wanted)
}

@Composable
private fun SystemBars(isDark: Boolean) {
    val view = LocalView.current
    val palette = PaperTheme.palette
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = palette.background.toArgb()
            window.navigationBarColor = palette.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }
}

@Composable
internal fun BottomBar(current: String?, onSelect: (String) -> Unit) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().background(palette.background)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarItem(
                label = stringResource(R.string.nav_home),
                selected = current == Routes.HOME,
                onClick = { onSelect(Routes.HOME) },
                icon = { tint -> IconHome(tint) },
            )
            BarItem(
                label = stringResource(R.string.nav_library),
                selected = current == Routes.LIBRARY,
                onClick = { onSelect(Routes.LIBRARY) },
                icon = { tint -> IconBooks(tint) },
            )
            BarItem(
                label = stringResource(R.string.nav_collections),
                selected = current == Routes.COLLECTIONS,
                onClick = { onSelect(Routes.COLLECTIONS) },
                icon = { tint -> IconLayers(tint) },
            )
            BarItem(
                label = stringResource(R.string.nav_profile),
                selected = current == Routes.PROFILE,
                onClick = { onSelect(Routes.PROFILE) },
                icon = { tint -> IconPerson(tint) },
            )

        }
    }
}

@Composable
private fun BarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val palette = PaperTheme.palette
    val tint = if (selected) palette.accent else palette.inkMuted
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon(tint)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}
