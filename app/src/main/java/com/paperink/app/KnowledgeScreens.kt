package com.paperink.app

import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.paperink.core.data.online.Definition
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.Eyebrow
import com.paperink.core.designsystem.component.IconBack
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.rememberFormattedDate
import com.paperink.core.designsystem.theme.PaperTheme

/** One word he kept, as the list needs it. */
data class VocabularyItem(
    val id: Long,
    val bookId: Long?,
    val term: String,
    val translation: String,
    val bookTitle: String,
    val position: Int,
    val positionKind: String,
    val lookups: Int,
)

/** One note he wrote, as the list needs it. */
data class NoteItem(
    val id: Long,
    val bookId: Long?,
    val bookTitle: String,
    val text: String,
    val position: Int,
    val positionKind: String,
    val createdAt: Long,
    /** The passage it was written on, when it was written on one. */
    val quoteId: Long? = null,
)

/**
 * What the lookup field on the vocabulary screen is doing right now.
 *
 * It is handed to the screen rather than kept inside it, so the network call and the record it
 * leaves behind stay in one place and the screen stays something that can be rendered in a test.
 */
data class VocabularyLookup(
    val word: String = "",
    val busy: Boolean = false,
    val lookedUp: String? = null,
    val refused: Boolean = false,
    val senses: List<Definition> = emptyList(),
)

/**
 * True when [text] reads right to left: its first strong letter is Arabic or Hebrew.
 *
 * A note is written in whatever language he writes it in, so the list cannot decide the
 * direction for it. With no strong letter at all, it follows the app, which is right to left.
 */
internal fun readsRightToLeft(text: String): Boolean {
    for (c in text) {
        when {
            c in '\u0590'..'\u08FF' -> return true
            c in 'a'..'z' || c in 'A'..'Z' -> return false
        }
    }
    return true
}

/** One passage he kept, as the list needs it. */
data class QuoteItem(
    val id: Long,
    val bookId: Long,
    val bookTitle: String,
    val bookAuthor: String,
    val text: String,
    val note: String,
    val position: Int,
    val positionKind: String,
)

/**
 * The words that grew out of his reading.
 *
 * Every row is one word he stopped at, with what it meant, where he met it and how many times he
 * has come back to it. Tapping a row opens the book at that place; nothing here is invented and
 * nothing here was added by anything but a lookup he made.
 */
@Composable
fun VocabularyScreen(
    words: List<VocabularyItem>,
    lookup: VocabularyLookup,
    onWordChange: (String) -> Unit,
    onLookup: () -> Unit,
    onOpen: (VocabularyItem) -> Unit,
    onDelete: (VocabularyItem) -> Unit,
    onBack: () -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxSize().background(palette.background)) {
        KnowledgeHeader(title = stringResource(R.string.vocabulary_title), onBack = onBack)
        LookupField(lookup = lookup, onWordChange = onWordChange, onLookup = onLookup)
        if (words.isEmpty()) {
            Text(
                text = stringResource(R.string.vocabulary_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                items(words, key = { it.id }) { word ->
                    WordRow(word = word, onOpen = { onOpen(word) }, onDelete = { onDelete(word) })
                }
            }
        }
    }
}

/**
 * The one place a word can be looked up without a book open.
 *
 * It sends the word and nothing else, and it cannot send more than one: the field hands whatever
 * is in it to `LookupRules.singleWord`, which refuses anything with a space in it before a request
 * exists. The refusal is said on screen rather than swallowed, so a passage pasted here is
 * answered with a sentence instead of silence.
 */
