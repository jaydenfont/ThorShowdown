package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Display 1 (touch): login, then the main menu, the active rooms, the teams or the battle menu. */
@Composable
fun BottomScreen(
    state: BottomUiState,
    onAction: (UserAction) -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        val login = state.login
        val menu = state.menu
        val activeRooms = state.activeRooms
        val battle = state.battle
        val teams = state.teams
        when {
            battle != null -> BattleScreen(battle, onAction)
            activeRooms != null -> ActiveRoomsScreen(activeRooms, onAction)
            teams != null -> TeamsScreen(teams, onAction)
            login is LoginUiState.LoggedIn && menu != null -> MenuScreen(login.username, menu, onAction)
            else -> LoginScreen(login, onAction)
        }
    }
}
