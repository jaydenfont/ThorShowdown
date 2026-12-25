package com.example.thorshowdown.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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

private val SCREEN_PADDING = 24.dp
private val ITEM_SPACING = 8.dp
private val ROW_PADDING = 12.dp

/** The battles the user is in; tap one to show it, or leave it. */
@Composable
fun ActiveRoomsScreen(
    state: ActiveRoomsUiState,
    onAction: (UserAction) -> Unit,
) {
    var leaving by rememberSaveable { mutableStateOf<String?>(null) }
    DialogHost {
        Column(modifier = Modifier.fillMaxSize().padding(SCREEN_PADDING), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
            Text(stringResource(R.string.menu_active_rooms), style = MaterialTheme.typography.titleMedium)
            if (state.rooms.isEmpty()) {
                Text(stringResource(R.string.active_rooms_empty), modifier = Modifier.weight(1f).testTag(TestTags.ACTIVE_ROOMS_EMPTY))
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                    items(state.rooms, key = { it.roomId }) { room ->
                        RoomRow(
                            room,
                            onShow = { onAction(UserAction.ShowRoom(room.roomId)) },
                            onLeave = { if (room.finished) onAction(UserAction.LeaveBattle(room.roomId)) else leaving = room.roomId },
                        )
                    }
                }
            }
            BackHandler { onAction(UserAction.Back) }
            OutlinedButton(
                onClick = { onAction(UserAction.Back) },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.BATTLE_BACK).focusRing(),
            ) {
                Text(stringResource(R.string.battle_back))
            }
        }
        leaving?.let { roomId ->
            InlineDialog(
                onDismissRequest = { leaving = null },
                title = { Text(stringResource(R.string.active_rooms_leave_title)) },
                text = { Text(stringResource(R.string.battle_forfeit_text)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            leaving = null
                            onAction(UserAction.LeaveBattle(roomId))
                        },
                        modifier = Modifier.testTag(TestTags.ACTIVE_ROOMS_LEAVE_CONFIRM).focusRing(),
                    ) {
                        Text(stringResource(R.string.active_rooms_leave_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { leaving = null },
                        modifier = Modifier.focusRing(),
                    ) { Text(stringResource(R.string.battle_forfeit_dismiss)) }
                },
            )
        }
    }
}

@Composable
private fun RoomRow(
    room: RoomRowUi,
    onShow: () -> Unit,
    onLeave: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .focusRing(
                    MaterialTheme.shapes.medium,
                ).clickable(onClick = onShow)
                .testTag(TestTags.ACTIVE_ROOMS_ROW),
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
    ) {
        Row(modifier = Modifier.padding(ROW_PADDING), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(room.title ?: stringResource(R.string.battle_untitled), style = MaterialTheme.typography.titleSmall)
                Text(roomStatus(room), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onLeave, modifier = Modifier.testTag(TestTags.ACTIVE_ROOMS_LEAVE).focusRing()) {
                Text(stringResource(R.string.battle_leave))
            }
        }
    }
}

@Composable
private fun roomStatus(room: RoomRowUi): String = room.result?.let { resultText(it) } ?: stringResource(R.string.battle_turn, room.turn)