@Composable
private fun LookupField(
    lookup: VocabularyLookup,
    onWordChange: (String) -> Unit,
    onLookup: () -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = lookup.word,
                onValueChange = onWordChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                placeholder = {
                    Text(
                        text = stringResource(R.string.vocabulary_lookup_hint),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onLookup() }),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.vocabulary_lookup_action),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                modifier = Modifier
                    .clickable(enabled = !lookup.busy) { onLookup() }
                    .padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
            )
        }
        when {
            lookup.refused -> Muted(stringResource(R.string.vocabulary_lookup_refused), palette.inkMuted)
            lookup.busy -> Muted(stringResource(R.string.vocabulary_lookup_busy), palette.inkMuted)
            lookup.lookedUp != null && lookup.senses.isEmpty() ->
                Muted(stringResource(R.string.vocabulary_lookup_empty), palette.inkMuted)
        }
        if (!lookup.busy && lookup.senses.isNotEmpty()) {
            val term = lookup.lookedUp.orEmpty()
            Text(
                text = term,
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
                modifier = Modifier.padding(top = 10.dp),
            )
            lookup.senses.take(4).forEach { sense ->
                if (sense.partOfSpeech.isNotBlank()) {
                    Text(
                        text = sense.partOfSpeech,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Text(
                    text = sense.meaning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Muted(stringResource(R.string.vocabulary_lookup_kept), palette.inkMuted)
        }
    }
}

@Composable
private fun Muted(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun WordRow(word: VocabularyItem, onOpen: () -> Unit, onDelete: () -> Unit) {
    val palette = PaperTheme.palette
    val tone = palette.ink.copy(alpha = 0.05f).compositeOver(palette.surface)
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).background(tone)
            .clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = word.term,
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.knowledge_delete),
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted,
                modifier = Modifier.clickable(onClick = onDelete),
            )
        }
        if (word.translation.isNotBlank()) {
            Text(
                text = word.translation,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        val place = placeLine(word.bookTitle, word.position, word.positionKind)
        if (place.isNotBlank()) {
            Text(
                text = place,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (word.lookups > 1) {
            Text(
                text = stringResource(R.string.vocabulary_lookups, word.lookups),
                style = MaterialTheme.typography.bodySmall,
                color = palette.accent,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/**
 * The passages he kept, word for word, each with the book and the place it came from.
 *
 * A quote can be copied to the phone's clipboard, given a note of his own, opened at its page, or
 * removed. The note is his; the quote is the book's.
 */
@Composable
fun QuotesScreen(
    quotes: List<QuoteItem>,
    onOpen: (QuoteItem) -> Unit,
    onNote: (QuoteItem, String) -> Unit,
    onDelete: (QuoteItem) -> Unit,
    onBack: () -> Unit,
) {
    val palette = PaperTheme.palette
    val clipboard = LocalClipboardManager.current
    var editing by remember { mutableStateOf<QuoteItem?>(null) }
    var draft by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(palette.background)) {
        KnowledgeHeader(title = stringResource(R.string.quotes_title), onBack = onBack)
        if (quotes.isEmpty()) {
            Text(
                text = stringResource(R.string.quotes_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                items(quotes, key = { it.id }) { quote ->
                    val tone = palette.ink.copy(alpha = 0.05f).compositeOver(palette.surface)
                    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).background(tone)
                        .padding(horizontal = 16.dp, vertical = 14.dp)) {
                        // A kept passage is usually the book's own language, which is not
                        // always the list's: its direction follows its first strong letter.
                        val quoteRtl = readsRightToLeft(quote.text)
                        Text(
                            text = quote.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDirection = if (quoteRtl) TextDirection.Rtl else TextDirection.Ltr,
                            ),
                            color = palette.ink,
                            textAlign = if (quoteRtl) TextAlign.Right else TextAlign.Left,
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(quote) },
                        )
                        if (quote.note.isNotBlank()) {
                            val noteRtlHere = readsRightToLeft(quote.note)
                            Text(
                                text = quote.note,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = if (noteRtlHere) TextDirection.Rtl else TextDirection.Ltr,
                                ),
                                color = palette.accent,
                                textAlign = if (noteRtlHere) TextAlign.Right else TextAlign.Left,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }
                        Text(
                            text = placeLine(quote.bookTitle, quote.position, quote.positionKind),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Row(Modifier.padding(top = 10.dp)) {
                            Text(
                                text = stringResource(R.string.quote_copy),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accent,
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString(quote.text))
                                }.padding(end = 20.dp),
                            )
                            Text(
                                text = stringResource(R.string.quote_note),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accent,
                                modifier = Modifier.clickable {
                                    editing = quote
                                    draft = quote.note
                                }.padding(end = 20.dp),
                            )
                            Text(
                                text = stringResource(R.string.knowledge_delete),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.inkMuted,
                                modifier = Modifier.clickable { onDelete(quote) },
                            )
                        }
                    }
                }
            }
        }
    }

    val target = editing
    if (target != null) {
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(R.string.quote_note_title), color = palette.ink) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 2,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onNote(target, draft)
                    editing = null
                }) { Text(stringResource(R.string.quote_note_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) {
                    Text(stringResource(R.string.reader_translate_close))
                }
            },
        )
    }
}


