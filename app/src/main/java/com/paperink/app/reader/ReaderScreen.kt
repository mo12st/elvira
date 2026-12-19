package com.paperink.app.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperink.core.data.ocr.OcrProgress
import com.paperink.core.data.ocr.OcrTitleExtractor
import com.paperink.core.data.reader.Chapter
import com.paperink.core.data.reader.Paragraph
import com.paperink.core.data.reader.ReaderDocument
import com.paperink.core.data.reader.ReadingPositionRules
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.IconBack
import com.paperink.core.designsystem.component.IconBookmark
import com.paperink.core.designsystem.component.IconForward
import com.paperink.core.designsystem.component.IconList
import com.paperink.core.designsystem.component.IconRotate
import com.paperink.core.designsystem.component.IconSun
import com.paperink.core.designsystem.component.IconToMark
import com.paperink.core.designsystem.component.IconNote
import com.paperink.core.designsystem.component.IconTextPage
import com.paperink.core.data.reader.QuoteHighlights
import com.paperink.core.data.translate.LookupRules
import com.paperink.core.designsystem.component.IconTranslate
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.theme.PaperNaskh
import com.paperink.core.designsystem.theme.PaperSerif
import com.paperink.core.designsystem.theme.PaperTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The reader. It takes plain state and callbacks so it can be drawn outside Android in the
 * frame renders, and so the only thing that changes the saved place is the view model.
 */
