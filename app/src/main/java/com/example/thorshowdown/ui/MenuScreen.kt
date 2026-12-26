package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.data.SearchError
import com.example.thorshowdown.data.SearchState

private val SCREEN_PADDING = 24.dp
private val ITEM_SPACING = 12.dp

/**
 * The main menu (#8): start a battle (with a team, #17), see active rooms, manage teams, share the log
 * (#11), log out; the rest is not built yet.
 */
@Composable
fun MenuScreen(
    username: String,
    state: MenuUiState,
    onAction: (UserAction) -> Unit,
) {
    var confirmingLogout by rememberSaveable { mutableStateOf(false) }
    var pickingFormat by rememberSaveable { mutableStateOf(false) }
    var pickingTeam by rememberSaveable { mutableStateOf(false) }
    var sharingLog by rememberSaveable { mutableStateOf(false) }
    DialogHost {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    // Inside the scroll: around it, a closed dialog hands focus to the first control, not its opener.
                    .behindDialogs()
                    .padding(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.login_logged_in_as, username),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag(TestTags.MENU_USERNAME),
            )
            SearchControl(state, onAction, onOpenPicker = { pickingFormat = true }, onOpenTeamPicker = { pickingTeam = true })
            OutlinedButton(
                onClick = { onAction(UserAction.OpenActiveRooms) },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.MENU_ACTIVE_ROOMS).focusRing(),
            ) {
                Text(stringResource(R.string.menu_active_rooms))
            }
            OutlinedButton(
                onClick = { onAction(UserAction.OpenTeams) },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.MENU_TEAMS).focusRing(),
            ) {
                Text(stringResource(R.string.menu_teams))
            }
            ComingSoon(R.string.menu_ladder)
            ComingSoon(R.string.menu_settings)
            // One row, so the menu still fits the bottom screen without scrolling (#11).
            Row(horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                ShareLogButton(onClick = { sharingLog = true })
                TextButton(
                    onClick = { if (state.hasUnfinishedBattle) confirmingLogout = true else onAction(UserAction.LogOut) },
                    modifier = Modifier.testTag(TestTags.MENU_LOGOUT).focusRing(),
                ) {
                    Text(stringResource(R.string.menu_logout))
                }
            }
        }
        if (pickingFormat) {
            FormatPickerDialog(
                picker = state.picker,
                onPick = { formatId ->
                    onAction(UserAction.SelectFormat(formatId))
                    pickingFormat = false
                },
                onDismiss = { pickingFormat = false },
            )
        }
        val team = state.team
        if (pickingTeam && team != null) {
            TeamPickerDialog(
                team = team,
                onChoose = { teamId ->
                    onAction(UserAction.ChooseTeam(teamId))
                    pickingTeam = false
                },
                onManage = {
                    pickingTeam = false
                    onAction(UserAction.OpenTeams)
                },
                onDismiss = { pickingTeam = false },
            )
        }
        if (sharingLog) {
            ShareLogDialog(
                onShare = {
                    sharingLog = false
                    onAction(UserAction.ShareLog)
                },
                onDismiss = { sharingLog = false },
            )
        }
        if (confirmingLogout) {
            InlineDialog(
                onDismissRequest = { confirmingLogout = false },
                title = { Text(stringResource(R.string.menu_logout_title)) },
                text = { Text(stringResource(R.string.menu_logout_text)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmingLogout = false
                            onAction(UserAction.LogOut)
                        },
                        modifier = Modifier.testTag(TestTags.MENU_LOGOUT_CONFIRM).focusRing(),
                    ) {
                        Text(stringResource(R.string.menu_logout_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { confirmingLogout = false },
                        modifier = Modifier.focusRing(),
                    ) { Text(stringResource(R.string.menu_logout_dismiss)) }
                },
            )
        }
    }
}

/** An entry for something that isn't built yet: visible, disabled, labelled. */
@Composable
private fun ComingSoon(label: Int) {
    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.menu_coming_soon, stringResource(label)))
    }
}

/**
 * The format to search (opens the picker), its team when it takes one (opens the team picker) and
 * Start battle; while searching, the format and Cancel.
 */
@Composable
private fun SearchControl(
    state: MenuUiState,
    onAction: (UserAction) -> Unit,
    onOpenPicker: () -> Unit,
    onOpenTeamPicker: () -> Unit,
) {
    when (val search = state.search) {
        is SearchState.Idle -> {
            search.error?.let {
                Text(
                    searchErrorText(it),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(TestTags.MENU_SEARCH_ERROR),
                )
            }
            FormatRow(state.picker.selected, onOpenPicker, Modifier.fillMaxWidth())
            state.team?.let { TeamRow(it, onOpenTeamPicker, Modifier.fillMaxWidth()) }
            Button(
                onClick = { onAction(UserAction.FindBattle) },
                enabled = state.canStart,
                modifier = Modifier.fillMaxWidth().testTag(TestTags.MENU_FIND_BATTLE).focusRing(),
            ) {
                Text(stringResource(R.string.menu_start_battle))
            }
        }
        is SearchState.Requested, is SearchState.Searching -> {
            Text(stringResource(R.string.menu_format, search.formatName()))
            CircularProgressIndicator()
            Text(stringResource(R.string.menu_searching), modifier = Modifier.testTag(TestTags.MENU_SEARCHING))
            TextButton(
                onClick = { onAction(UserAction.CancelSearch) },
                modifier = Modifier.testTag(TestTags.MENU_CANCEL_SEARCH).focusRing(),
            ) {
                Text(stringResource(R.string.menu_cancel_search))
            }
        }
    }
}

private fun SearchState.formatName(): String =
    when (this) {
        is SearchState.Requested -> format.name
        is SearchState.Searching -> format.name
        is SearchState.Idle -> ""
    }

@Composable
private fun searchErrorText(error: SearchError): String =
    when (error) {
        is SearchError.Refused -> stringResource(R.string.lobby_error_refused, error.message)
        is SearchError.Interrupted -> stringResource(R.string.lobby_error_interrupted, error.message)
        SearchError.NoResponse -> stringResource(R.string.lobby_error_no_response)
        SearchError.SendFailed -> stringResource(R.string.lobby_error_send_failed)
        SearchError.ConnectionLost -> stringResource(R.string.lobby_error_connection_lost)
    }