/**
 * The notes he wrote, in his own words.
 *
 * A note is not a quote: nothing was selected to make it and nothing of the book's is copied into
 * it. Each one keeps the book and the place he was reading, so the row opens the book there.
 */
@Composable
fun NotesScreen(
    notes: List<NoteItem>,
    onOpen: (NoteItem) -> Unit,
    onEdit: (NoteItem, String) -> Unit,
    onDelete: (NoteItem) -> Unit,
    onBack: () -> Unit,
) {
    val palette = PaperTheme.palette
    var editing by remember { mutableStateOf<NoteItem?>(null) }
    var draft by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(palette.background)) {
        KnowledgeHeader(title = stringResource(R.string.notes_title), onBack = onBack)
        if (notes.isEmpty()) {
            Text(
                text = stringResource(R.string.notes_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                items(notes, key = { it.id }) { note ->
                    val tone = palette.ink.copy(alpha = 0.05f).compositeOver(palette.surface)
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).background(tone)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        // The row runs right to left with the rest of the list, but the note's
                        // own words decide their direction: an English note reads left to right
                        // and ends its full stop on the right end, even inside an Arabic list.
                        val noteRtl = readsRightToLeft(note.text)
                        Text(
                            text = note.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDirection = if (noteRtl) TextDirection.Rtl else TextDirection.Ltr,
                            ),
                            color = palette.ink,
                            textAlign = if (noteRtl) TextAlign.Right else TextAlign.Left,
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(note) },
                        )
                        if (note.bookTitle.isNotBlank()) {
                            Text(
                                text = placeLine(note.bookTitle, note.position, note.positionKind),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        } else {
                            // A note with no book behind it says so, rather than leaving a gap
                            // where the others name a book and a page.
                            Text(
                                text = stringResource(R.string.notes_no_book),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        if (note.quoteId != null) {
                            Text(
                                text = stringResource(R.string.notes_on_quote),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Row(Modifier.padding(top = 10.dp)) {
                            Text(
                                text = stringResource(R.string.note_edit),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accent,
                                modifier = Modifier.clickable {
                                    editing = note
                                    draft = note.text
                                }.padding(end = 20.dp),
                            )
                            Text(
                                text = stringResource(R.string.knowledge_delete),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.inkMuted,
                                modifier = Modifier.clickable { onDelete(note) },
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = rememberFormattedDate(note.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    val target = editing
    if (target != null) {
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(R.string.note_edit), color = palette.ink) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEdit(target, draft)
                    editing = null
                }) { Text(stringResource(R.string.quote_note_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) {
                    Text(stringResource(R.string.reader_translate_close))
                }
            },
        )
    }
}

@Composable
private fun KnowledgeHeader(title: String, onBack: () -> Unit) {
    val palette = PaperTheme.palette
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaperIconButton(onClick = onBack) { IconBack(palette.ink, 22.dp) }
        Column(Modifier.padding(start = 4.dp)) {
            Eyebrow(stringResource(R.string.knowledge_eyebrow))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = palette.ink,
            )
        }
    }
}

/** Where a word or a quote came from, in one line, or empty when it came from nowhere. */
@Composable
private fun placeLine(bookTitle: String, position: Int, positionKind: String): String {
    if (bookTitle.isBlank()) return ""
    val place = when (positionKind) {
        "page" -> stringResource(R.string.knowledge_page, position + 1)
        else -> stringResource(R.string.knowledge_place_none)
    }
    return "$bookTitle · $place"
}