@Composable
fun ReaderScreen(
    state: ReaderState,
    onBack: () -> Unit,
    onTextView: (Boolean) -> Unit = {},
    onParagraphVisible: (Int) -> Unit,
    onPageChanged: (Int) -> Unit,
    onRetry: () -> Unit = {},
    onOcrWholeBook: () -> Unit = {},
    onStopOcr: () -> Unit = {},
    onOrientation: () -> Unit = {},
    onMark: () -> Unit = {},
    onGoToMark: () -> Unit = {},
    onBrightness: () -> Unit = {},
    onJumpTo: (Int) -> Unit = {},
    onTranslate: (String) -> Unit = {},
    onTranslatePage: () -> Unit = {},
    onCloseTranslation: () -> Unit = {},
    onRetryTranslation: (Boolean) -> Unit = {},
    onDefine: () -> Unit = {},
    onSaveQuote: () -> Unit = {},
    onOpenNote: () -> Unit = {},
    onNoteDraft: (String) -> Unit = {},
    onSaveNote: () -> Unit = {},
    onCloseNote: () -> Unit = {},
) {
    val palette = PaperTheme.palette
    var showContents by remember { mutableStateOf(false) }
    // The reading surface sets its own type sizes, so the app-wide text scale is not applied
    // on top of them here: one control, one effect.
    val base = LocalDensity.current
    // The screen stays on while a book is open, and goes back to its own rule when it closes.
    val view = androidx.compose.ui.platform.LocalView.current
    // The reading screen's own orientation lock, applied to the window that holds it.
    val activity = androidx.compose.ui.platform.LocalContext.current.findActivity()
    // The reading screen's own brightness: the phone's setting, or a dimmer or brighter window.
    DisposableEffect(state.brightness, activity) {
        val window = activity?.window
        if (window != null) {
            val wanted = when (state.brightness) {
                "dim" -> 0.35f
                "bright" -> 1f
                else -> android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            val attributes = window.attributes
            attributes.screenBrightness = wanted
            window.attributes = attributes
        }
        onDispose {
            val closing = activity?.window
            if (closing != null) {
                val attributes = closing.attributes
                attributes.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                closing.attributes = attributes
            }
        }
    }
    DisposableEffect(state.orientation, activity) {
        activity?.requestedOrientation = when (state.orientation) {
            "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            "landscape" -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
    CompositionLocalProvider(LocalDensity provides Density(base.density, 1f)) {
        // The chrome hides so the page can use the whole screen; a tap brings it back.
        var chromeVisible by remember { mutableStateOf(true) }
        var textProgress by remember { mutableStateOf<Float?>(null) }
        val content = state.content
        val pdf = content as? ReaderContent.Pdf
        val title = when {
            content is ReaderContent.Text -> content.title
            // A name OCR read off the title page is only used when the current name says nothing
            // about the book, such as a scanner's file name. A real name beats it.
            pdf != null -> if (OcrTitleExtractor.looksLikeScannerName(pdf.title)) {
                state.ocrTitle ?: pdf.title
            } else {
                pdf.title
            }
            // A book that failed to open still has a name: the header says which book failed
            // rather than leaving the slot empty above the error.
            else -> state.bookTitle
        }
        val progress: Float? = if (pdf != null) {
            (state.page + 1).toFloat() / pdf.pages
        } else {
            textProgress
        }

        Column(Modifier.fillMaxSize().background(palette.background)) {
            if (chromeVisible) {
                ReaderTopBar(
                    title = title,
                    progress = progress,
                    orientation = state.orientation,
                    brightness = state.brightness,
                    atMark = state.atMark,
                    hasMark = state.mark != null,
                    canReadText = state.reflow != null,
                    textView = state.textView,
                    hasContents = pdf != null ||
                        (content as? ReaderContent.Text)?.document?.chapters?.isNotEmpty() == true,
                    showTranslate = pdf != null,
                    onBack = onBack,
                    onMark = onMark,
                    onGoToMark = onGoToMark,
                    onContents = { showContents = true },
                    onTranslatePage = onTranslatePage,
                    onTextView = { onTextView(!state.textView) },
                    onOrientation = onOrientation,
                    onBrightness = onBrightness,
                    onNote = onOpenNote,
                )
            }

            // How far the reading of the book has got: a hairline, only while it is working.
            if (pdf != null && state.ocr.running && state.ocr.total > 0) {
                Box(Modifier.fillMaxWidth().height(2.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth(
                                (state.ocr.done.toFloat() / state.ocr.total).coerceIn(0f, 1f),
                            )
                            .fillMaxHeight()
                            .background(palette.accent),
                    )
                }
            }

            // The reading surface: a page that fits between the bars, never under them.
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures { chromeVisible = !chromeVisible }
                    },
            ) {
                when (content) {
                    ReaderContent.Loading -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.reader_opening),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkMuted,
                        )
                    }

                    is ReaderContent.Failed -> ReaderProblemView(content, onRetry)

                    is ReaderContent.Text -> {
                        val listState = rememberLazyListState(
                            initialFirstVisibleItemIndex = content.document.indexFor(content.startOffset),
                        )
                        LaunchedEffect(content.document) {
                            snapshotFlow { listState.firstVisibleItemIndex }
                                .distinctUntilChanged()
                                .collect { index ->
                                    val first = content.document.paragraphs.getOrNull(index)
                                    if (first != null) {
                                        onParagraphVisible(first.start)
                                        textProgress = ReadingPositionRules.progressFraction(
                                            first.start,
                                            content.document.length,
                                        )
                                    }
                                }
                        }
                        LaunchedEffect(state.jumpNonce) {
                            val target = state.jumpTarget
                            if (target != null && state.jumpNonce > 0) {
                                listState.scrollToItem(content.document.indexFor(target))
                            }
                        }
                        val keptOffsets = remember(state.keptQuotes) {
                            state.keptQuotes.filter {
                                it.positionKind == QuoteHighlights.KeptRules.OFFSET
                            }
                        }
                        val keptRanges = remember(content.document, keptOffsets) {
                            QuoteHighlights.ranges(
                                content.document.paragraphs,
                                keptOffsets,
                                QuoteHighlights.KeptRules.OFFSET,
                            )
                        }
                        TextPages(
                            document = content.document,
                            fontScale = state.fontScale,
                            listState = listState,
                            onTranslate = onTranslate,
                            highlights = keptRanges,
                        )
                        if (showContents) {
                            ContentsSheet(
                                chapters = content.document.chapters,
                                onPick = { chapter ->
                                    showContents = false
                                    onJumpTo(chapter.start)
                                },
                                onClose = { showContents = false },
                            )
                        }
                    }

                    is ReaderContent.Pdf -> {
                        val paragraphs = state.reflow
                        if (state.textView && paragraphs != null) {
                            // The page's own text, set the way the book is set. The page number
                            // does not move: the place is the page, in either view.
                            val pageKept = state.keptQuotes.filter {
                                it.positionKind == QuoteHighlights.KeptRules.PAGE &&
                                    it.position == state.page
                            }
                            val pageRanges = QuoteHighlights.ranges(
                                paragraphs.mapIndexed { index, text ->
                                    com.paperink.core.data.reader.Paragraph(
                                        text = text,
                                        heading = false,
                                        start = 0,
                                    )
                                },
                                pageKept,
                                QuoteHighlights.KeptRules.PAGE,
                            )
                            ReflowPages(
                                paragraphs = paragraphs,
                                fontScale = state.fontScale,
                                onTranslate = onTranslate,
                                highlights = pageRanges,
                            )
                        } else {
                            PdfPages(
                                file = content.file,
                                page = state.page.coerceIn(0, content.pages - 1),
                                pageCount = content.pages,
                                onPage = onPageChanged,
                            )
                        }
                        if (showContents) {
                            ContentsSheet(
                                chapters = emptyList(),
                                onPick = {},
                                onClose = { showContents = false },
                                ocr = state.ocr,
                                onWholeBook = onOcrWholeBook,
                                onStop = onStopOcr,
                            )
                        }
                    }
                }

                // The position marker: a hairline at the reading edge, filled as far as he has read.
                if (progress != null) {
                    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
                        androidx.compose.ui.unit.LayoutDirection.Rtl
                    val edge = if (rtl) Alignment.CenterEnd else Alignment.CenterStart
                    Box(Modifier.fillMaxHeight().width(3.dp).align(edge).background(palette.hairline))
                    Box(
                        Modifier.fillMaxHeight(progress.coerceIn(0f, 1f)).width(3.dp).align(edge)
                            .background(palette.accent),
                    )
                }

                if (state.writingNote) {
                    NoteComposer(
                        draft = state.noteDraft,
                        onDraft = onNoteDraft,
                        onSave = onSaveNote,
                        onClose = onCloseNote,
                    )
                }

                if (state.translation != null) {
                    TranslationSheet(
                        state = state.translation,
                        onClose = onCloseTranslation,
                        onRetry = onRetryTranslation,
                        onDefine = onDefine,
                        onSaveQuote = onSaveQuote,
                    )
                }
            }

            if (chromeVisible && pdf != null) {
                ReaderBottomBar(
                    page = state.page.coerceIn(0, pdf.pages - 1),
                    pages = pdf.pages,
                    onPage = onPageChanged,
                )
            }
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    progress: Float?,
    orientation: String,
    brightness: String,
    atMark: Boolean,
    hasMark: Boolean,
    hasContents: Boolean,
    showTranslate: Boolean,
    canReadText: Boolean,
    textView: Boolean,
    onBack: () -> Unit,
    onMark: () -> Unit,
    onGoToMark: () -> Unit,
    onContents: () -> Unit,
    onTranslatePage: () -> Unit,
    onTextView: () -> Unit,
    onOrientation: () -> Unit,
    onBrightness: () -> Unit,
    onNote: () -> Unit = {},
) {
    val palette = PaperTheme.palette
    val tone = palette.ink.copy(alpha = 0.05f).compositeOver(palette.surface)
    Column(Modifier.fillMaxWidth().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaperIconButton(onClick = onBack) { IconBack(palette.ink) }
            // The book's name, and where he is under it: one column, not a name and a number
            // pushed to opposite edges.
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (progress != null) {
                    Text(
                        text = stringResource(R.string.reader_percent, (progress * 100).toInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        // The tools are glyphs, not sentences. A long press says what one does. They sit on the
        // sheet's own tonal block, each on a target a thumb can find.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp)
                .background(tone, RoundedCornerShape(18.dp))
                .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReaderTool(
                label = stringResource(
                    if (atMark) R.string.reader_mark_remove else R.string.reader_mark_add,
                ),
                onClick = onMark,
            ) { tint -> IconBookmark(tint, filled = atMark) }
            ReaderTool(label = stringResource(R.string.reader_note), onClick = onNote) { tint ->
                IconNote(tint)
            }
            if (hasMark && !atMark) {
                ReaderTool(label = stringResource(R.string.reader_mark_go), onClick = onGoToMark) { tint ->
                    IconToMark(tint)
                }
            }
            if (canReadText) {
                // Only on a page whose text is clean enough to read. A page that fails the gate
                // has no text view to offer, so the control is not there to be pressed.
                ReaderTool(
                    label = stringResource(
                        if (textView) R.string.reader_view_scan else R.string.reader_view_text,
                    ),
                    onClick = onTextView,
                ) { tint -> IconTextPage(tint) }
            }
            if (showTranslate) {
                ReaderTool(label = stringResource(R.string.reader_translate), onClick = onTranslatePage) { tint ->
                    IconTranslate(tint)
                }
            }
            if (hasContents) {
                ReaderTool(label = stringResource(R.string.reader_contents), onClick = onContents) { tint ->
                    IconList(tint)
                }
            }
            ReaderTool(
                label = stringResource(
                    when (brightness) {
                        "dim" -> R.string.reader_brightness_dim
                        "bright" -> R.string.reader_brightness_bright
                        else -> R.string.reader_brightness_system
                    },
                ),
                onClick = onBrightness,
            ) { tint -> IconSun(tint) }
            ReaderTool(
                label = stringResource(
                    when (orientation) {
                        "portrait" -> R.string.reader_screen_portrait
                        "landscape" -> R.string.reader_screen_landscape
                        else -> R.string.reader_screen_auto
                    },
                ),
                onClick = onOrientation,
            ) { tint -> IconRotate(tint) }
        }
    }
}

/**
 * One tool in the reader's bar. It is a glyph; its name appears only when he holds it, so no
 * label is ever printed across the page.
 */
@Composable
private fun ReaderTool(
    label: String,
    onClick: () -> Unit,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val palette = PaperTheme.palette
    var showing by remember { mutableStateOf(false) }
    LaunchedEffect(showing) {
        if (showing) {
            kotlinx.coroutines.delay(1600)
            showing = false
        }
    }
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .semantics { contentDescription = label }
                .pointerInput(label) {
                    detectTapGestures(
                        onTap = { onClick() },
                        onLongPress = { showing = true },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            icon(palette.ink)
        }
        if (showing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 30.dp)
                    .background(palette.ink, androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.background,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * "Page 1 of 126", where the number is the control: tap it, type a page, go there.
 */
@Composable
private fun PageCounter(
    page: Int,
    pages: Int,
    onPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PaperTheme.palette
    val jumpLabel = stringResource(R.string.reader_page_jump)
    var jumping by remember { mutableStateOf(false) }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.reader_page_prefix),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = (page + 1).toString(),
            style = MaterialTheme.typography.bodySmall,
            color = palette.accent,
            maxLines = 1,
            softWrap = false,
            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
            modifier = Modifier
                .clickableText { jumping = true }
                .semantics { contentDescription = jumpLabel },
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.reader_page_of_rest, pages),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            maxLines = 1,
            softWrap = false,
        )
    }
    if (jumping) {
        PageJumpDialog(
            current = page + 1,
            pages = pages,
            onDismiss = { jumping = false },
            onGo = { wanted ->
                jumping = false
                onPage((wanted - 1).coerceIn(0, pages - 1))
            },
        )
    }
}

@Composable
private fun PageJumpDialog(
    current: Int,
    pages: Int,
    onDismiss: () -> Unit,
    onGo: (Int) -> Unit,
) {
    val palette = PaperTheme.palette
    var field by remember {
        mutableStateOf(
            TextFieldValue(
                text = current.toString(),
                selection = TextRange(0, current.toString().length),
            ),
        )
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .background(palette.background, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                .padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.reader_page_jump),
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
            )
            Text(
                text = stringResource(R.string.reader_page_jump_hint, pages),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 4.dp),
            )
            androidx.compose.foundation.text.BasicTextField(
                value = field,
                onValueChange = { typed ->
                    val digits = typed.text.filter { it.isDigit() }.take(5)
                    field = TextFieldValue(digits, selection = TextRange(digits.length))
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = palette.ink),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
                    .focusRequester(focus)
                    .background(palette.surface, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.reader_page_jump_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkMuted,
                    modifier = Modifier.clickableText(onDismiss),
                )
                Spacer(Modifier.width(24.dp))
                Text(
                    text = stringResource(R.string.reader_page_jump_go),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickableText {
                        val wanted = field.text.toIntOrNull()
                        if (wanted != null && wanted >= 1) onGo(wanted) else onDismiss()
                    },
                )
            }
        }
    }
}

