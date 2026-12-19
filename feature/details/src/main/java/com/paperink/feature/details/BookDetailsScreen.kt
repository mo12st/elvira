package com.paperink.feature.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.BookCover
import com.paperink.core.designsystem.component.rememberCover
import com.paperink.core.designsystem.component.Eyebrow
import com.paperink.core.designsystem.component.IconBack
import com.paperink.core.designsystem.component.IconHeart
import com.paperink.core.designsystem.component.IconPlus
import com.paperink.core.designsystem.component.IconTrash
import com.paperink.core.designsystem.component.PaperButton
import com.paperink.core.designsystem.component.PaperButtonStyle
import com.paperink.core.designsystem.component.PaperChip
import com.paperink.core.designsystem.component.PaperDivider
import com.paperink.core.designsystem.component.readsRightToLeft
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.PaperTextField
import com.paperink.core.designsystem.component.RatingStars
import com.paperink.core.designsystem.component.StatusPill
import com.paperink.core.designsystem.component.formatLabel
import com.paperink.core.designsystem.component.parseHexColor
import com.paperink.core.designsystem.component.rememberFormattedDate
import com.paperink.core.designsystem.component.statusLabel
import com.paperink.core.designsystem.component.statusTone
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.model.Book
import com.paperink.core.model.Collection
import com.paperink.core.model.ReadingStatus

