package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.BattleErrorKind
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.Choice
import com.example.thorshowdown.showdown.NotConnectedException
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ServerText
import com.example.thorshowdown.showdown.ShowdownClient
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.SlotChoice
import com.example.thorshowdown.showdown.TimeLeft
import com.example.thorshowdown.showdown.toId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.util.logging.Logger

/**
 * Tracks one [BattleSession] per battle room and which room is current, and sends the
 * commands that belong to a room. Fed by [handle]; holds no UI objects.
 */
class SessionManager(
    private val client: ShowdownClient,
) {
    private val mutableState = MutableStateFlow(SessionsState())
    val state: StateFlow<SessionsState> = mutableState.asStateFlow()

    /** Applies one server event. Events that aren't about a known battle room are ignored. */
    fun handle(event: ShowdownEvent) {
        when (event) {
            is ShowdownEvent.RoomInit -> if (event.type == RoomType.BATTLE) startSession(event.roomId)
            is ShowdownEvent.RoomDeinit -> endSession(event.roomId)
            is ShowdownEvent.RoomJoinFailed -> updateSession(event.roomId) { it.expired() }
            is ShowdownEvent.SentChoice -> updateSession(event.roomId) { it.copy(waitingForOpponent = true) }
            is ShowdownEvent.Title -> updateSession(event.roomId) { it.copy(title = event.title) }
            is ShowdownEvent.Request -> updateSession(event.roomId) { it.withRequest(event.request) }
            is ShowdownEvent.Turn -> updateSession(event.roomId) { it.copy(turn = event.number, log = it.log.handle(event)) }
            is ShowdownEvent.BattleError -> onBattleError(event)
            is ShowdownEvent.BigError -> onBigError(event)
            is ShowdownEvent.Win -> updateSession(event.roomId) { it.copy(result = resultFor(it, event.winner)) }
            is ShowdownEvent.Tie -> updateSession(event.roomId) { it.copy(result = BattleResult.Tied) }
            is ShowdownEvent.Inactive -> updateSession(event.roomId) { it.withTimerMessage(event.message) }
            is ShowdownEvent.InactiveOff -> updateSession(event.roomId) { it.copy(timerOn = false, timeLeft = null) }
            is ShowdownEvent.ClearPoke -> updateSession(event.roomId) { it.copy(preview = TeamPreview()) }
            is ShowdownEvent.PreviewPokemon ->
                updateSession(event.roomId) { it.copy(preview = it.preview.with(event.side, event.details)) }
            is ShowdownEvent.TeamPreview -> updateSession(event.roomId) { it.copy(preview = it.preview.copy(count = event.count)) }
            is ShowdownEvent.Generation -> updateSession(event.roomId) { it.copy(generation = event.number) }
            is ShowdownEvent.RuleAnnounced ->
                if (event.rule.startsWith(INVERSE_RULE)) updateSession(event.roomId) { it.copy(inverse = true) }
            else -> addToLog(event)
        }
    }

    private fun onBattleError(error: ShowdownEvent.BattleError) {
        logger.warning { "Battle error in ${error.roomId}: ${error.message}" }
        updateSession(error.roomId) { it.withError(error) }
    }

    private fun onBigError(error: ShowdownEvent.BigError) {
        logger.warning { "Battle warning in ${error.roomId}: ${error.message}" }
        updateSession(error.roomId) { it.copy(serverWarning = ServerText.limited(error.message)) }
    }

    /**
     * Shows [error] with the battle. A refused choice can be made again; a refused undo leaves the choice
     * standing, unless a newer request has arrived since (then it says nothing about that one).
     */
    private fun BattleSession.withError(error: ShowdownEvent.BattleError): BattleSession {
        val withReason = copy(lastError = ServerText.limited(error.message))
        return when (error.kind) {
            BattleErrorKind.InvalidChoice, BattleErrorKind.UnavailableChoice -> withReason.copy(waitingForOpponent = false)
            BattleErrorKind.UndoRefused ->
                if (undo == UndoState.Sent) withReason.copy(waitingForOpponent = true, undo = UndoState.Refused) else withReason
            BattleErrorKind.Other -> withReason
        }
    }

    /**
     * Adds a battle line to its room's log and field; lines for unknown rooms and lines that change
     * neither are dropped quietly.
     */
    private fun addToLog(event: ShowdownEvent) {
        mutableState.update { state ->
            val session = state.sessions[event.roomId] ?: return@update state
            val log = session.log.handle(event)
            val field = session.field.handle(event)
            if (log === session.log && field === session.field) return@update state
            state.copy(sessions = state.sessions + (event.roomId to session.copy(log = log, field = field)))
        }
    }

    /** Forgets every battle without leaving any room; for when the connection is being closed. */
    fun clear() {
        mutableState.value = SessionsState()
    }

    /** Makes [roomId] current; it never leaves or forfeits anything. */
    fun selectRoom(roomId: String) {
        mutableState.update { state ->
            if (roomId in state.sessions) {
                state.copy(currentRoomId = roomId)
            } else {
                logger.info { "Ignoring selection of unknown room $roomId" }
                state
            }
        }
    }

    /**
     * Sends this turn's [actions], one per active slot left to right, if the player has a choice to make
     * in [roomId].
     */
    suspend fun chooseTurn(
        roomId: String,
        actions: List<SlotChoice>,
    ) = choose(roomId, Choice.Actions(actions))

    /** At team preview: brings the Pokémon at [slots] (1-based, team order), the first one leading. */
    suspend fun chooseTeamOrder(
        roomId: String,
        slots: List<Int>,
    ) = choose(roomId, Choice.Team(slots))

    /**
     * Takes back the choice sent for the current request, so the player can choose again.
     * The server only answers if it refuses: `|error|`, which shows as [BattleSession.lastError].
     */
    suspend fun undo(roomId: String) {
        val request = claimUndo(roomId)
        if (request == null) {
            logger.info { "Ignoring undo in $roomId: no choice to take back" }
            return
        }
        val sent = send(roomId) { client.choose(roomId, Choice.Undo, request.rqid) }
        if (!sent) updateSession(roomId) { it.withUndoNotSent() }
    }

    /**
     * Atomically reopens the choice and marks the undo as sent. It's done before sending, so a refusal that
     * arrives straight away finds it. Returns the request being undone, or null if there's no choice to take back.
     */
    private fun claimUndo(roomId: String): BattleRequest? {
        var claimed: BattleRequest? = null
        mutableState.update { state ->
            val session = state.sessions[roomId]?.takeIf { it.canUndo }
            claimed = session?.request
            if (session == null) return@update state
            state.copy(sessions = state.sessions + (roomId to session.copy(undo = UndoState.Sent, waitingForOpponent = false)))
        }
        return claimed
    }

    /** The server never saw the undo, so the choice still stands; unless the undo is no longer the latest news. */
    private fun BattleSession.withUndoNotSent(): BattleSession =
        if (undo == UndoState.Sent) copy(undo = UndoState.None, waitingForOpponent = true) else this

    /** Asks the server to turn the battle timer on; [BattleSession.timerOn] follows its `|inactive|`. */
    suspend fun startTimer(roomId: String) {
        send(roomId) { client.startTimer(roomId) }
    }

    suspend fun forfeit(roomId: String) {
        send(roomId) { client.forfeit(roomId) }
    }

    /**
     * Leaves [roomId], forfeiting first if the battle isn't over. The session goes on `|deinit|`, except
     * for an [BattleResult.Expired] battle: its room is gone from the server, so it's removed straight away.
     */
    suspend fun leave(roomId: String) {
        val result = mutableState.value.sessions[roomId]?.result
        if (result == BattleResult.Expired) {
            endSession(roomId)
            return
        }
        val unfinished = result == null
        if (unfinished && !send(roomId) { client.forfeit(roomId) }) return
        send(roomId) { client.leave(roomId) }
    }

    private suspend fun choose(
        roomId: String,
        choice: Choice,
    ) {
        val rqid = claimChoice(roomId)
        if (rqid == null) {
            logger.info { "Ignoring $choice in $roomId: no choice is awaited" }
            return
        }
        val sent = send(roomId) { client.choose(roomId, choice, rqid) }
        if (!sent) updateSession(roomId) { it.copy(waitingForOpponent = false) }
    }

    /**
     * Atomically marks the session as having chosen, so two quick taps can't both send.
     * Returns the request's rqid, or null if no choice is awaited.
     */
    private fun claimChoice(roomId: String): Int? {
        var rqid: Int? = null
        mutableState.update { state ->
            val session = state.sessions[roomId]
            if (session == null || !session.awaitingChoice) return@update state
            rqid = session.request?.rqid
            state.copy(sessions = state.sessions + (roomId to session.copy(waitingForOpponent = true, lastError = null)))
        }
        return rqid
    }

    /** Runs [command]; a dead connection is logged and recorded on the session. Returns whether it was sent. */
    private suspend fun send(
        roomId: String,
        command: suspend () -> Unit,
    ): Boolean =
        try {
            command()
            true
        } catch (e: IOException) {
            onSendFailed(roomId, e)
        } catch (e: NotConnectedException) {
            onSendFailed(roomId, e)
        }

    private fun onSendFailed(
        roomId: String,
        error: Exception,
    ): Boolean {
        logger.warning { "Command for $roomId failed: ${error.message}" }
        updateSession(roomId) { it.copy(lastError = SEND_FAILED_MESSAGE) }
        return false
    }

    /** The server no longer has this battle: it timed out and ended while we were disconnected. */
    private fun BattleSession.expired(): BattleSession = copy(result = BattleResult.Expired, waitingForOpponent = false)

    /** A corrected request follows the error it corrects, so the reason stays; any other starts afresh. */
    private fun BattleSession.withRequest(request: BattleRequest): BattleSession =
        copy(
            request = request,
            waitingForOpponent = request.wait,
            lastError = lastError.takeIf { request.update },
            undo = UndoState.None,
            serverWarning = null,
        )

    /** Any `|inactive|` means the timer runs; only `Time left` readings (ours) move the countdown. */
    private fun BattleSession.withTimerMessage(message: String): BattleSession =
        copy(timerOn = true, timeLeft = TimeLeft.parse(message) ?: timeLeft)

    /** "Us" is the side named in our requests; Showdown compares names by ID. */
    private fun resultFor(
        session: BattleSession,
        winner: String,
    ): BattleResult {
        val ourName = session.request?.side?.name
        if (ourName == null) logger.warning { "${session.roomId} ended before any request; can't tell who won" }
        return if (ourName != null && toId(ourName) == toId(winner)) BattleResult.Won else BattleResult.Lost
    }

    /**
     * A new battle becomes current. A battle we already have was rejoined: the server replays it from the
     * start, so it's rebuilt from scratch rather than added to, and whichever room was current stays current.
     */
    private fun startSession(roomId: String) {
        mutableState.update { state ->
            val known = state.sessions[roomId]
            if (known == null) {
                SessionsState(state.sessions + (roomId to BattleSession(roomId)), currentRoomId = roomId)
            } else {
                state.copy(sessions = state.sessions + (roomId to BattleSession(roomId, rejoins = known.rejoins + 1)))
            }
        }
        logger.info { "Battle room opened: $roomId" }
    }

    /** Removes [roomId]; if it was current, the most recently created remaining session takes over. */
    private fun endSession(roomId: String) {
        mutableState.update { state ->
            if (roomId !in state.sessions) return@update state
            val remaining = state.sessions - roomId
            val current = if (state.currentRoomId == roomId) remaining.keys.lastOrNull() else state.currentRoomId
            SessionsState(remaining, current)
        }
        logger.info { "Battle room closed: $roomId" }
    }

    private fun updateSession(
        roomId: String,
        change: (BattleSession) -> BattleSession,
    ) {
        mutableState.update { state ->
            val session = state.sessions[roomId]
            if (session == null) {
                logger.fine { "Ignoring event for unknown room $roomId" }
                return@update state
            }
            state.copy(sessions = state.sessions + (roomId to change(session)))
        }
    }

    private companion object {
        val logger: Logger = Logger.getLogger(SessionManager::class.java.name)
        const val INVERSE_RULE = "Inverse Mod"
        const val SEND_FAILED_MESSAGE = "Not connected to Showdown; the command wasn't sent"
    }
}
