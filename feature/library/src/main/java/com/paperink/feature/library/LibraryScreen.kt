package com.paperink.feature.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.BookCover
import com.paperink.core.designsystem.component.rememberCover
import com.paperink.core.designsystem.component.Eyebrow
import com.paperink.core.designsystem.component.EmptyState
import com.paperink.core.designsystem.component.IconCheck
import com.paperink.core.designsystem.component.IconChevronDown
import com.paperink.core.designsystem.component.IconClose
import com.paperink.core.designsystem.component.IconGrid
import com.paperink.core.designsystem.component.IconList
import com.paperink.core.designsystem.component.IconPlus
import com.paperink.core.designsystem.component.IconSearch
import com.paperink.core.designsystem.component.IconShelf
import com.paperink.core.designsystem.component.IconTrash
import com.paperink.core.designsystem.component.PaperButton
import com.paperink.core.designsystem.component.PaperButtonStyle
import com.paperink.core.designsystem.component.PaperChip
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.StatusPill
import com.paperink.core.designsystem.component.bookCountLabel
import com.paperink.core.designsystem.component.parseHexColor
import com.paperink.core.designsystem.component.statusLabel
import com.paperink.core.designsystem.component.statusTone
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.model.Book
import com.paperink.core.model.readingFraction
import com.paperink.core.model.ReadingStatus

