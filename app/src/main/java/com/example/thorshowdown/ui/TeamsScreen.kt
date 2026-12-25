package com.example.thorshowdown.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.teams.TeamImportError

private val SCREEN_PADDING = 24.dp
private val ITEM_SPACING = 8.dp
private val ROW_PADDING = 12.dp
private const val IMPORT_MIN_LINES = 4
private const val IMPORT_MAX_LINES = 8

/** The saved teams: import one, or tap one to read it or delete it. Teams can't be edited here. */
@Composable
fun TeamsScreen(
    state: TeamsUiState,
    onAction: (UserAction) -> Unit,
) {
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    DialogHost {
        Column(modifier = Modifier.fillMaxSize().padding(SCREEN_PADDING), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
            Text(stringResource(R.string.teams_title), style = MaterialTheme.typography.titleMedium)
            if (state.teams.isEmpty()) {
                Text(stringResource(R.string.teams_empty), modifier = Modifier.weight(1f).testTag(TestTags.TEAMS_EMPTY))
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                    items(state.teams, key = TeamRowUi::id) { team -> TeamListRow(team, onOpen = { viewing = team.id }) }
                }
            }
            Button(
                onClick = { onAction(UserAction.OpenTeamImport) },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.TEAMS_IMPORT).focusRing(),
            ) {
                Text(stringResource(R.string.teams_import))
            }
            BackHandler { onAction(UserAction.Back) }
            OutlinedButton(
                onClick = { onAction(UserAction.Back) },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.TEAMS_BACK).focusRing(),
            ) {
                Text(stringResource(R.string.battle_back))
            }
        }
        state.teams.firstOrNull { it.id == viewing }?.let { team ->
            TeamViewDialog(team, onDelete = { onAction(UserAction.DeleteTeam(team.id)) }, onDismiss = { viewing = null })
        }
        state.import?.let { TeamImportDialog(it, onAction) }
    }
}

@Composable
private fun TeamListRow(
    team: TeamRowUi,
    onOpen: () -> Unit,
) {
    Surface(
        modifier =
            Modifier.fillMaxWidth().focusRing(MaterialTheme.shapes.medium).clickable(onClick = onOpen).testTag(
                TestTags.TEAMS_ROW_PREFIX + team.id,
            ),
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(ROW_PADDING)) {
            Text(team.name, style = MaterialTheme.typography.titleSmall)
            Text(team.formatName, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** The team's export text, read-only, with Delete (asks first). */
@Composable
private fun BoxScope.TeamViewDialog(
    team: TeamRowUi,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmingDelete by rememberSaveable(team.id) { mutableStateOf(false) }
    if (confirmingDelete) {
        InlineDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.team_delete_title, team.name)) },
            text = { Text(stringResource(R.string.team_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    modifier = Modifier.testTag(TestTags.TEAM_DELETE_CONFIRM).focusRing(),
                ) { Text(stringResource(R.string.team_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                }, modifier = Modifier.focusRing()) { Text(stringResource(R.string.team_delete_dismiss)) }
            },
        )
        return
    }
    InlineDialog(
        onDismissRequest = onDismiss,
        title = { Text(team.name) },
        text = {
            val scroll = rememberScrollState()
            Column(modifier = Modifier.keyScrollable(scroll).verticalScroll(scroll)) {
                Text(team.formatName, style = MaterialTheme.typography.bodySmall)
                Text(team.text, fontFamily = FontFamily.Monospace, modifier = Modifier.testTag(TestTags.TEAM_VIEW_TEXT))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(TestTags.TEAM_VIEW_CLOSE).focusRing()) {
                Text(stringResource(R.string.team_view_close))
            }
        },
        dismissButton = {
            TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.testTag(TestTags.TEAM_VIEW_DELETE).focusRing()) {
                Text(stringResource(R.string.team_view_delete), color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

/** Paste export text or a link, pick the format it's for, import. Stays open with the reason if it fails. */
@Composable
private fun BoxScope.TeamImportDialog(
    state: TeamImportUiState,
    onAction: (UserAction) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var pickingFormat by rememberSaveable { mutableStateOf(false) }
    InlineDialog(
        onDismissRequest = { onAction(UserAction.CloseTeamImport) },
        title = { Text(stringResource(R.string.team_import_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                OutlinedButton(
                    onClick = { pickingFormat = true },
                    enabled = state.format != null && !state.importing,
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.TEAM_IMPORT_FORMAT).focusRing(),
                ) {
                    Text(
                        state.format?.let { stringResource(R.string.team_import_format, it.name) }
                            ?: stringResource(R.string.menu_formats_loading),
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.team_import_input)) },
                    enabled = !state.importing,
                    minLines = IMPORT_MIN_LINES,
                    maxLines = IMPORT_MAX_LINES,
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.TEAM_IMPORT_INPUT),
                )
                state.error?.let {
                    Text(
                        importErrorText(it),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag(TestTags.TEAM_IMPORT_ERROR),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAction(UserAction.ImportTeam(input)) },
                enabled = state.format != null && !state.importing,
                modifier = Modifier.testTag(TestTags.TEAM_IMPORT_SUBMIT).focusRing(),
            ) {
                Text(stringResource(if (state.importing) R.string.team_import_importing else R.string.team_import_submit))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onAction(UserAction.CloseTeamImport) },
                modifier = Modifier.focusRing(),
            ) { Text(stringResource(R.string.team_import_cancel)) }
        },
    )
    if (pickingFormat) {
        FormatPickerDialog(
            picker = state.formats,
            onPick = { formatId ->
                onAction(UserAction.SelectImportFormat(formatId))
                pickingFormat = false
            },
            onDismiss = { pickingFormat = false },
        )
    }
}

@Composable
private fun importErrorText(error: TeamImportError): String =
    when (error) {
        TeamImportError.Blank -> stringResource(R.string.team_import_error_blank)
        TeamImportError.UnsupportedLink -> stringResource(R.string.team_import_error_unsupported_link)
        TeamImportError.FetchFailed -> stringResource(R.string.team_import_error_fetch_failed)
        TeamImportError.UnreadablePaste -> stringResource(R.string.team_import_error_unreadable_paste)
        TeamImportError.NoPokemon -> stringResource(R.string.team_import_error_no_pokemon)
    }
