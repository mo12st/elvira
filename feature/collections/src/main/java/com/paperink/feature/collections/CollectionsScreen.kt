package com.paperink.feature.collections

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.readsRightToLeft
import com.paperink.core.designsystem.component.EmptyState
import com.paperink.core.designsystem.component.IconPlus
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.bookCountLabel
import com.paperink.core.designsystem.component.collectionCountLabel
import com.paperink.core.designsystem.component.parseHexColor
import com.paperink.core.designsystem.theme.PaperTheme

@Composable
fun CollectionsScreen(
    state: CollectionsState,
    onOpenCollection: (Long) -> Unit,
    onNewCollection: () -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.collections_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.ink,
                )
                Text(
                    text = collectionCountLabel(state.collections.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            PaperIconButton(onClick = onNewCollection) { IconPlus(palette.accent) }
        }

        if (state.collections.isEmpty() && !state.isLoading) {
            EmptyState(
                eyebrow = stringResource(R.string.collections_title),
                title = stringResource(R.string.collections_empty_title),
                body = stringResource(R.string.collections_empty_body),
                primaryLabel = stringResource(R.string.action_new_collection),
                onPrimary = onNewCollection,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(state.collections, key = { it.id }) { collection ->
                    val tint = parseHexColor(collection.colorHex, palette.accent)
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceRaised)
                            .clickable { onOpenCollection(collection.id) }
                            .padding(14.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tint),
                        )
                        Text(
                            text = collection.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        if (collection.description.isNotBlank()) {
                            // A collection's name and description are his own words, in whatever
                            // language he wrote them: the direction follows them, so an English
                            // sentence ends its full stop where English puts it.
                            val descriptionRtl = readsRightToLeft(collection.description)
                            Text(
                                text = collection.description,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = if (descriptionRtl) TextDirection.Rtl else TextDirection.Ltr,
                                ),
                                color = palette.inkMuted,
                                textAlign = if (descriptionRtl) TextAlign.Right else TextAlign.Left,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = bookCountLabel(collection.bookCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                        )
                    }
                }
            }
        }
    }
}
