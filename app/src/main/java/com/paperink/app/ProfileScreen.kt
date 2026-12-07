package com.paperink.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.Eyebrow
import com.paperink.core.designsystem.theme.PaperTheme

/** Everything the Profile screen shows. */
data class ProfileState(
    val name: String = "",
    val avatarPath: String? = null,
)

/**
 * His profile. The picture is the way into Settings, which is where the counts, the
 * customisation and the rest live; the profile itself stays one small screen with his name on
 * it. There is no account here and nothing to sign in to.
 */
@Composable
fun ProfileScreen(
    state: ProfileState,
    onEditName: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = PaperTheme.palette
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                Eyebrow(stringResource(R.string.profile_eyebrow))
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.ink,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(name = state.name, path = state.avatarPath, onClick = onOpenSettings)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(
                        text = state.name.ifBlank { stringResource(R.string.profile_no_name) },
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.ink,
                    )
                    Text(
                        text = if (state.name.isBlank()) {
                            stringResource(R.string.profile_name_prompt)
                        } else {
                            stringResource(R.string.profile_name_edit)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent,
                        modifier = Modifier.padding(top = 4.dp).clickable(onClick = onEditName),
                    )
                }
            }
        }

        item {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 28.dp)) {
                Text(
                    text = stringResource(R.string.profile_open_settings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.accent,
                    modifier = Modifier.clickable(onClick = onOpenSettings),
                )
                Text(
                    text = stringResource(R.string.profile_settings_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    text = stringResource(R.string.profile_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 22.dp),
                )
            }
        }
    }
}

/**
 * His picture when he picked one, otherwise his initials set the way a book with no cover is
 * set: type on a cover tone, not a grey placeholder person.
 */
@Composable
private fun Avatar(name: String, path: String?, onClick: () -> Unit) {
    val palette = PaperTheme.palette
    val bitmap = remember(path) {
        path?.let { p ->
            runCatching { android.graphics.BitmapFactory.decodeFile(p) }.getOrNull()
        }
    }
    Box(
        modifier = Modifier.size(88.dp).clip(CircleShape).background(palette.coverTones[1])
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initials(name),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.background,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun initials(name: String): String =
    name.trim().split(' ').filter { it.isNotBlank() }.take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "+" }
