package com.paperink.feature.collections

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.paperink.core.designsystem.R
import com.paperink.core.designsystem.component.IconBack
import com.paperink.core.designsystem.component.PaperButton
import com.paperink.core.designsystem.component.PaperIconButton
import com.paperink.core.designsystem.component.PaperTextField
import com.paperink.core.designsystem.component.parseHexColor
import com.paperink.core.designsystem.theme.PaperTheme

@Composable
fun CollectionEditorScreen(
    state: CollectionEditorState,
    onBack: () -> Unit,
    onName: (String) -> Unit,
    onDescription: (String) -> Unit,
    onColor: (String) -> Unit,
    onSave: () -> Unit,
) {
    val palette = PaperTheme.palette
    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaperIconButton(onClick = onBack) { IconBack(palette.ink) }
            Text(
                text = stringResource(
                    if (state.isNew) R.string.action_new_collection else R.string.collections_edit,
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.ink,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            PaperTextField(
                label = stringResource(R.string.field_name),
                value = state.name,
                onValueChange = onName,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (state.nameError) {
                Text(
                    text = stringResource(R.string.required_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            PaperTextField(
                label = stringResource(R.string.field_collection_description),
                value = state.description,
                onValueChange = onDescription,
                singleLine = false,
                minLines = 3,
            )

            Text(
                text = stringResource(R.string.collections_color),
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted,
                modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CollectionColors.forEach { hex ->
                    val selected = state.colorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(parseHexColor(hex, palette.accent))
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, palette.ink, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onColor(hex) },
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            PaperButton(
                text = stringResource(R.string.action_save),
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
