package com.paperink.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.Eyebrow
import com.paperink.core.designsystem.component.IconBack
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
)

/**
 * Settings, in five groups, each one a thing the person can change: reading, language, the
 * books on the phone, themselves, and what this build is. Statistics are not here; they are on
 * the Profile screen, and a number shown twice is a number nobody trusts.
 */
@Composable
fun SettingsScreen(
    state: SettingsState,
    onLanguage: (String) -> Unit,
    onTheme: (String) -> Unit,
    onFontScale: (String) -> Unit,
    onChooseFolder: () -> Unit,
    onScanFolder: () -> Unit,
    onChangePicture: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = PaperTheme.palette
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            // The same header the rest of the app uses: a chevron in the top bar, which mirrors
            // itself in Arabic, then the screen's name. No second way of going back.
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

        item {
            SectionHeader(stringResource(R.string.settings_section_reading))
            Choice(
                label = stringResource(R.string.settings_text_size),
                options = listOf(
                    "small" to stringResource(R.string.settings_font_small),
                    "default" to stringResource(R.string.settings_font_default),
                    "large" to stringResource(R.string.settings_font_large),
                ),
                current = state.fontScale,
                onPick = onFontScale,
            )
            Choice(
                label = stringResource(R.string.settings_appearance),
                options = listOf(
                    "system" to stringResource(R.string.theme_system),
                    "light" to stringResource(R.string.theme_light),
                    "dark" to stringResource(R.string.theme_dark),
                    "sepia" to stringResource(R.string.theme_sepia),
                ),
                current = state.theme,
                onPick = onTheme,
            )
        }

        item {
            SectionHeader(stringResource(R.string.settings_section_language))
            Choice(
                label = stringResource(R.string.settings_language),
                options = listOf(
                    "system" to stringResource(R.string.settings_language_system),
                    "en" to stringResource(R.string.settings_language_en),
                    "ar" to stringResource(R.string.settings_language_ar),
                ),
                current = state.language,
                onPick = onLanguage,
            )
        }

        item {
            SectionHeader(stringResource(R.string.settings_section_phone))
            ActionRow(
                label = stringResource(R.string.settings_folder),
                value = state.folderName ?: stringResource(R.string.settings_library_none),
                action = stringResource(R.string.settings_library_scan),
                onAction = onScanFolder,
                secondAction = stringResource(R.string.settings_library_change),
                onSecondAction = onChooseFolder,
            )
            Note(stringResource(R.string.settings_phone_note))
        }

        item {
            SectionHeader(stringResource(R.string.settings_section_you))
            ActionRow(
                label = stringResource(R.string.settings_picture),
                value = if (state.hasAvatar) {
                    stringResource(R.string.settings_picture_set)
                } else {
                    stringResource(R.string.settings_picture_none)
                },
                action = stringResource(R.string.settings_picture_change),
                onAction = onChangePicture,
            )
        }

        item {
            SectionHeader(stringResource(R.string.settings_about))
            // His wordmark, traced from his own drawing, and the only place in the app it appears.
            Image(
                painter = painterResource(R.drawable.ic_elvira_wordmark),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.padding(start = 20.dp, top = 20.dp).width(180.dp).height(57.dp),
            )
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                AboutLine(stringResource(R.string.settings_about_version), state.versionName)
                AboutLine(stringResource(R.string.settings_about_package), state.packageName)
            }
            Note(stringResource(R.string.settings_about_privacy))
            Note(stringResource(R.string.settings_about_licence))
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 28.dp)) {
        Eyebrow(text)
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(1.dp).background(palette.hairline))
    }
}

@Composable
private fun Note(text: String) {
    val palette = PaperTheme.palette
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = palette.inkMuted,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
    )
}

@Composable
private fun StatLine(label: String, value: String) {
    val palette = PaperTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.inkMuted)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
    }
}

@Composable
private fun Choice(
    label: String,
    options: List<Pair<String, String>>,
    current: String,
    onPick: (String) -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = palette.inkMuted)
        Row(Modifier.padding(top = 8.dp)) {
            options.forEach { (value, text) ->
                val selected = value == current
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) palette.accent else palette.inkMuted,
                    modifier = Modifier.padding(end = 18.dp).clickable { onPick(value) },
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    label: String,
    value: String,
    action: String,
    onAction: () -> Unit,
    secondAction: String? = null,
    onSecondAction: (() -> Unit)? = null,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = palette.inkMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.padding(top = 6.dp)) {
            Text(
                text = action,
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                modifier = Modifier.clickable(onClick = onAction),
            )
            if (secondAction != null && onSecondAction != null) {
                Text(
                    text = secondAction,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(start = 18.dp).clickable(onClick = onSecondAction),
                )
            }
        }
    }
}

@Composable
private fun AboutLine(label: String, value: String) {
    val palette = PaperTheme.palette
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall, color = palette.ink)
    }
}
