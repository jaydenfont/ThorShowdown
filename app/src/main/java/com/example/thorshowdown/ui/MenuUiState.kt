package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleResult
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.FormatsState
import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.data.SessionsState

/**
 * The main menu: the search control with its format picker, and whether logging out would abandon
 * an unfinished battle.
 */
data class MenuUiState(
    val search: SearchState,
    val picker: FormatPickerUiState,
    val hasUnfinishedBattle: Boolean,
) {
    companion object {
        fun from(
            search: SearchState,
            formats: FormatsState,
            hasUnfinishedBattle: Boolean,
        ) = MenuUiState(search, FormatPickerUiState.from(formats), hasUnfinishedBattle)
    }
}

/** The list of battles the user is in. */
data class ActiveRoomsUiState(
    val rooms: List<RoomRowUi>,
) {
    companion object {
        /** One row per battle, in the order they started. */
        fun from(state: SessionsState): ActiveRoomsUiState = ActiveRoomsUiState(state.sessions.values.map(RoomRowUi::from))
    }
}

/** One row of the active rooms list. */
data class RoomRowUi(
    val roomId: String,
    val title: String?,
    val turn: Int,
    val result: BattleResult?,
) {
    /** Leaving an unfinished battle forfeits it, so it asks first. */
    val finished: Boolean get() = result != null

    companion object {
        fun from(session: BattleSession): RoomRowUi = RoomRowUi(session.roomId, session.title, session.turn, session.result)
    }
}

/** Where the bottom screen is, once logged in. No destination means "the current battle, or the menu if there is none". */
enum class Destination { Menu, ActiveRooms }
