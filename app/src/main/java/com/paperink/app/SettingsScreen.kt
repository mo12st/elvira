package com.paperink.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.Eyebrow
import com.paperink.core.designsystem.component.IconBack
import com.paperink.core.designsystem.component.IconBookmark
import com.paperink.core.designsystem.component.IconBooks
import com.paperink.core.designsystem.component.IconCheck
import com.paperink.core.designsystem.component.IconChevronDown
import com.paperink.core.designsystem.component.IconNote
import com.paperink.core.designsystem.component.IconSearch
import com.paperink.core.designsystem.component.IconPerson
import com.paperink.core.designsystem.component.IconSun
import com.paperink.core.designsystem.component.IconTextPage
import com.paperink.core.designsystem.component.IconTranslate
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.theme.PaperTheme

/** What Settings shows. Every value is stored on this phone. */
data class SettingsState(
    val language: String = "system",
    val theme: String = "system",
    val fontScale: String = "default",
    val folderName: String? = null,
    val versionName: String = "",
    val packageName: String = "",
    val hasAvatar: Boolean = false,
    /** How many words he has looked up, and how many passages he has kept. */
    val vocabularyCount: Int = 0,
    val quoteCount: Int = 0,
    val noteCount: Int = 0,
    /** Whether Elvira may ask a public catalogue about one book at a time. */
    val onlineMetadata: Boolean = true,
)

/** Which picker is open. One at a time, because only one can be on screen. */
private enum class Picker { FONT, THEME, LANGUAGE }

/**
 * Settings, in the shape he approved: a section label in the accent, the section's rows on a
 * tonal block that sits deeper than the page, each row carrying a glyph, its name and its current
 * value, and a chevron where the row opens something.
 *
 * Every row does something: the three choices open a picker, the picture row opens the phone's
 * own picture picker, and the folder row keeps its two actions on the row itself, one tap each,
 * because he sets a folder rarely and should not have to go through a screen to do it.
 */