@Composable
fun BookDetailsScreen(
    state: BookDetailsState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onRescan: () -> Unit,
    onRate: (Int?) -> Unit,
    onToggleFavorite: () -> Unit,
    onStatus: (ReadingStatus) -> Unit,
    onStartReview: () -> Unit,
    onReviewDraft: (String) -> Unit,
    onTagsDraft: (String) -> Unit,
    onRatingDraft: (Int?) -> Unit,
    onSaveReview: () -> Unit,
    onCancelReview: () -> Unit,
    onToggleCollectionPicker: () -> Unit,
    onAddToCollection: (Long) -> Unit,
    onRemoveFromCollection: (Long) -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onRead: () -> Unit = {},
) {
    val palette = PaperTheme.palette
    val book = state.book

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
            if (book != null) {
                if (!book.fileUri.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.reader_read),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRead)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Text(
                        text = stringResource(R.string.book_details_refresh),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRescan)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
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

        if (book == null) {
            if (!state.isLoading) {
                Text(
                    text = stringResource(R.string.book_details_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(28.dp),
                )
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 36.dp),
        ) {
            Hero(book = book)

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RatingStars(
                    rating = book.rating,
                    starSize = 24.dp,
                    spacing = 4.dp,
                    onRate = { value -> onRate(if (book.ratingTenths == (value * 10).toInt()) null else (value * 10).toInt()) },
                )
                book.rating?.let { rating ->
                    Text(
                        text = String.format(java.util.Locale.US, "%.1f", rating),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                PaperIconButton(onClick = onToggleFavorite) {
                    IconHeart(if (book.favorite) palette.accent else palette.inkMuted, filled = book.favorite)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReadingStatus.entries.take(3).forEach { status ->
                    PaperChip(
                        label = statusLabel(status),
                        selected = book.status == status,
                        onClick = { onStatus(status) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReadingStatus.entries.drop(3).forEach { status ->
                    PaperChip(
                        label = statusLabel(status),
                        selected = book.status == status,
                        onClick = { onStatus(status) },
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            PaperDivider(Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(20.dp))

            if (state.editingReview) {
                ReviewEditor(
                    state = state,
                    onReviewDraft = onReviewDraft,
                    onTagsDraft = onTagsDraft,
                    onRatingDraft = onRatingDraft,
                    onSave = onSaveReview,
                    onCancel = onCancelReview,
                )
            } else {
                ReviewBlock(book = book, onStartReview = onStartReview)
            }

            if (book.tags.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Eyebrow(stringResource(R.string.book_details_tags), modifier = Modifier.padding(horizontal = 20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    book.tags.take(4).forEach { tag ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.surface.copy(alpha = 0.6f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(tag, style = MaterialTheme.typography.labelMedium, color = palette.ink)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            CollectionsBlock(
                state = state,
                onTogglePicker = onToggleCollectionPicker,
                onAdd = onAddToCollection,
                onRemove = onRemoveFromCollection,
            )

            Spacer(Modifier.height(24.dp))
            PaperDivider(Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(20.dp))

            Eyebrow(stringResource(R.string.book_details_about), modifier = Modifier.padding(horizontal = 20.dp))
            // The description and the review are whatever language they were written in, which is
            // not always the screen's: a direction that follows the words keeps a full stop at the
            // end of the sentence instead of at the start of the line.
            val descriptionText = book.description.ifBlank {
                stringResource(R.string.book_details_no_description)
            }
            val descriptionRtl = readsRightToLeft(descriptionText)
            Text(
                text = descriptionText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = if (descriptionRtl) TextDirection.Rtl else TextDirection.Ltr,
                ),
                color = palette.ink,
                textAlign = if (descriptionRtl) TextAlign.Right else TextAlign.Left,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            // The file said nothing here and a public catalogue answered, so it says so. What
            // the file itself carried is never labelled: it needs no defending.
            if (book.outsideSource == com.paperink.core.data.online.OpenLibrary.SOURCE) {
                Text(
                    text = stringResource(R.string.book_details_from_outside),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                )
            }
            // The catalogue is only ever asked about this one book, and whatever came of it is
            // said here in a line of its own: no spinning row, and no silence that reads as stuck.
            when (val look = state.outside) {
                OutsideLookup.Looking, OutsideLookup.Nothing, OutsideLookup.Offline,
                OutsideLookup.Off, OutsideLookup.Failed,
                -> Text(
                    text = stringResource(
                        when (look) {
                            OutsideLookup.Looking -> R.string.book_details_outside_looking
                            OutsideLookup.Nothing -> R.string.book_details_outside_nothing
                            OutsideLookup.Offline -> R.string.book_details_outside_offline
                            OutsideLookup.Off -> R.string.book_details_outside_off
                            else -> R.string.book_details_outside_failed
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                )
                else -> Unit
            }

            Spacer(Modifier.height(16.dp))
            Eyebrow(stringResource(R.string.book_details_details), modifier = Modifier.padding(horizontal = 20.dp))
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                if (book.publisher.isNotBlank()) {
                    MetaRow(stringResource(R.string.book_details_publisher), book.publisher)
                }
                book.publishedYear?.let { MetaRow(stringResource(R.string.book_details_year), it.toString()) }
                book.pageCount?.let { MetaRow(stringResource(R.string.book_details_pages), it.toString()) }
                if (book.language.isNotBlank()) {
                    // The file carries a code ("en"), which is not something a person reads. The
                    // phone already knows the name of that language in his own language.
                    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                    val languageName = remember(book.language, locale) {
                        runCatching {
                            java.util.Locale.forLanguageTag(book.language).getDisplayLanguage(locale)
                        }.getOrNull()?.takeIf {
                            it.isNotBlank() && !it.equals(book.language, ignoreCase = true)
                        } ?: book.language
                    }
                    MetaRow(stringResource(R.string.book_details_language), languageName)
                }
                formatLabel(book.format)?.let { MetaRow(stringResource(R.string.book_details_format), it) }
                if (book.genre.isNotBlank()) MetaRow(stringResource(R.string.field_genre), book.genre)
                if (book.isbn.isNotBlank()) MetaRow(stringResource(R.string.book_details_isbn), book.isbn)
                if (book.outsideUrl.isNotBlank()) {
                    MetaRow(stringResource(R.string.book_details_outside_source), book.outsideUrl)
                }
                MetaRow(stringResource(R.string.book_details_added), rememberFormattedDate(book.addedAt))
                book.startDate?.let {
                    MetaRow(stringResource(R.string.book_details_started), rememberFormattedDate(it))
                }
                book.finishDate?.let {
                    MetaRow(stringResource(R.string.book_details_finished), rememberFormattedDate(it))
                }
                if (book.rereadCount > 0) {
                    MetaRow(stringResource(R.string.book_details_rereads), book.rereadCount.toString())
                }
            }

            if (state.confirmDelete) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accentWash)
                        .padding(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.book_details_delete_confirm),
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
}

@Composable
private fun Hero(book: Book) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        BookCover(title = book.title, author = book.author, width = 116.dp, cover = rememberCover(book.coverPath))
        Column(Modifier.weight(1f).padding(start = 18.dp, top = 2.dp)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.headlineSmall,
                color = palette.ink,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.author.isNotBlank()) {
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            val pagesLabel = stringResource(R.string.book_details_pages).lowercase()
            val yearLabel = stringResource(R.string.book_details_year)
            val formatText = formatLabel(book.format)
            val meta = buildList {
                book.pageCount?.let { add("$it $pagesLabel") }
                formatText?.let { add(it) }
                book.publishedYear?.let { add("$yearLabel $it") }
            }
            if (meta.isNotEmpty()) {
                Text(
                    text = meta.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ReviewBlock(book: Book, onStartReview: () -> Unit) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.book_details_review),
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    if (book.review.isBlank()) R.string.book_details_write_review else R.string.book_details_edit_review,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onStartReview)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        if (book.review.isBlank()) {
            Text(
                text = stringResource(R.string.book_details_review_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceRaised)
                    .padding(16.dp),
            ) {
                val reviewRtl = readsRightToLeft(book.review)
                Text(
                    text = book.review,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDirection = if (reviewRtl) TextDirection.Rtl else TextDirection.Ltr,
                    ),
                    color = palette.ink,
                    textAlign = if (reviewRtl) TextAlign.Right else TextAlign.Left,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ReviewEditor(
    state: BookDetailsState,
    onReviewDraft: (String) -> Unit,
    onTagsDraft: (String) -> Unit,
    onRatingDraft: (Int?) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(R.string.review_title),
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink,
        )
        Row(
            modifier = Modifier.padding(top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.review_rating_label),
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(end = 12.dp),
            )
            RatingStars(
                rating = state.ratingDraft?.let { it / 10f },
                starSize = 26.dp,
                onRate = { value -> onRatingDraft((value * 10).toInt()) },
            )
        }
        PaperTextField(
            label = stringResource(R.string.field_review),
            value = state.reviewDraft,
            onValueChange = onReviewDraft,
            placeholder = stringResource(R.string.field_review_hint),
            singleLine = false,
            minLines = 4,
        )
        PaperTextField(
            label = stringResource(R.string.review_tags_label),
            value = state.tagsDraft,
            onValueChange = onTagsDraft,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 10.dp),
        ) {
            PaperButton(
                text = stringResource(R.string.review_save),
                onClick = onSave,
                modifier = Modifier.weight(1f),
            )
            PaperButton(
                text = stringResource(R.string.action_cancel),
                onClick = onCancel,
                style = PaperButtonStyle.OUTLINE,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CollectionsBlock(
    state: BookDetailsState,
    onTogglePicker: () -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.book_details_collections),
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            PaperIconButton(onClick = onTogglePicker) { IconPlus(palette.accent, size = 20.dp) }
        }
        if (state.collectionsWithBook.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.collectionsWithBook.take(3).forEach { collection ->
                    CollectionChip(collection = collection, onRemove = { onRemove(collection.id) })
                }
            }
        } else {
            Text(
                text = stringResource(R.string.collections_no_books),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (state.collectionPickerOpen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceRaised)
                    .padding(12.dp),
            ) {
                val available = state.allCollections.filter { c -> state.collectionsWithBook.none { it.id == c.id } }
                if (available.isEmpty()) {
                    Text(
                        text = stringResource(R.string.collections_empty_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted,
                    )
                }
                available.forEach { collection ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onAdd(collection.id) }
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
        }
    }
}

@Composable
private fun CollectionChip(collection: Collection, onRemove: () -> Unit) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(palette.surface.copy(alpha = 0.6f))
            .clickable(onClick = onRemove)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(parseHexColor(collection.colorHex, palette.accent)),
        )
        Text(
            text = collection.name,
            style = MaterialTheme.typography.labelMedium,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
            modifier = Modifier.weight(1.4f),
        )
    }
}