@Composable
fun LibraryScreen(
    state: LibraryState,
    onOpenBook: (Long) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onClearSelection: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onFilter: (ReadingStatus?, LibraryScope) -> Unit,
    onSort: (LibrarySort) -> Unit,
    onView: (LibraryView) -> Unit,
    onOpenMenu: (LibraryMenu) -> Unit,
    onOpenPanel: (LibraryPanel) -> Unit,
    onApplyStatus: (ReadingStatus) -> Unit,
    onAddToCollection: (Long) -> Unit,
    onDelete: () -> Unit,
    onAddBook: () -> Unit,
    onImport: () -> Unit,
    onDismissMessage: () -> Unit,
    onRescanMissing: () -> Unit,
    onChooseFolder: () -> Unit,
    onScanFolder: () -> Unit,
    onScanPhone: () -> Unit = {},
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxSize().background(palette.background)) {
        LibraryHeader(
            state = state,
            onToggleSearch = onToggleSearch,
            onOpenMenu = onOpenMenu,
            onClearSelection = onClearSelection,
            onAddBook = onAddBook,
        )

        // Sort and view always say what they are set to, instead of only appearing when their
        // menu is open. Tapping the row opens the same choices as before.
        if (state.books.isNotEmpty() && !state.searchOpen && state.selection.isEmpty() && state.menu == LibraryMenu.NONE) {
            LibraryControls(
                sort = state.sort,
                view = state.view,
                onSort = { onOpenMenu(LibraryMenu.SORT) },
                onView = { onOpenMenu(LibraryMenu.VIEW) },
            )
        }

        if (state.menu == LibraryMenu.SORT) {
            SortRow(current = state.sort, onSort = onSort)
        }
        if (state.menu == LibraryMenu.VIEW) {
            ViewRow(current = state.view, onView = onView)
        }

        if (state.searchOpen) {
            SearchField(query = state.query, onQueryChange = onQueryChange)
        }

        FilterRow(
            current = state.filter,
            scope = state.scope,
            scanCount = state.scanCount,
            junkCount = state.junkCount,
            onFilter = onFilter,
        )

        ScanRow(
            folder = state.folder,
            scanning = state.scanning,
            found = state.scanFound,
            onChoose = onChooseFolder,
            onScan = onScanFolder,
        )

        state.importProgress?.let { progress -> ImportProgressRow(progress) }

        if (state.missingMetadata > 0) {
            RefreshRow(count = state.missingMetadata, onRescan = onRescanMissing)
        }

        Box(Modifier.weight(1f)) {
            when {
                state.hasNoBooksAtAll -> EmptyState(
                    eyebrow = stringResource(R.string.brand_eyebrow),
                    title = stringResource(R.string.library_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    primaryLabel = stringResource(R.string.action_add_book),
                    onPrimary = onAddBook,
                    secondaryLabel = stringResource(R.string.action_import),
                    onSecondary = onImport,
                )

                state.books.isEmpty() -> EmptyState(
                    eyebrow = stringResource(R.string.library_title),
                    title = stringResource(R.string.library_no_results_title),
                    body = stringResource(R.string.library_no_results_body),
                )

                state.view == LibraryView.GRID -> BookGrid(
                    books = state.books,
                    selection = state.selection,
                    onOpenBook = onOpenBook,
                    onToggleSelection = onToggleSelection,
                )

                state.view == LibraryView.LIST -> BookList(
                    books = state.books,
                    selection = state.selection,
                    onOpenBook = onOpenBook,
                    onToggleSelection = onToggleSelection,
                )

                else -> BookShelves(
                    books = state.books,
                    selection = state.selection,
                    onOpenBook = onOpenBook,
                    onToggleSelection = onToggleSelection,
                )
            }

            if (state.isSelecting) {
                SelectionBar(
                    state = state,
                    onOpenPanel = onOpenPanel,
                    onApplyStatus = onApplyStatus,
                    onAddToCollection = onAddToCollection,
                    onDelete = onDelete,
                    onClearSelection = onClearSelection,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            state.scanMessage?.let { message ->
                ScanBanner(
                    message = message,
                    onDismiss = onDismissMessage,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            state.importMessage?.let { message ->
                ImportBanner(
                    message = message,
                    onDismiss = onDismissMessage,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    state: LibraryState,
    onToggleSearch: () -> Unit,
    onOpenMenu: (LibraryMenu) -> Unit,
    onClearSelection: () -> Unit,
    onAddBook: () -> Unit,
) {
    val palette = PaperTheme.palette
    if (state.isSelecting) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaperIconButton(onClick = onClearSelection) { IconClose(palette.ink) }
            Text(
                text = stringResource(R.string.library_selected, state.selection.size),
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
        }
        return
    }

    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.ink,
                )
                Text(
                    // With a filter or a search on, the number has to be the number of books
                    // actually on screen, or it contradicts the list under it.
                    text = bookCountLabel(
                        if (state.filter != null || state.query.isNotBlank()) {
                            state.books.size
                        } else {
                            state.totalCount
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            PaperIconButton(onClick = onToggleSearch) { IconSearch(palette.inkMuted) }
            PaperIconButton(onClick = { onOpenMenu(LibraryMenu.SORT) }) {
                IconChevronDown(if (state.menu == LibraryMenu.SORT) palette.accent else palette.inkMuted)
            }
            PaperIconButton(onClick = { onOpenMenu(LibraryMenu.VIEW) }) {
                when (state.view) {
                    LibraryView.GRID -> IconGrid(palette.inkMuted)
                    LibraryView.LIST -> IconList(palette.inkMuted)
                    LibraryView.SHELF -> IconShelf(palette.inkMuted)
                }
            }
            PaperIconButton(onClick = onAddBook) { IconPlus(palette.accent) }
        }
    }
}

/**
 * The row that finds the books already on the phone. Before a folder is granted it asks for
 * one; afterwards it names the folder and offers another look, so a person picks a folder
 * once and never picks a file again.
 */
@Composable
private fun ScanRow(
    folder: BookFolder?,
    scanning: Boolean,
    found: Int,
    onChoose: () -> Unit,
    onScan: () -> Unit,
    onScanPhone: () -> Unit = {},
) {
    val palette = PaperTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = if (folder == null) {
                stringResource(R.string.library_scan_prompt)
            } else {
                stringResource(R.string.library_scan_folder, folder.name)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                folder == null -> stringResource(R.string.library_scan_prompt_body_auto)
                scanning -> stringResource(R.string.library_scan_looking, folder.name, found)
                else -> stringResource(R.string.library_scan_body_saved)
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            modifier = Modifier.padding(top = 2.dp),
        )
        // The actions sit on their own line: a wrapped second line used to run under them.
        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                folder == null -> {
                    Text(
                        text = stringResource(R.string.library_scan_phone),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        modifier = Modifier.clickable(onClick = onScanPhone),
                    )
                    Text(
                        text = stringResource(R.string.library_scan_choose),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(start = 16.dp).clickable(onClick = onChoose),
                    )
                }

                scanning -> Unit

                else -> {
                    Text(
                        text = stringResource(R.string.library_scan_again),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        modifier = Modifier.clickable(onClick = onScan),
                    )
                    Text(
                        text = stringResource(R.string.library_scan_change),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(start = 16.dp).clickable(onClick = onChoose),
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportProgressRow(progress: ImportProgress) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 1.5.dp,
            color = palette.accent,
        )
        Text(
            text = stringResource(
                R.string.library_import_progress,
                progress.fileName,
                progress.index,
                progress.total,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun RefreshRow(count: Int, onRescan: () -> Unit) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onRescan)
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.library_refresh_details, count),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.library_refresh_action),
            style = MaterialTheme.typography.labelLarge,
            color = palette.accent,
        )
    }
}

@Composable
private fun SortRow(current: LibrarySort, onSort: (LibrarySort) -> Unit) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibrarySort.entries.toList()) { sort ->
                PaperChip(
                    label = stringResource(
                        when (sort) {
                            LibrarySort.RECENT -> R.string.library_sort_recent
                            LibrarySort.TITLE -> R.string.library_sort_title
                            LibrarySort.AUTHOR -> R.string.library_sort_author
                            LibrarySort.RATING -> R.string.library_sort_rating
                            LibrarySort.YEAR -> R.string.library_sort_year
                        },
                    ),
                    selected = sort == current,
                    onClick = { onSort(sort) },
                )
            }
        }
        Spacer(Modifier.height(6.dp).fillMaxWidth().background(palette.hairline))
    }
}

@Composable
private fun ViewRow(current: LibraryView, onView: (LibraryView) -> Unit) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryView.entries.toList()) { view ->
                PaperChip(
                    label = stringResource(
                        when (view) {
                            LibraryView.GRID -> R.string.library_view_grid
                            LibraryView.LIST -> R.string.library_view_list
                            LibraryView.SHELF -> R.string.library_view_shelf
                        },
                    ),
                    selected = view == current,
                    onClick = { onView(view) },
                )
            }
        }
        Spacer(Modifier.height(6.dp).fillMaxWidth().background(palette.hairline))
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconSearch(palette.inkMuted)
        Box(Modifier.weight(1f).padding(start = 10.dp)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.library_search_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted.copy(alpha = 0.7f),
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.ink),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
}

