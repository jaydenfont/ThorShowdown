package com.example.thorshowdown.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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

private val OPTION_PADDING = 8.dp

/** The team a search would use; tapping it opens the team picker. */
@Composable
fun TeamRow(
    team: TeamChoiceUiState,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(onClick = onOpenPicker, modifier = modifier.testTag(TestTags.MENU_TEAM).focusRing()) {
        Text(team.chosen?.let { stringResource(R.string.menu_team, it.name) } ?: stringResource(R.string.menu_team_none))
    }
}

/** The picked format's teams, the chosen one in bold; with none, a way to the Teams screen. */
@Composable
fun BoxScope.TeamPickerDialog(
    team: TeamChoiceUiState,
    onChoose: (teamId: String) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    InlineDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.team_picker_title)) },
        text = {
            if (team.options.isEmpty()) {
                Text(stringResource(R.string.team_picker_empty))
            } else {
                LazyColumn(modifier = Modifier.testTag(TestTags.TEAM_PICKER)) {
                    items(team.options, key = TeamOption::id) { option ->
                        Text(
                            option.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (option.id == team.chosen?.id) FontWeight.Bold else null,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .focusRing(RectangleShape)
                                    .clickable { onChoose(option.id) }
                                    .padding(vertical = OPTION_PADDING)
                                    .testTag(TestTags.TEAM_OPTION_PREFIX + option.id),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.focusRing(),
            ) { Text(stringResource(R.string.team_picker_close)) }
        },
        dismissButton = {
            TextButton(onClick = onManage, modifier = Modifier.testTag(TestTags.TEAM_PICKER_MANAGE).focusRing()) {
                Text(stringResource(R.string.team_picker_manage))
            }
        },
    )
}