@Composable
fun SettingsScreen(
    state: SettingsState,
    onLanguage: (String) -> Unit,
    onTheme: (String) -> Unit,
    onFontScale: (String) -> Unit,
    onScanFolder: () -> Unit,
    onOnlineMetadata: (Boolean) -> Unit = {},
    onChangePicture: () -> Unit,
    onOpenVocabulary: () -> Unit = {},
    onOpenQuotes: () -> Unit = {},
    onOpenNotes: () -> Unit = {},
    onBack: () -> Unit,
    /** Where the page starts, in pixels. Only the frame that shows one section uses it. */
    initialScroll: Int = 0,
) {
    val palette = PaperTheme.palette
    var picker by remember { mutableStateOf<Picker?>(null) }

    Box(Modifier.fillMaxSize().background(palette.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(initialScroll))
                .padding(bottom = 28.dp),
        ) {
            Header(onBack)

            SectionLabel(stringResource(R.string.settings_section_reading))
            Block {
                SettingRow(
                    glyph = { IconTextPage(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_text_size),
                    value = stringResource(
                        when (state.fontScale) {
                            "small" -> R.string.settings_font_small
                            "large" -> R.string.settings_font_large
                            else -> R.string.settings_font_default
                        },
                    ),
                    onClick = { picker = Picker.FONT },
                )
                SettingRow(
                    glyph = { IconSun(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_appearance),
                    value = stringResource(
                        when (state.theme) {
                            "light" -> R.string.theme_light
                            "dark" -> R.string.theme_dark
                            "sepia" -> R.string.theme_sepia
                            else -> R.string.theme_system
                        },
                    ),
                    onClick = { picker = Picker.THEME },
                )
            }

            SectionLabel(stringResource(R.string.settings_section_language))
            Block {
                SettingRow(
                    glyph = { IconTranslate(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_language),
                    value = stringResource(
                        when (state.language) {
                            "en" -> R.string.settings_language_en
                            "ar" -> R.string.settings_language_ar
                            else -> R.string.settings_language_system
                        },
                    ),
                    onClick = { picker = Picker.LANGUAGE },
                )
            }

            SectionLabel(stringResource(R.string.settings_section_phone))
            Block {
                // No folder to pick: the books are found through the phone's own index.
                SettingRow(
                    glyph = { IconBooks(palette.ink, 22.dp) },
                    title = stringResource(R.string.library_scan_phone),
                    value = stringResource(R.string.settings_scan_value),
                    onClick = onScanFolder,
                )
                SettingRow(
                    glyph = { IconSearch(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_online_title),
                    value = stringResource(
                        if (state.onlineMetadata) {
                            R.string.settings_online_on
                        } else {
                            R.string.settings_online_off
                        },
                    ),
                    onClick = { onOnlineMetadata(!state.onlineMetadata) },
                )
            }
            Note(stringResource(R.string.settings_phone_note))
            Note(stringResource(R.string.settings_online_note))

            SectionLabel(stringResource(R.string.settings_section_knowledge))
            Block {
                SettingRow(
                    glyph = { IconTranslate(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_vocabulary),
                    value = stringResource(R.string.settings_words_count, state.vocabularyCount),
                    onClick = onOpenVocabulary,
                )
                SettingRow(
                    glyph = { IconBookmark(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_quotes),
                    value = stringResource(R.string.settings_quotes_count, state.quoteCount),
                    onClick = onOpenQuotes,
                )
                SettingRow(
                    glyph = { IconNote(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_notes),
                    value = stringResource(R.string.settings_notes_count, state.noteCount),
                    onClick = onOpenNotes,
                )
            }

            SectionLabel(stringResource(R.string.settings_section_you))
            Block {
                SettingRow(
                    glyph = { IconPerson(palette.ink, 22.dp) },
                    title = stringResource(R.string.settings_picture),
                    value = if (state.hasAvatar) {
                        stringResource(R.string.settings_picture_set)
                    } else {
                        stringResource(R.string.settings_picture_none)
                    },
                    onClick = onChangePicture,
                )
            }

            SectionLabel(stringResource(R.string.settings_about))
            Block {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp)) {
                    // His own mark, at the size he approved for this block.
                    Image(
                        painter = painterResource(R.drawable.ic_elvira_wordmark),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.width(150.dp).heightIn(min = 48.dp),
                    )
                    ValueRow(stringResource(R.string.settings_about_version), state.versionName)
                    ValueRow(stringResource(R.string.settings_about_package), state.packageName)
                }
            }
            Note(stringResource(R.string.settings_about_privacy))
            Note(stringResource(R.string.settings_about_licence))
        }

        when (picker) {
            Picker.FONT -> PickerSheet(
                title = stringResource(R.string.settings_text_size),
                options = listOf(
                    "small" to stringResource(R.string.settings_font_small),
                    "default" to stringResource(R.string.settings_font_default),
                    "large" to stringResource(R.string.settings_font_large),
                ),
                current = state.fontScale,
                onPick = onFontScale,
                onClose = { picker = null },
            )
            Picker.THEME -> PickerSheet(
                title = stringResource(R.string.settings_appearance),
                options = listOf(
                    "system" to stringResource(R.string.theme_system),
                    "light" to stringResource(R.string.theme_light),
                    "dark" to stringResource(R.string.theme_dark),
                    "sepia" to stringResource(R.string.theme_sepia),
                ),
                current = state.theme,
                onPick = onTheme,
                onClose = { picker = null },
            )
            Picker.LANGUAGE -> PickerSheet(
                title = stringResource(R.string.settings_language),
                options = listOf(
                    "system" to stringResource(R.string.settings_language_system),
                    "en" to stringResource(R.string.settings_language_en),
                    "ar" to stringResource(R.string.settings_language_ar),
                ),
                current = state.language,
                onPick = onLanguage,
                onClose = { picker = null },
            )
            null -> Unit
        }
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    val palette = PaperTheme.palette
    // The same header the rest of the app uses: a chevron in the top bar, which mirrors itself
    // in Arabic, then the screen's name. No second way of going back.
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaperIconButton(onClick = onBack) { IconBack(palette.ink) }
        }
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 2.dp)) {
            Eyebrow(stringResource(R.string.settings_eyebrow))
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = PaperTheme.palette
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = palette.accent,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 8.dp),
    )
}

/** The tonal surface, deepened with the page's own ink so a block reads as a block. */
@Composable
private fun blockTone() = PaperTheme.palette.ink.copy(alpha = 0.05f)
    .compositeOver(PaperTheme.palette.surface)

@Composable
private fun Block(content: @Composable () -> Unit) {
    val palette = PaperTheme.palette
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .background(blockTone(), RoundedCornerShape(18.dp))
            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
            .padding(vertical = 4.dp),
    ) {
        content()
    }
}

@Composable
private fun SettingRow(
    glyph: @Composable () -> Unit,
    title: String,
    value: String,
    onClick: (() -> Unit)? = null,
    opens: Boolean = true,
) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        glyph()
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (opens && onClick != null) {
            Box(Modifier.padding(start = 8.dp, end = 8.dp).align(Alignment.CenterVertically)) {
                Chevron()
            }
        }
    }
}

@Composable
private fun Chevron() {
    val palette = PaperTheme.palette
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The chevron points the way the app reads: left in Arabic, right in English.
    Box(Modifier.rotate(if (rtl) 90f else -90f)) {
        IconChevronDown(tint = palette.inkMuted, size = 14.dp)
    }
}

@Composable
private fun ValueRow(label: String, value: String) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.inkMuted)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
    }
}

@Composable
private fun Note(text: String) {
    val palette = PaperTheme.palette
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = palette.inkMuted,
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 10.dp),
    )
}

/** The picker behind a choice row: the options, the current one marked, one tap to choose. */
@Composable
internal fun PickerSheet(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
) {
    val palette = PaperTheme.palette
    val scrim = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ink.copy(alpha = 0.20f))
            .clickable(interactionSource = scrim, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(palette.background, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.action_close),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickable(onClick = onClose),
                )
            }
            options.forEach { (value, text) ->
                val selected = value == current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable {
                            onPick(value)
                            onClose()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) palette.accent else palette.ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) IconCheck(palette.accent, 18.dp)
                }
            }
        }
    }
}