@Composable
private fun FilterRow(
    current: ReadingStatus?,
    scope: LibraryScope,
    scanCount: Int,
    junkCount: Int,
    onFilter: (ReadingStatus?, LibraryScope) -> Unit,
) {
    val palette = PaperTheme.palette
    Box {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            PaperChip(
                label = stringResource(R.string.library_filter_all),
                selected = scope == LibraryScope.READABLE && current == null,
                onClick = { onFilter(null, LibraryScope.READABLE) },
            )
        }
        items(ReadingStatus.entries.toList()) { status ->
            PaperChip(
                label = statusLabel(status),
                selected = scope == LibraryScope.READABLE && current == status,
                onClick = { onFilter(status, LibraryScope.READABLE) },
            )
        }
        // A scan is a book with a cost, so it sits on the shelf like any other and this chip is
        // how he takes it out of the way when he wants the plain text ones alone.
        if (scanCount > 0) {
            item {
                PaperChip(
                    label = stringResource(R.string.library_filter_scans, scanCount),
                    selected = scope == LibraryScope.SCANS,
                    onClick = { onFilter(null, LibraryScope.SCANS) },
                )
            }
        }
        // Files that cannot be read at all are recorded, not deleted, and this chip is the only
        // way to them. It appears only when there is something to see.
        if (junkCount > 0) {
            item {
                PaperChip(
                    label = stringResource(R.string.library_filter_junk, junkCount),
                    selected = scope == LibraryScope.JUNK,
                    onClick = { onFilter(null, LibraryScope.JUNK) },
                )
            }
        }
    }
    // The row scrolls; this edge fade says so instead of cutting a pill in half. The gradient
    // has to run the other way in Arabic, or it fades inwards and leaves the cut pill showing at
    // the very edge, which is exactly what it looked like on his phone.
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
        androidx.compose.ui.unit.LayoutDirection.Rtl
    Box(
        Modifier
            .align(Alignment.CenterEnd)
            .width(52.dp)
            .height(44.dp)
            .background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(
                    if (rtl) {
                        listOf(palette.background, palette.background.copy(alpha = 0f))
                    } else {
                        listOf(palette.background.copy(alpha = 0f), palette.background)
                    },
                ),
            ),
    )
    }
}

