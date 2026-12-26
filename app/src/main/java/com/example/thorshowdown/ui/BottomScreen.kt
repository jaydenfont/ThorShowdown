package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Display 1 (touch): login, then the main menu, the active rooms, the teams or the battle menu.
 * While the connection is being got back, a banner sits on top and the screen below takes no input:
 * no touch (the scrim) and no buttons ([BlocksInput]), so only the banner's Log out can be reached (#9).
 * A notice ([NoticeBanner]) sits between the two, outside the block, so it can always be dismissed (#11).
 */
@Composable
fun BottomScreen(
    state: BottomUiState,
    onAction: (UserAction) -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        val reconnecting = state.reconnecting
        Column(modifier = Modifier.fillMaxSize()) {
            if (reconnecting != null) ReconnectBanner(reconnecting, onAction)
            state.notice?.let { NoticeBanner(it, onAction) }
            BlocksInput(blocked = reconnecting != null, modifier = Modifier.fillMaxWidth().weight(1f)) {
                Content(state, onAction)
                if (reconnecting != null) DisconnectedScrim()
            }
        }
    }
}

@Composable
private fun Content(
    state: BottomUiState,
    onAction: (UserAction) -> Unit,
) {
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
