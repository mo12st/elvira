package com.paperink.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.BookCover
import com.paperink.core.designsystem.component.rememberCover
import com.paperink.core.designsystem.component.Eyebrow
import com.paperink.core.designsystem.component.EmptyState
import com.paperink.core.designsystem.component.IconMoon
import com.paperink.core.designsystem.component.IconSun
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.SectionHeader
import com.paperink.core.designsystem.component.parseHexColor
import com.paperink.core.designsystem.component.rememberFormattedDate
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.model.Book
import com.paperink.core.model.Collection

@Composable
fun HomeScreen(
    state: HomeState,
    isDark: Boolean,
    onOpenBook: (Long) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenCollection: (Long) -> Unit,
    onAddBook: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val palette = PaperTheme.palette
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item { HomeHeader(state, isDark, onToggleTheme) }

        if (state.isEmpty) {
            item {
                EmptyState(
                    eyebrow = stringResource(R.string.brand_eyebrow),
                    title = stringResource(R.string.home_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    primaryLabel = stringResource(R.string.action_add_book),
                    onPrimary = onAddBook,
                )
            }
        } else {
            state.currentlyReading?.let { book ->
                item {
                    CurrentlyReadingCard(book = book, onClick = { onOpenBook(book.id) })
                }
            }

            if (state.recentlyAdded.isNotEmpty()) {
                item { Spacer(Modifier.height(30.dp)) }
                item {
                    SectionHeader(
                        title = stringResource(R.string.home_recently_added),
                        actionLabel = stringResource(R.string.home_view_library),
                        onAction = onOpenLibrary,
                    )
                }
                item { Spacer(Modifier.height(14.dp)) }
                item { BookRow(state.recentlyAdded, onOpenBook) }
            }

            if (state.favorites.isNotEmpty()) {
                item { Spacer(Modifier.height(30.dp)) }
                item { SectionHeader(title = stringResource(R.string.home_favorites)) }
                item { Spacer(Modifier.height(14.dp)) }
                item { BookRow(state.favorites, onOpenBook) }
            }

            if (state.recentlyFinished.isNotEmpty()) {
                item { Spacer(Modifier.height(30.dp)) }
                item { SectionHeader(title = stringResource(R.string.home_recently_finished)) }
                item { Spacer(Modifier.height(14.dp)) }
                item { FinishedRow(state.recentlyFinished, onOpenBook) }
            }

            if (state.collections.isNotEmpty()) {
                item { Spacer(Modifier.height(30.dp)) }
                item { SectionHeader(title = stringResource(R.string.home_collections)) }
                item { Spacer(Modifier.height(14.dp)) }
                item { CollectionRow(state.collections, onOpenCollection) }
            }
        }
    }
}

@Composable
private fun HomeHeader(state: HomeState, isDark: Boolean, onToggleTheme: () -> Unit) {
    val palette = PaperTheme.palette
    val greeting = stringResource(
        when (state.greeting) {
            Greeting.MORNING -> R.string.greeting_morning
            Greeting.AFTERNOON -> R.string.greeting_afternoon
            Greeting.EVENING -> R.string.greeting_evening
            Greeting.NIGHT -> R.string.greeting_night
        },
    )
    val date = rememberFormattedDate(state.todayMillis, "EEEE, d MMMM")
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Eyebrow(stringResource(R.string.brand_eyebrow))
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.ink,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            PaperIconButton(onClick = onToggleTheme, modifier = Modifier.padding(top = 4.dp, end = 4.dp)) {
                if (isDark) IconSun(palette.inkMuted) else IconMoon(palette.inkMuted)
            }
        }
        Text(
            text = date,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun CurrentlyReadingCard(book: Book, onClick: () -> Unit) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceRaised)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(title = book.title, author = book.author, width = 92.dp, cover = rememberCover(book.coverPath))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Eyebrow(stringResource(R.string.home_currently_reading), color = palette.accent)
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleLarge,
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
                modifier = Modifier.padding(top = 4.dp),
            )
            book.startDate?.let { started ->
                Text(
                    text = stringResource(R.string.home_started_on, rememberFormattedDate(started)),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun BookRow(books: List<Book>, onOpenBook: (Long) -> Unit) {
    val palette = PaperTheme.palette
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(books, key = { it.id }) { book ->
            Column(Modifier.width(104.dp).clickable { onOpenBook(book.id) }) {
                BookCover(title = book.title, author = book.author, width = 104.dp, cover = rememberCover(book.coverPath))
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    // Two lines are always reserved, so a short title does not lift its author
                    // above the book beside it.
                    minLines = 2,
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
            }
        }
    }
}

@Composable
private fun FinishedRow(books: List<Book>, onOpenBook: (Long) -> Unit) {
    val palette = PaperTheme.palette
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(books, key = { it.id }) { book ->
            Column(Modifier.width(104.dp).clickable { onOpenBook(book.id) }) {
                BookCover(title = book.title, author = book.author, width = 104.dp, cover = rememberCover(book.coverPath))
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    // Two lines are always reserved, so a short title does not lift its author
                    // above the book beside it.
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                book.finishDate?.let { finished ->
                    Text(
                        text = stringResource(R.string.home_finished_on, rememberFormattedDate(finished)),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionRow(collections: List<Collection>, onOpenCollection: (Long) -> Unit) {
    val palette = PaperTheme.palette
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(collections, key = { it.id }) { collection ->
            val tint = parseHexColor(collection.colorHex, palette.accent)
            Column(
                modifier = Modifier
                    .width(156.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceRaised)
                    .clickable { onOpenCollection(collection.id) }
                    .padding(14.dp),
            ) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(tint))
                Text(
                    text = collection.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    text = collection.bookCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