/** The shelf's two controls, as rows that carry their own current value. */
@Composable
private fun LibraryControls(
    sort: LibrarySort,
    view: LibraryView,
    onSort: () -> Unit,
    onView: () -> Unit,
) {
    val palette = PaperTheme.palette
    val tone = palette.ink.copy(alpha = 0.05f).compositeOver(palette.surface)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp)
            .background(tone, RoundedCornerShape(18.dp))
            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
            .padding(vertical = 4.dp),
    ) {
        LibraryControlRow(
            glyph = { IconList(palette.ink) },
            title = stringResource(R.string.library_sort),
            value = stringResource(
                when (sort) {
                    LibrarySort.RECENT -> R.string.library_sort_recent
                    LibrarySort.TITLE -> R.string.library_sort_title
                    LibrarySort.AUTHOR -> R.string.library_sort_author
                    LibrarySort.RATING -> R.string.library_sort_rating
                    LibrarySort.YEAR -> R.string.library_sort_year
                },
            ),
            onClick = onSort,
        )
        LibraryControlRow(
            glyph = { IconGrid(palette.ink) },
            title = stringResource(R.string.library_view),
            value = stringResource(
                when (view) {
                    LibraryView.GRID -> R.string.library_view_grid
                    LibraryView.LIST -> R.string.library_view_list
                    LibraryView.SHELF -> R.string.library_view_shelf
                },
            ),
            onClick = onView,
        )
    }
}

