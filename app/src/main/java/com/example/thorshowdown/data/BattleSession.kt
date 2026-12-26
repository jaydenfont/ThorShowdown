package com.example.thorshowdown.data

import com.example.thorshowdown.data.log.BattleLog
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.TimeLeft

/** State of one battle room the user is playing in. */
data class BattleSession(
    val roomId: String,
    /** From `|title|`, e.g. "Alice vs. Bob"; null until it arrives. */
    val title: String? = null,
    /** The latest `|request|`; null before the first one. */
    val request: BattleRequest? = null,
    val turn: Int = 0,
    /** True after we chose, or while the server says there's nothing for us to decide. */
    val waitingForOpponent: Boolean = false,
    /** Why the last choice or command failed; cleared by the next choice or request, but not by a corrected request. */
    val lastError: String? = null,
    /** Set once the battle has ended. The session stays until the player leaves. */
    val result: BattleResult? = null,
    /** Whether the battle timer is running, per the server's `|inactive|` / `|inactiveoff|`. */
    val timerOn: Boolean = false,
    /** Our clock from the latest `Time left` message; null until one arrives and while the timer is off. */
    val timeLeft: TimeLeft? = null,
    /** What has happened in the battle so far, from the server's battle lines. */
    val log: BattleLog = BattleLog(),
    /** Who is in each active position, from the battle lines. */
    val field: BattleField = BattleField(),
    /** Both teams as team preview showed them; empty in formats without team preview. */
    val preview: TeamPreview = TeamPreview(),
    /** How many times the room was rejoined (and rebuilt from the server's replay) after a reconnect. */
    val rejoins: Int = 0,
    /** Where taking back the choice for the current request stands. */
    val undo: UndoState = UndoState.None,
    /** The server's latest `|bigerror|`, e.g. that the battle will soon tie; cleared by the next request. */
    val serverWarning: String? = null,
    /** The generation whose rules the battle uses, from `|gen|`; null until it arrives. */
    val generation: Int? = null,
    /** Whether the Inverse rule swaps weaknesses and resistances. */
    val inverse: Boolean = false,
) {
    /** Whether the player has a choice to make right now. */
    val awaitingChoice: Boolean
        get() = request != null && !request.wait && !waitingForOpponent && result == null

    /** Whether a choice was sent for the current request and can still be taken back. */
    val canUndo: Boolean
        get() = request != null && !request.wait && waitingForOpponent && result == null && undo != UndoState.Refused
}

/** Where taking back a choice stands, for the current request. */
enum class UndoState {
    /** Not asked for, or the request is newer. */
    None,

    /** Asked for; the server only answers if it refuses. */
    Sent,

    /** The server refused, so the choice stands and there's nothing to do until the next request. */
    Refused,
}

/** How a battle ended, from this player's point of view. */
enum class BattleResult {
    Won,
    Lost,
    Tied,
    Expired,
}

/** All battle sessions in creation order, plus the one being shown. */
data class SessionsState(
    val sessions: Map<String, BattleSession> = emptyMap(),
    val currentRoomId: String? = null,
)
