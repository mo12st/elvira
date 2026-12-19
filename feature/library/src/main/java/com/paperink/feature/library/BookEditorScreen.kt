package com.paperink.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.IconBack
import com.paperink.core.designsystem.component.PaperButton
import com.paperink.core.designsystem.component.PaperButtonStyle
import com.paperink.core.designsystem.component.PaperChip
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.PaperTextField
import com.paperink.core.designsystem.component.statusLabel
import com.paperink.core.designsystem.theme.PaperTheme
import com.paperink.core.model.BookFormat
import com.paperink.core.model.ReadingStatus

@Composable
fun BookEditorScreen(
    state: BookEditorState,
    onBack: () -> Unit,
    onTitle: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onGenre: (String) -> Unit,
    onPublisher: (String) -> Unit,
    onYear: (String) -> Unit,
    onPages: (String) -> Unit,
    onLanguage: (String) -> Unit,
    onIsbn: (String) -> Unit,
    onFormat: (BookFormat?) -> Unit,
    onDescription: (String) -> Unit,
    onTags: (String) -> Unit,
    onStatus: (ReadingStatus) -> Unit,
    onSave: () -> Unit,
    onSaveAnyway: () -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaperIconButton(onClick = onBack) { IconBack(palette.ink) }
            Text(
                text = stringResource(if (state.isNew) R.string.book_add_title else R.string.book_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.ink,
                modifier = Modifier.padding(start = 4.dp).weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            PaperTextField(
                label = stringResource(R.string.field_title),
                value = state.title,
                onValueChange = onTitle,
                placeholder = stringResource(R.string.field_title),
            )
            if (state.titleError) {
                Text(
                    text = stringResource(R.string.required_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            PaperTextField(
                label = stringResource(R.string.field_author),
                value = state.author,
                onValueChange = onAuthor,
            )

            Text(
                text = stringResource(R.string.field_status),
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingStatus.entries.take(3).forEach { status ->
                    PaperChip(
                        label = statusLabel(status),
                        selected = state.status == status,
                        onClick = { onStatus(status) },
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                ReadingStatus.entries.drop(3).forEach { status ->
                    PaperChip(
                        label = statusLabel(status),
                        selected = state.status == status,
                        onClick = { onStatus(status) },
                    )
                }
            }

            PaperTextField(
                label = stringResource(R.string.field_genre),
                value = state.genre,
                onValueChange = onGenre,
                modifier = Modifier.padding(top = 10.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PaperTextField(
                    label = stringResource(R.string.field_year),
                    value = state.year,
                    onValueChange = onYear,
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                PaperTextField(
                    label = stringResource(R.string.field_pages),
                    value = state.pages,
                    onValueChange = onPages,
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PaperTextField(
                    label = stringResource(R.string.field_language),
                    value = state.language,
                    onValueChange = onLanguage,
                    modifier = Modifier.weight(1f),
                )
                PaperTextField(
                    label = stringResource(R.string.field_publisher),
                    value = state.publisher,
                    onValueChange = onPublisher,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = stringResource(R.string.field_format),
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // The format's name as a person reads it, not the enum's spelling: the screen is
                // Arabic and "PRINT" is not a word in it.
                BookFormat.entries.forEach { format ->
                    PaperChip(
                        label = stringResource(
                            when (format) {
                                BookFormat.EPUB -> R.string.format_epub
                                BookFormat.PDF -> R.string.format_pdf
                                BookFormat.TXT -> R.string.format_txt
                                BookFormat.PRINT -> R.string.format_print
                                BookFormat.OTHER -> R.string.format_other
                            },
                        ),
                        selected = state.format == format,
                        onClick = { onFormat(format) },
                    )
                }
            }

            PaperTextField(
                label = stringResource(R.string.field_isbn),
                value = state.isbn,
                onValueChange = onIsbn,
                modifier = Modifier.padding(top = 10.dp),
                keyboardType = KeyboardType.Number,
            )
            PaperTextField(
                label = stringResource(R.string.field_description),
                value = state.description,
                onValueChange = onDescription,
                singleLine = false,
                minLines = 4,
                imeAction = ImeAction.Default,
            )
            PaperTextField(
                label = stringResource(R.string.field_tags),
                value = state.tags,
                onValueChange = onTags,
                imeAction = ImeAction.Done,
            )

            if (state.duplicateWarning) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .background(palette.accentWash)
                        .padding(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.duplicate_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.ink,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        PaperButton(
                            text = stringResource(R.string.action_save_anyway),
                            onClick = onSaveAnyway,
                            style = PaperButtonStyle.OUTLINE,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            PaperButton(
                text = stringResource(R.string.action_save),
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}
