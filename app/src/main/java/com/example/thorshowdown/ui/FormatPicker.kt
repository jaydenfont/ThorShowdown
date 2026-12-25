package com.example.thorshowdown.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.data.FormatSupport

private val OPTION_PADDING = 8.dp
private const val SECTION_KEY_PREFIX = "section:"

/** The picked format; tapping it opens the picker. Disabled while the catalogue loads. */
@Composable
fun FormatRow(
    selected: FormatOption?,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onOpenPicker,
        enabled = selected != null,
        modifier = modifier.testTag(TestTags.MENU_FORMAT).focusRing(),
    ) {
        Text(selected?.let { stringResource(R.string.menu_format, it.name) } ?: stringResource(R.string.menu_formats_loading))
    }
}

/** Recent picks first, then every format under its section; formats the app can't play yet say why. */
@Composable
fun BoxScope.FormatPickerDialog(
    picker: FormatPickerUiState,
    onPick: (formatId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val recentTitle = stringResource(R.string.format_picker_recent)
    InlineDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.format_picker_title)) },
        text = {
            LazyColumn(modifier = Modifier.testTag(TestTags.FORMAT_PICKER)) {
                if (picker.recent.isNotEmpty()) {
                    formatSection(recentTitle, picker.recent, picker.selected, onPick, TestTags.FORMAT_RECENT_SUFFIX)
                }
                picker.sections.forEach { formatSection(it.name, it.formats, picker.selected, onPick, tagSuffix = "") }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.focusRing(),
            ) { Text(stringResource(R.string.format_picker_close)) }
        },
    )
}

private fun LazyListScope.formatSection(
    title: String,
    formats: List<FormatOption>,
    selected: FormatOption?,
    onPick: (formatId: String) -> Unit,
    tagSuffix: String,
) {
    item(key = SECTION_KEY_PREFIX + title + tagSuffix) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = OPTION_PADDING))
    }
    items(formats, key = { title + tagSuffix + it.id }) { format ->
        FormatOptionRow(format, isSelected = format.id == selected?.id, onPick, tag = TestTags.FORMAT_OPTION_PREFIX + format.id + tagSuffix)
    }
}

@Composable
private fun FormatOptionRow(
    format: FormatOption,
    isSelected: Boolean,
    onPick: (formatId: String) -> Unit,
    tag: String,
) {
    val playable = format.support == FormatSupport.Playable
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .focusRing(RectangleShape)
                .clickable(enabled = playable) { onPick(format.id) }
                .padding(vertical = OPTION_PADDING)
                .testTag(tag),
    ) {
        Text(
            format.name,
            color = if (playable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isSelected) FontWeight.Bold else null,
        )
        unsupportedReason(format.support)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun unsupportedReason(support: FormatSupport): String? =
    when (support) {
        FormatSupport.Playable -> null
        FormatSupport.Unsupported -> stringResource(R.string.format_unsupported)
    }