/**
 * The bottom bar of a PDF: the page, the bar that moves it, and how much of the book has been
 * read. All of it sits below the page, in its own band, so it never covers the book's own text.
 */
@Composable
private fun ReaderBottomBar(
    page: Int,
    pages: Int,
    onPage: (Int) -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().background(palette.background)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageCounter(
                page = page,
                pages = pages,
                onPage = onPage,
                modifier = Modifier.weight(1f),
            )
            ReaderTool(
                label = stringResource(R.string.reader_previous),
                onClick = { if (page > 0) onPage(page - 1) },
            ) { tint -> IconBack(if (page > 0) tint else tint.copy(alpha = 0.3f)) }
            ReaderTool(
                label = stringResource(R.string.reader_next),
                onClick = { if (page < pages - 1) onPage(page + 1) },
            ) { tint -> IconForward(if (page < pages - 1) tint else tint.copy(alpha = 0.3f)) }
        }
        if (pages > 1) {
            androidx.compose.material3.Slider(
                value = page.toFloat(),
                onValueChange = { target ->
                    val wanted = Math.round(target).coerceIn(0, pages - 1)
                    if (wanted != page) onPage(wanted)
                },
                valueRange = 0f..(pages - 1).toFloat(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun ReaderProblemView(content: ReaderContent.Failed, onRetry: () -> Unit) {
    val palette = PaperTheme.palette
    val message = when (content.problem) {
        ReaderProblem.NOT_FOUND -> stringResource(R.string.reader_error_not_found)
        ReaderProblem.NO_FILE -> stringResource(R.string.reader_error_no_file)
        ReaderProblem.UNREADABLE -> stringResource(R.string.reader_error_unreadable)
        ReaderProblem.TOO_LARGE -> stringResource(R.string.reader_error_too_large, content.detail ?: "")
        ReaderProblem.EMPTY -> stringResource(R.string.reader_error_empty)
        ReaderProblem.UNSUPPORTED -> stringResource(R.string.reader_error_unsupported)
        ReaderProblem.PDF_FAILED -> if (content.detail.isNullOrBlank()) {
            stringResource(R.string.reader_error_pdf)
        } else {
            stringResource(R.string.reader_error_pdf_named, content.detail)
        }
    }
    Column(Modifier.fillMaxSize().padding(28.dp)) {
        Text(text = message, style = MaterialTheme.typography.bodyLarge, color = palette.inkMuted)
        // Going back is the header's chevron, here as everywhere else. This is the other thing
        // an error offers: trying again.
        if (content.problem != ReaderProblem.NO_FILE && content.problem != ReaderProblem.NOT_FOUND) {
            Text(
                text = stringResource(R.string.reader_retry),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                modifier = Modifier.padding(top = 16.dp).clickableText(onRetry),
            )
        }
    }
}

private fun Modifier.clickableText(onClick: () -> Unit): Modifier = clickable(onClick = onClick)


/** The book's own contents, over the page, closed by picking a chapter or by the scrim. */

/**
 * The translation sheet: what he asked about, and what came back. The text is translated on the
 * phone; the only network use is the one-time model download, which is offered here in words
 * rather than happening quietly.
 */
@Composable
internal fun TranslationSheet(
    state: TranslationState,
    onClose: () -> Unit,
    onRetry: (Boolean) -> Unit,
    onDefine: () -> Unit = {},
    onSaveQuote: () -> Unit = {},
    onOpenNote: () -> Unit = {},
    onNoteDraft: (String) -> Unit = {},
    onSaveNote: () -> Unit = {},
    onCloseNote: () -> Unit = {},
) {
    val palette = PaperTheme.palette
    Box(Modifier.fillMaxSize().background(palette.background.copy(alpha = 0.97f))) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.reader_translate_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.reader_translate_close),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickableText(onClose),
                )
            }
            LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp)) {
                if (state.original.isNotBlank()) {
                    item {
                        Text(
                            text = state.original,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                        )
                    }
                }
                item {
                    when {
                        state.busy -> Text(
                            text = stringResource(R.string.reader_translate_busy),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkMuted,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                        state.result != null -> Text(
                            text = state.result,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                        else -> Column(Modifier.padding(top = 16.dp)) {
                            Text(
                                text = stringResource(
                                    when (state.problem) {
                                        TranslationProblem.NO_TEXT -> R.string.reader_page_image_only
                                        TranslationProblem.SAME_LANGUAGE -> R.string.reader_translate_same
                                        TranslationProblem.NEEDS_WIFI -> R.string.reader_translate_wifi
                                        TranslationProblem.NO_NETWORK -> R.string.reader_translate_no_network
                                        else -> R.string.reader_translate_failed
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkMuted,
                            )
                            if (state.problem != TranslationProblem.NO_TEXT) {
                                Text(
                                    text = stringResource(R.string.reader_retry),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 14.dp)
                                        .clickableText {
                                            onRetry(state.problem == TranslationProblem.NEEDS_WIFI)
                                        },
                                )
                            }
                        }
                    }
                }

                // The dictionary: only a single word is ever asked about, and the line under the
                // button says exactly what leaves the phone when it is pressed.
                if (LookupRules.isSingleWord(state.original)) {
                    item {
                        Text(
                            text = stringResource(R.string.reader_define),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            modifier = Modifier.padding(top = 22.dp).clickableText(onDefine),
                        )
                        Text(
                            text = stringResource(R.string.reader_define_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                if (state.defining) {
                    item {
                        Text(
                            text = stringResource(R.string.reader_define_busy),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkMuted,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                if (state.notAWord) {
                    item {
                        Text(
                            text = stringResource(R.string.reader_define_not_a_word),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                if (state.dictionaryEmpty && !state.defining) {
                    item {
                        Text(
                            text = stringResource(R.string.reader_define_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                items(state.definitions.size) { index ->
                    val sense = state.definitions[index]
                    Column(Modifier.padding(top = 14.dp)) {
                        if (sense.partOfSpeech.isNotBlank()) {
                            Text(
                                text = sense.partOfSpeech,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                            )
                        }
                        Text(
                            text = sense.meaning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }

                if (state.original.isNotBlank()) {
                    item {
                        Text(
                            text = if (state.quoteSaved) {
                                stringResource(R.string.reader_quote_saved)
                            } else {
                                stringResource(R.string.reader_save_quote)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.quoteSaved) palette.inkMuted else palette.accent,
                            modifier = Modifier.padding(top = 26.dp)
                                .clickableText { if (!state.quoteSaved) onSaveQuote() },
                        )
                    }
                }
            }
        }
    }
}


/**
 * Writing a note of his own about the place he is reading.
 *
 * Nothing is selected to open this and nothing is quoted by it: the words are his. An empty note
 * is not stored, and the button says what it will do rather than leaving him guessing.
 */
@Composable
private fun NoteComposer(
    draft: String,
    onDraft: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = PaperTheme.palette
    Box(
        Modifier.fillMaxSize().background(palette.background.copy(alpha = 0.97f))
            .padding(20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.note_new),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.reader_translate_close),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickableText(onClose),
                )
            }
            OutlinedTextField(
                value = draft,
                onValueChange = onDraft,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                minLines = 4,
                placeholder = { Text(stringResource(R.string.note_hint), color = palette.inkMuted) },
            )
            Text(
                text = stringResource(R.string.note_save),
                style = MaterialTheme.typography.labelLarge,
                color = if (draft.isBlank()) palette.inkMuted else palette.accent,
                modifier = Modifier.padding(top = 16.dp)
                    .clickableText { if (draft.isNotBlank()) onSave() },
            )
        }
    }
}

@Composable
internal fun ContentsSheet(
    chapters: List<Chapter>,
    onPick: (Chapter) -> Unit,
    onClose: () -> Unit,
    ocr: OcrProgress? = null,
    onWholeBook: () -> Unit = {},
    onStop: () -> Unit = {},
) {
    val palette = PaperTheme.palette
    // The sheet's own surface, deeper than the page it covers, so the reading block can sit on
    // it and read as a block.
    val tone = palette.ink.copy(alpha = 0.05f).compositeOver(palette.surface)
    Box(
        Modifier
            .fillMaxSize()
            .background(palette.background.copy(alpha = 0.97f)),
    ) {
        Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.reader_contents),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.reader_contents_close),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickableText(onClose),
                )
            }
            Box(Modifier.fillMaxWidth().padding(top = 14.dp).height(1.dp).background(palette.hairline))

            LazyColumn(Modifier.fillMaxSize().padding(top = 14.dp)) {
                if (ocr != null) {
                    item {
                        // Reading the whole book: its glyph, its name, its progress and Stop, all
                        // in one block, because they are one thing.
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(tone, RoundedCornerShape(18.dp))
                                .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable(enabled = !ocr.wholeBook, onClick = onWholeBook),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconTextPage(palette.ink, 22.dp)
                                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                    Text(
                                        text = stringResource(R.string.reader_ocr_whole),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.ink,
                                    )
                                    Text(
                                        text = if (ocr.wholeBook) {
                                            stringResource(
                                                R.string.reader_ocr_whole_running,
                                                ocr.done,
                                                ocr.total,
                                            )
                                        } else {
                                            stringResource(
                                                R.string.reader_ocr_progress,
                                                ocr.done,
                                                ocr.total,
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.inkMuted,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                            if (ocr.background) {
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.reader_ocr_still_reading),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkMuted,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = stringResource(R.string.reader_ocr_stop),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.accent,
                                        modifier = Modifier.clickableText(onStop),
                                    )
                                }
                            }
                            if (ocr.done > 0 || ocr.wholeBook) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                        .height(2.dp)
                                        .background(palette.hairline),
                                ) {
                                    if (ocr.total > 0) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(
                                                    (ocr.done.toFloat() / ocr.total).coerceIn(0f, 1f),
                                                )
                                                .fillMaxHeight()
                                                .background(palette.accent),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                itemsIndexed(chapters) { index, chapter ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onPick(chapter) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkMuted,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                        Text(
                            text = chapter.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextPages(
    document: ReaderDocument,
    fontScale: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onTranslate: (String) -> Unit = {},
    highlights: Map<Int, List<IntRange>> = emptyMap(),
) {
    val palette = PaperTheme.palette
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 64.dp),
    ) {
        itemsIndexed(document.paragraphs) { index, paragraph ->
            ParagraphView(
                paragraph = paragraph,
                fontScale = fontScale,
                color = palette.ink,
                highlights = highlights[index].orEmpty(),
                highlight = palette.accent.copy(alpha = 0.16f),
                onLongPress = { onTranslate(paragraph.text) },
            )
        }
    }
}

/**
 * A page's text, read the way a book is read: the same type, the same measure, one paragraph
 * after another. Nothing here knows about pages; the page is what the counter says.
 */
@Composable
private fun ReflowPages(
    paragraphs: List<String>,
    fontScale: String,
    onTranslate: (String) -> Unit,
    highlights: Map<Int, List<IntRange>> = emptyMap(),
) {
    val palette = PaperTheme.palette
    // What he has picked: which paragraph, and which characters in it. Holding a word picks it;
    // tapping another word in the same paragraph widens the choice to the phrase between them.
    // Only this range is ever translated, so only this range could ever leave the phone.
    var picked by remember(paragraphs) { mutableStateOf<Pair<Int, IntRange>?>(null) }
    val highlight = palette.accent.copy(alpha = 0.16f)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 64.dp),
    ) {
        itemsIndexed(paragraphs) { index, paragraph ->
            val selected = picked?.takeIf { it.first == index }?.second
            ParagraphView(
                paragraph = Paragraph(text = paragraph, heading = false, start = 0),
                fontScale = fontScale,
                color = palette.ink,
                selected = selected,
                highlights = highlights[index].orEmpty(),
                highlight = highlight,
                onWordAt = { offset ->
                    val word = TextSelection.wordAt(paragraph, offset)
                    if (word != null) {
                        val current = picked
                        val range = if (current != null && current.first == index) {
                            TextSelection.joined(current.second, word)
                        } else {
                            word
                        }
                        picked = index to range
                        onTranslate(TextSelection.slice(paragraph, range))
                    }
                },
                onTapAt = { offset ->
                    val current = picked
                    val word = TextSelection.wordAt(paragraph, offset)
                    if (current != null && current.first == index && word != null) {
                        val range = TextSelection.joined(current.second, word)
                        picked = index to range
                        onTranslate(TextSelection.slice(paragraph, range))
                    }
                },
            )
        }
    }
}

/** Body size in sp for the three steps, before the Arabic bump. */
private fun readerSize(fontScale: String): Int = when (fontScale) {
    "small" -> 16
    "large" -> 22
    else -> 18
}

private fun isMostlyArabic(text: String): Boolean {
    if (text.isEmpty()) return false
    var arabic = 0
    var letters = 0
    for (c in text) {
        when {
            c in '\u0600'..'\u06FF' -> {
                arabic++
                letters++
            }
            c.isLetter() -> letters++
        }
    }
    return letters > 0 && arabic * 10 >= letters * 3
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParagraphView(
    paragraph: Paragraph,
    fontScale: String,
    color: androidx.compose.ui.graphics.Color,
    selected: IntRange? = null,
    /** Passages he kept, painted where they sit in this paragraph. */
    highlights: List<IntRange> = emptyList(),
    highlight: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Transparent,
    onWordAt: ((Int) -> Unit)? = null,
    onTapAt: ((Int) -> Unit)? = null,
    onLongPress: () -> Unit = {},
) {
    val arabic = isMostlyArabic(paragraph.text)
    val size = (readerSize(fontScale) * if (arabic) 1.12f else 1f).toInt()
    val family = if (arabic) PaperNaskh else PaperSerif
    val style = TextStyle(
        fontFamily = family,
        fontWeight = if (paragraph.heading) FontWeight.SemiBold else FontWeight.Normal,
        fontSize = (size + if (paragraph.heading) 3 else 0).sp,
        lineHeight = (size * 1.5f).sp,
        color = color,
        textAlign = TextAlign.Start,
        textDirection = TextDirection.Content,
    )
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val shown = remember(paragraph.text, selected, highlights) {
        val painted = buildList {
            highlights.forEach { add(it) }
            selected?.let { add(it) }
        }.filter { it.first >= 0 && it.last < paragraph.text.length && it.first <= it.last }
        if (painted.isEmpty()) {
            AnnotatedString(paragraph.text)
        } else {
            buildAnnotatedString {
                append(paragraph.text)
                painted.forEach { range ->
                    addStyle(SpanStyle(background = highlight), range.first, range.last + 1)
                }
            }
        }
    }
    Text(
        text = shown,
        style = style,
        onTextLayout = { layout = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(paragraph.text) {
                detectTapGestures(
                    onTap = { position ->
                        val at = onTapAt
                        if (at != null) layout?.let { at(it.getOffsetForPosition(position)) }
                    },
                    onLongPress = { position ->
                        val at = onWordAt
                        if (at == null) {
                            onLongPress()
                        } else {
                            layout?.let { at(it.getOffsetForPosition(position)) }
                        }
                    },
                )
            }
            .padding(top = if (paragraph.heading) 26.dp else 18.dp),
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun PdfPages(
    file: File,
    page: Int,
    pageCount: Int,
    onPage: (Int) -> Unit,
) {
    val inPreview = LocalInspectionMode.current
    val loader = remember(file) { if (inPreview) null else PdfPageLoader(file) }
    DisposableEffect(loader) { onDispose { loader?.close() } }

    val lastIndex = (pageCount - 1).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = page.coerceIn(0, lastIndex)) { pageCount }
    // A page drawn wider than the screen keeps the whole gesture: a swipe while zoomed moves the
    // picture, not the book. Only a page at its normal size turns.
    var zoomed by remember { mutableStateOf(false) }

    // A page chosen from outside - the page box, a jump, the place he stopped at - moves the book.
    LaunchedEffect(page, pageCount) {
        if (page in 0..lastIndex && pagerState.currentPage != page) pagerState.scrollToPage(page)
    }
    // And a page he turns by hand is where he is now, so it is reported and remembered.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { settled ->
            if (settled != page) onPage(settled)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize().background(PaperTheme.palette.surface),
        beyondBoundsPageCount = 1,
        userScrollEnabled = !zoomed,
    ) { index ->
        PdfPageCanvas(loader = loader, index = index, onZoomChanged = { zoomed = it })
    }
}

/** One page of a PDF, fitted to the space, with pinch to zoom it and a swipe to leave it. */
@Composable
private fun PdfPageCanvas(
    loader: PdfPageLoader?,
    index: Int,
    onZoomChanged: (Boolean) -> Unit,
) {
    val palette = PaperTheme.palette
    var scale by remember(index) { mutableStateOf(1f) }
    var offset by remember(index) { mutableStateOf(Offset.Zero) }
    var bitmap by remember(index) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(index) { mutableStateOf(false) }

    LaunchedEffect(scale) { onZoomChanged(scale > 1.01f) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.toInt()
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }.toInt()

        LaunchedEffect(index, widthPx, heightPx, loader) {
            scale = 1f
            offset = Offset.Zero
            if (loader != null && widthPx > 0 && heightPx > 0) {
                val rendered = loader.render(index, widthPx, heightPx)
                failed = rendered == null
                bitmap = rendered
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(index) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        offset = if (scale <= 1f) Offset.Zero else offset + pan
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val image = bitmap
            if (image != null) {
                // The page keeps its own shape in the space between the bars: fitted, not
                // stretched, and the margin around it is the surface colour.
                androidx.compose.foundation.Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y,
                        ),
                )
            } else {
                // Until the page is drawn, the space it will take: fitted between the bars, with
                // the surface showing around it.
                Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(0.71f)
                            .background(palette.ink.copy(alpha = 0.06f)),
                    )
                }
                Box(
                    Modifier.fillMaxSize().padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (failed) {
                            stringResource(R.string.reader_error_pdf)
                        } else {
                            stringResource(R.string.reader_opening)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted,
                    )
                }
            }
        }
    }
}

/**
 * Opens a PDF once and draws one page at a time. [PdfRenderer] allows one page open at a time
 * and is not safe to use from two threads, so every render goes through one lock, and the page
 * is closed before the next one opens.
 */
private class PdfPageLoader(private val file: File) {

    private val lock = Mutex()
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private var closed = false

    suspend fun render(page: Int, width: Int, height: Int): ImageBitmap? = lock.withLock {
        if (closed) return null
        withContext(Dispatchers.IO) {
            runCatching {
                val open = renderer ?: run {
                    val d = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    descriptor = d
                    PdfRenderer(d).also { renderer = it }
                }
                open.openPage(page).use { p ->
                    // Fit the page's own shape inside the box instead of stretching it.
                    val fit = minOf(
                        width.toFloat() / p.width.toFloat(),
                        height.toFloat() / p.height.toFloat(),
                    )
                    val fitWidth = (p.width * fit).toInt().coerceIn(1, width)
                    val fitHeight = (p.height * fit).toInt().coerceIn(1, height)
                    val bitmap = Bitmap.createBitmap(fitWidth, fitHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    p.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    fun close() {
        closed = true
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        renderer = null
        descriptor = null
    }
}

/** The window that holds a composable, so the reader can lock its orientation. */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
