package com.paperink.feature.collections

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.component.readsRightToLeft
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.BookCover
import com.paperink.core.designsystem.component.rememberCover
import com.paperink.core.designsystem.component.IconBack
import com.paperink.core.designsystem.component.IconCheck
import com.paperink.core.designsystem.component.IconTrash
import com.paperink.core.designsystem.component.PaperButton
import com.paperink.core.designsystem.component.PaperButtonStyle
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.bookCountLabel
import com.paperink.core.designsystem.component.parseHexColor
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.model.Book

@Composable
fun CollectionDetailScreen(
    state: CollectionDetailState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onTogglePicker: () -> Unit,
    onTogglePick: (Long) -> Unit,
    onAddPicks: () -> Unit,
    onToggleSelection: (Long) -> Unit,
    onRemoveSelected: () -> Unit,
    onClearSelection: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onOpenBook: (Long) -> Unit,
) {
    val palette = PaperTheme.palette
    val collection = state.collection

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaperIconButton(onClick = onBack) { IconBack(palette.ink) }
            Spacer(Modifier.weight(1f))
            if (collection != null) {
                Text(
                    text = stringResource(R.string.action_edit),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onEdit)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                PaperIconButton(onClick = onRequestDelete) { IconTrash(palette.inkMuted) }
            }
        }

        if (collection == null) {
            return@Column
        }

        val tint = parseHexColor(collection.colorHex, palette.accent)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(tint))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    text = collection.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = bookCountLabel(collection.bookCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        if (collection.description.isNotBlank()) {
            // His own words, in whatever language he wrote them: the direction follows them.
            val descriptionRtl = readsRightToLeft(collection.description)
            Text(
                text = collection.description,
                style = MaterialTheme.typography.bodyMedium.copy(
                    textDirection = if (descriptionRtl) TextDirection.Rtl else TextDirection.Ltr,
                ),
                color = palette.inkMuted,
                textAlign = if (descriptionRtl) TextAlign.Right else TextAlign.Left,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaperButton(
                text = stringResource(R.string.collections_add_books),
                onClick = onTogglePicker,
                style = PaperButtonStyle.OUTLINE,
            )
        }

        if (state.pickerOpen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceRaised)
                    .padding(14.dp),
            ) {
                if (state.availableBooks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.collections_no_more_books),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted,
                    )
                } else {
                    state.availableBooks.take(8).forEach { book ->
                        val picked = state.picks.contains(book.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onTogglePick(book.id) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(if (picked) palette.accent else palette.background)
                                    .border(1.dp, if (picked) palette.accent else palette.hairline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (picked) IconCheck(palette.background, size = 13.dp)
                            }
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 10.dp).weight(1f),
                            )
                        }
                    }
                    PaperButton(
                        text = stringResource(R.string.action_add),
                        onClick = onAddPicks,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }

        Box(Modifier.weight(1f)) {
            if (state.books.isEmpty()) {
                Text(
                    text = stringResource(R.string.collections_no_books),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                CollectionGrid(
                    books = state.books,
                    selection = state.selection,
                    onOpenBook = onOpenBook,
                    onToggleSelection = onToggleSelection,
                )
            }

            if (state.selection.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                        .background(palette.surfaceRaised)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.library_selected, state.selection.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkMuted,
                        modifier = Modifier.weight(1f),
                    )
                    PaperButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onClearSelection,
                        style = PaperButtonStyle.OUTLINE,
                    )
                    PaperButton(
                        text = stringResource(R.string.action_remove),
                        onClick = onRemoveSelected,
                    )
                }
            }
        }

        if (state.confirmDeleteCollection) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accentWash)
                    .padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.collections_delete_confirm),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 14.dp),
                ) {
                    PaperButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onCancelDelete,
                        style = PaperButtonStyle.OUTLINE,
                        modifier = Modifier.weight(1f),
                    )
                    PaperButton(
                        text = stringResource(R.string.action_delete),
                        onClick = onConfirmDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollectionGrid(
    books: List<Book>,
    selection: Set<Long>,
    onOpenBook: (Long) -> Unit,
    onToggleSelection: (Long) -> Unit,
) {
    val palette = PaperTheme.palette
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 110.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(books, key = { it.id }) { book ->
            val selected = selection.contains(book.id)
            Column(
                Modifier.combinedClickable(
                    onClick = {
                        if (selection.isEmpty()) onOpenBook(book.id) else onToggleSelection(book.id)
                    },
                    onLongClick = { onToggleSelection(book.id) },
                ),
            ) {
                BoxWithConstraints {
                    val coverWidth = maxWidth
                    Box {
                        BookCover(title = book.title, author = book.author, width = coverWidth, cover = rememberCover(book.coverPath))
                        if (selected) {
                            Box(
                                Modifier
                                    .width(coverWidth)
                                    .height(coverWidth * 1.5f)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.background.copy(alpha = 0.55f))
                                    .border(2.dp, palette.accent, RoundedCornerShape(3.dp)),
                            )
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
            }
        }
    }
}
