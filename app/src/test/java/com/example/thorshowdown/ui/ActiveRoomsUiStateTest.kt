package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleResult
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.SessionsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveRoomsUiStateTest {
    @Test
    fun ActiveRoomsUiState_Sessions_ListsThemInCreationOrderWithTitleAndTurn() {
        val sessions =
            state(BattleSession(ROOM_1, title = "Alice vs. Bob", turn = 3), BattleSession(ROOM_2, title = "Alice vs. Carol", turn = 1))

        val rooms = ActiveRoomsUiState.from(sessions).rooms

        assertEquals(
            listOf(RoomRowUi(ROOM_1, "Alice vs. Bob", 3, result = null), RoomRowUi(ROOM_2, "Alice vs. Carol", 1, result = null)),
            rooms,
        )
    }

    @Test
    fun ActiveRoomsUiState_UnfinishedBattle_NeedsAForfeitConfirmation() {
        val room = ActiveRoomsUiState.from(state(BattleSession(ROOM_1))).rooms.single()

        assertFalse(room.finished)
    }

    @Test
    fun ActiveRoomsUiState_FinishedBattle_ShowsItsResult() {
        val room = ActiveRoomsUiState.from(state(BattleSession(ROOM_1, result = BattleResult.Lost))).rooms.single()

        assertTrue(room.finished)
        assertEquals(BattleResult.Lost, room.result)
    }

    @Test
    fun ActiveRoomsUiState_NoSessions_IsEmpty() {
        assertEquals(emptyList<RoomRowUi>(), ActiveRoomsUiState.from(SessionsState()).rooms)
    }

    private fun state(vararg sessions: BattleSession) = SessionsState(sessions.associateBy { it.roomId }, sessions.last().roomId)

    private companion object {
        const val ROOM_1 = "battle-gen9randombattle-1"
        const val ROOM_2 = "battle-gen9randombattle-2"
    }
}