@Composable
private fun LibraryControlRow(
    glyph: @Composable () -> Unit,
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    val palette = PaperTheme.palette
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
        androidx.compose.ui.unit.LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        glyph()
        // The value is its own column, aligned to the label above it, so the pair reads as one.
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 4.dp), horizontalAlignment = Alignment.Start) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = palette.ink)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Box(
            Modifier
                .padding(start = 8.dp, end = 8.dp)
                .rotate(if (rtl) 90f else -90f),
        ) {
            IconChevronDown(tint = palette.inkMuted, size = 14.dp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookGrid(
    books: List<Book>,
    selection: Set<Long>,
    onOpenBook: (Long) -> Unit,
    onToggleSelection: (Long) -> Unit,
) {
    val palette = PaperTheme.palette
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(books, key = { it.id }) { book ->
            val selected = selection.contains(book.id)
            Column(
                modifier = Modifier
                    .combinedClickable(
                        onClick = {
                            if (selection.isEmpty()) onOpenBook(book.id) else onToggleSelection(book.id)
                        },
                        onLongClick = { onToggleSelection(book.id) },
                    ),
            ) {
                BoxWithConstraints {
                    val coverWidth = maxWidth
                    Box {
                        BookCover(
                            title = book.title,
                            author = book.author,
                            width = coverWidth,
                            cover = rememberCover(book.coverPath),
                        )
                        if (selected) {
                            Box(
                                Modifier
                                    .width(coverWidth)
                                    .height(coverWidth * 1.5f)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.background.copy(alpha = 0.55f))
                                    .border(2.dp, palette.accent, RoundedCornerShape(3.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.size(26.dp).clip(CircleShape).background(palette.accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    IconCheck(palette.background, size = 16.dp)
                                }
                            }
                        }
                        if (book.bookClass == com.paperink.core.model.BookClass.SCAN) {
                            ScanBadge(
                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                            )
                        }
                        if (book.status == ReadingStatus.FINISHED) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(palette.background.copy(alpha = 0.9f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                IconCheck(palette.ink, size = 11.dp)
                            }
                        }
                    }
                }
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                ReadingProgress(book.readingFraction)
            }
        }
    }
}

/**
 * The mark on a scanned book: its pages are pictures of text, so the reader has to OCR it, and
 * that cost is shown on the shelf instead of being discovered when he opens it.
 */
@Composable
private fun ScanBadge(modifier: Modifier = Modifier) {
    val palette = PaperTheme.palette
    Text(
        text = stringResource(R.string.library_scan_badge),
        style = MaterialTheme.typography.labelSmall,
        color = palette.inkMuted,
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(palette.background.copy(alpha = 0.92f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/** The card's progress bar: how far into the book he is, when the book can say. */
@Composable
private fun ReadingProgress(fraction: Float?) {
    if (fraction == null) return
    val palette = PaperTheme.palette
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(palette.hairline),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.accent),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookList(
    books: List<Book>,
    selection: Set<Long>,
    onOpenBook: (Long) -> Unit,
    onToggleSelection: (Long) -> Unit,
) {
    val palette = PaperTheme.palette
    LazyColumn(
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        items(books, key = { it.id }) { book ->
            val selected = selection.contains(book.id)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (selected) palette.accentWash else palette.background)
                    .combinedClickable(
                        onClick = {
                            if (selection.isEmpty()) onOpenBook(book.id) else onToggleSelection(book.id)
                        },
                        onLongClick = { onToggleSelection(book.id) },
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BookCover(title = book.title, author = book.author, width = 44.dp, cover = rememberCover(book.coverPath))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (book.bookClass == com.paperink.core.model.BookClass.SCAN) {
                            ScanBadge(modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    if (book.author.isNotBlank()) {
                        Text(
                            text = book.author,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    ReadingProgress(book.readingFraction)
                }
                StatusPill(label = statusLabel(book.status), tone = statusTone(book.status))
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookShelves(
    books: List<Book>,
    selection: Set<Long>,
    onOpenBook: (Long) -> Unit,
    onToggleSelection: (Long) -> Unit,
) {
    val palette = PaperTheme.palette
    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
        items(books.chunked(3)) { row ->
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    row.forEach { book ->
                        val selected = selection.contains(book.id)
                        BoxWithConstraints(Modifier.weight(1f)) {
                            val coverWidth = maxWidth
                            Column(
                                Modifier.combinedClickable(
                                    onClick = {
                                        if (selection.isEmpty()) onOpenBook(book.id) else onToggleSelection(book.id)
                                    },
                                    onLongClick = { onToggleSelection(book.id) },
                                ),
                            ) {
                                BookCover(
                                    title = book.title,
                                    author = book.author,
                                    width = coverWidth,
                                    modifier = if (selected) Modifier.border(2.dp, palette.accent, RoundedCornerShape(3.dp)) else Modifier,
                                    cover = rememberCover(book.coverPath),
                                )
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                // the shelf itself
                Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(3.dp).background(palette.surface))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    row.forEach { book ->
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun SelectionBar(
    state: LibraryState,
    onOpenPanel: (LibraryPanel) -> Unit,
    onApplyStatus: (ReadingStatus) -> Unit,
    onAddToCollection: (Long) -> Unit,
    onDelete: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PaperTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(palette.surfaceRaised)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        when (state.panel) {
            LibraryPanel.STATUS -> {
                Text(
                    text = stringResource(R.string.action_set_status),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                ReadingStatus.entries.forEach { status ->
                    Text(
                        text = statusLabel(status),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onApplyStatus(status) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                    )
                }
            }

            LibraryPanel.COLLECTION -> {
                Text(
                    text = stringResource(R.string.library_pick_collection),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                if (state.collections.isEmpty()) {
                    Text(
                        text = stringResource(R.string.collections_empty_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                state.collections.forEach { collection ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onAddToCollection(collection.id) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(parseHexColor(collection.colorHex, palette.accent)),
                        )
                        Text(
                            text = collection.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                }
            }

            LibraryPanel.DELETE -> {
                Text(
                    text = stringResource(R.string.library_delete_confirm, state.selection.size),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.ink,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaperButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onClearSelection,
                        style = PaperButtonStyle.OUTLINE,
                        modifier = Modifier.weight(1f),
                    )
                    PaperButton(
                        text = stringResource(R.string.action_delete),
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            LibraryPanel.NONE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.library_selected, state.selection.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkMuted,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BarAction(
                        label = stringResource(R.string.action_set_status),
                        onClick = { onOpenPanel(LibraryPanel.STATUS) },
                        modifier = Modifier.weight(1f),
                    )
                    BarAction(
                        label = stringResource(R.string.action_add_to_collection),
                        onClick = { onOpenPanel(LibraryPanel.COLLECTION) },
                        modifier = Modifier.weight(1f),
                    )
                    BarAction(
                        label = stringResource(R.string.action_delete),
                        onClick = { onOpenPanel(LibraryPanel.DELETE) },
                        modifier = Modifier.weight(1f),
                        icon = { IconTrash(palette.ink, size = 18.dp) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BarAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
) {
    val palette = PaperTheme.palette
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The report of one folder scan. It names the folder and gives the numbers, because "nothing
 * found" on its own cannot tell a person whether the app is broken or the folder is wrong.
 */
@Composable
private fun ScanBanner(message: ScanMessage, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val palette = PaperTheme.palette
    val parts = buildList {
        if (message.nothingCouldBeRead) {
            add(
                if (message.fromPhone) {
                    stringResource(R.string.scan_report_phone_unreadable)
                } else {
                    stringResource(R.string.scan_report_unreadable, message.folder)
                },
            )
        } else {
            add(
                if (message.fromPhone) {
                    stringResource(R.string.scan_report_read_phone, message.seen, message.found)
                } else {
                    stringResource(R.string.scan_report_read, message.folder, message.seen, message.found)
                },
            )
            add(stringResource(R.string.scan_report_added, message.added))
            if (message.duplicates > 0) add(stringResource(R.string.scan_report_duplicate, message.duplicates))
            if (message.skipped > 0) add(stringResource(R.string.scan_report_skipped, message.skipped))
            if (message.unreadableFolders > 0) {
                add(stringResource(R.string.scan_report_partly_unreadable, message.unreadableFolders))
            }
            if (message.tooDeepFolders > 0) {
                add(stringResource(R.string.scan_report_too_deep, message.tooDeepFolders))
            }
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.ink)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.background,
        )
        if (message.skippedNames.isNotEmpty()) {
            Text(
                text = stringResource(R.string.scan_report_skipped_names, message.skippedNames.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
                color = palette.background.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Eyebrow(
            stringResource(R.string.action_close),
            color = palette.background.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun ImportBanner(message: ImportMessage, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val palette = PaperTheme.palette
    val text = when (message.kind) {
        ImportMessage.Kind.NOTHING_FOUND -> stringResource(R.string.library_scan_nothing)
        ImportMessage.Kind.FOLDER_UNREADABLE -> stringResource(R.string.library_scan_unreadable)
        ImportMessage.Kind.IMPORTED -> buildString {
            append(stringResource(R.string.library_import_done, message.added))
            if (message.duplicates > 0) {
                append(" · ")
                append(stringResource(R.string.library_import_duplicate, message.duplicates))
            }
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.ink)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.background,
            modifier = Modifier.weight(1f),
        )
        Eyebrow(stringResource(R.string.action_close), color = palette.background.copy(alpha = 0.7f))
    }
}
