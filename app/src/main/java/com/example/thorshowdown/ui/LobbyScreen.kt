package com.example.thorshowdown.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.data.FormatSupport
import com.example.thorshowdown.data.SearchError
import com.example.thorshowdown.data.SearchState

private val SCREEN_PADDING = 24.dp
private val ITEM_SPACING = 12.dp
private val OPTION_PADDING = 8.dp

/** Bottom screen once logged in and not in a battle, until the main menu: the format picker and the search control. */
@Composable
fun LobbyScreen(
    username: String,
    state: LobbyUiState,
    onAction: (UserAction) -> Unit,
) {
    var pickerOpen by remember { mutableStateOf(false) }
    DialogHost {
        Column(
            modifier = Modifier.fillMaxSize().padding(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.login_logged_in_as, username),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag(TestTags.LOBBY_USERNAME),
            )
            SearchControl(state, onAction, onOpenPicker = { pickerOpen = true })
        }
        if (pickerOpen) {
            FormatPickerDialog(
                picker = state.picker,
                onPick = { formatId ->
                    onAction(UserAction.SelectFormat(formatId))
                    pickerOpen = false
                },
                onDismiss = { pickerOpen = false },
            )
        }
    }
}

@Composable
private fun SearchControl(
    state: LobbyUiState,
    onAction: (UserAction) -> Unit,
    onOpenPicker: () -> Unit,
) {
    when (val search = state.search) {
        is SearchState.Idle -> {
            search.error?.let { Text(searchErrorText(it), color = MaterialTheme.colorScheme.error) }
            FormatRow(state.picker.selected, onOpenPicker)
            Button(
                onClick = { onAction(UserAction.FindBattle) },
                enabled = state.picker.selected != null,
                modifier = Modifier.testTag(TestTags.LOBBY_FIND_BATTLE),
            ) {
                Text(stringResource(R.string.lobby_find_battle))
            }
        }
        is SearchState.Requested, is SearchState.Searching -> {
            Text(stringResource(R.string.lobby_format, search.formatName()))
            CircularProgressIndicator()
            Text(stringResource(R.string.lobby_searching), modifier = Modifier.testTag(TestTags.LOBBY_SEARCHING))
            TextButton(onClick = { onAction(UserAction.CancelSearch) }, modifier = Modifier.testTag(TestTags.LOBBY_CANCEL_SEARCH)) {
                Text(stringResource(R.string.lobby_cancel_search))
            }
        }
    }
}

/** The picked format; tapping it opens the picker. Disabled while the catalogue loads. */
@Composable
private fun FormatRow(
    selected: FormatOption?,
    onOpenPicker: () -> Unit,
) {
    OutlinedButton(
        onClick = onOpenPicker,
        enabled = selected != null,
        modifier = Modifier.testTag(TestTags.LOBBY_FORMAT),
    ) {
        Text(selected?.let { stringResource(R.string.lobby_format, it.name) } ?: stringResource(R.string.lobby_formats_loading))
    }
}

private fun SearchState.formatName(): String =
    when (this) {
        is SearchState.Requested -> format.name
        is SearchState.Searching -> format.name
        is SearchState.Idle -> ""
    }

/** Recent picks first, then every format under its section; formats the app can't play yet say why. */
@Composable
private fun BoxScope.FormatPickerDialog(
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
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.format_picker_close)) } },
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
        FormatSupport.NeedsTeam -> stringResource(R.string.format_needs_team)
        FormatSupport.NotSingles -> stringResource(R.string.format_not_singles)
    }

private const val SECTION_KEY_PREFIX = "section:"

@Composable
private fun searchErrorText(error: SearchError): String =
    when (error) {
        is SearchError.Refused -> stringResource(R.string.lobby_error_refused, error.message)
        is SearchError.Interrupted -> stringResource(R.string.lobby_error_interrupted, error.message)
        SearchError.NoResponse -> stringResource(R.string.lobby_error_no_response)
        SearchError.SendFailed -> stringResource(R.string.lobby_error_send_failed)
    }
