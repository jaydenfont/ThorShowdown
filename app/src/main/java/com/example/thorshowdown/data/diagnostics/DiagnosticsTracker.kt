package com.example.thorshowdown.data.diagnostics

import com.example.thorshowdown.data.LoginState
import com.example.thorshowdown.data.ReconnectState
import com.example.thorshowdown.data.SearchError
import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.data.SessionsState
import com.example.thorshowdown.data.local.StorageFailure
import com.example.thorshowdown.data.local.StorageOperation
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Turns what happens in the app into [DiagnosticEvent]s in [log], so features don't have to: from server
 * events and storage failures ([handle]) and from the repository's states (the `follow` functions, each
 * of which collects until cancelled). A state that only lasts an instant may be missed.
 */
class DiagnosticsTracker(
    private val log: DiagnosticLog,
    private val loginState: StateFlow<LoginState>,
    private val searchState: StateFlow<SearchState>,
    private val reconnect: StateFlow<ReconnectState>,
    private val sessions: StateFlow<SessionsState>,
) {
    /** Room ID → battle number. The room ID itself is never recorded. */
    private val battleNumbers = ConcurrentHashMap<String, Int>()
    private val battlesSeen = AtomicInteger()

    /** Records [event]. Call it before anything else handles the event, so the states still say what the player was doing. */
    fun handle(event: ShowdownEvent) {
        when (event) {
            is ShowdownEvent.Connected -> log.record(DiagnosticEvent.Connected)
            is ShowdownEvent.Disconnected -> log.record(DiagnosticEvent.Disconnected(event.closedByClient))
            is ShowdownEvent.Popup -> onServerMessage(MessageSource.Popup)
            is ShowdownEvent.PrivateMessage -> if (event.fromServer) onServerMessage(MessageSource.SystemMessage)
            is ShowdownEvent.RoomInit -> if (event.type == RoomType.BATTLE) onBattleOpened(event.roomId)
            is ShowdownEvent.Win, is ShowdownEvent.Tie -> inBattle(event) { DiagnosticEvent.BattleEnded(it) }
            is ShowdownEvent.RoomJoinFailed -> inBattle(event) { DiagnosticEvent.BattleExpired(it) }
            is ShowdownEvent.RoomDeinit -> {
                inBattle(event) { DiagnosticEvent.BattleClosed(it) }
                battleNumbers.remove(event.roomId)
            }
            is ShowdownEvent.Request ->
                inBattle(event) { DiagnosticEvent.RequestReceived(it, kindOf(event.request), correction = event.request.update) }
            is ShowdownEvent.BattleError -> inBattle(event) { DiagnosticEvent.BattleErrorReceived(it, event.kind) }
            is ShowdownEvent.BigError -> inBattle(event) { DiagnosticEvent.BigErrorReceived(it) }
            else -> Unit
        }
    }

    /** Records a storage [failure] or reset. */
    fun handle(failure: StorageFailure) {
        val cause = ExceptionName.of(failure.cause)
        log.record(
            if (failure.operation == StorageOperation.Reset) {
                DiagnosticEvent.StorageReset(failure.store, cause)
            } else {
                DiagnosticEvent.StorageFailed(failure.store, failure.operation, cause)
            },
        )
    }

    suspend fun followLogin() {
        var previous: LoginState = LoginState.Loading
        loginState.collect { state ->
            loginEvent(previous, state)?.let(log::record)
            previous = state
        }
    }

    suspend fun followSearch() {
        var previous: SearchState = SearchState.Idle()
        searchState.collect { state ->
            if (state != previous) log.record(searchEvent(state))
            previous = state
        }
    }

    suspend fun followReconnect() {
        var previous: ReconnectState = ReconnectState.Idle
        reconnect.collect { state ->
            reconnectEvent(previous, state)?.let(log::record)
            previous = state
        }
    }

    private fun onServerMessage(source: MessageSource) = log.record(DiagnosticEvent.ServerMessageReceived(source, activity()))

    private fun activity(): PlayerActivity =
        when (loginState.value) {
            LoginState.Loading, is LoginState.LoggedOut -> PlayerActivity.LoggedOut
            is LoginState.LoggingIn -> PlayerActivity.LoggingIn
            is LoginState.LoggedIn ->
                when {
                    searchState.value !is SearchState.Idle -> PlayerActivity.Searching
                    sessions.value.sessions.values
                        .any { it.result == null } -> PlayerActivity.InBattle
                    else -> PlayerActivity.Idle
                }
        }

    private fun onBattleOpened(roomId: String) {
        val known = battleNumbers[roomId]
        if (known != null) {
            log.record(DiagnosticEvent.BattleRejoined(known))
            return
        }
        val number = battlesSeen.incrementAndGet()
        battleNumbers[roomId] = number
        log.record(DiagnosticEvent.BattleOpened(number))
    }

    /** Records what [eventFor] makes of the number of [event]'s battle; nothing if its room isn't a known battle. */
    private fun inBattle(
        event: ShowdownEvent,
        eventFor: (battle: Int) -> DiagnosticEvent,
    ) {
        battleNumbers[event.roomId]?.let { log.record(eventFor(it)) }
    }

    private fun kindOf(request: BattleRequest): RequestKind =
        when {
            request.wait -> RequestKind.Wait
            request.teamPreview -> RequestKind.TeamPreview
            request.forceSwitch.any { it } -> RequestKind.Switch
            else -> RequestKind.Move
        }

    /** Finding out at the start that nobody is logged in isn't a logout, so it's no event. */
    private fun loginEvent(
        previous: LoginState,
        state: LoginState,
    ): DiagnosticEvent? =
        when (state) {
            LoginState.Loading -> null
            is LoginState.LoggingIn -> DiagnosticEvent.LoginStarted
            is LoginState.LoggedIn -> DiagnosticEvent.LoginSucceeded
            is LoginState.LoggedOut ->
                state.error?.let { DiagnosticEvent.LoginFailed(it.reason) }
                    ?: DiagnosticEvent.LoggedOut.takeIf { previous !is LoginState.Loading }
        }

    private fun searchEvent(state: SearchState): DiagnosticEvent =
        when (state) {
            is SearchState.Requested -> DiagnosticEvent.SearchChanged(SearchStep.Requested)
            is SearchState.Searching -> DiagnosticEvent.SearchChanged(SearchStep.Searching)
            is SearchState.Idle -> DiagnosticEvent.SearchChanged(SearchStep.Idle, state.error?.let(::kindOf))
        }

    private fun kindOf(error: SearchError): SearchErrorKind =
        when (error) {
            is SearchError.Refused -> SearchErrorKind.Refused
            is SearchError.Interrupted -> SearchErrorKind.Interrupted
            SearchError.NoResponse -> SearchErrorKind.NoResponse
            SearchError.SendFailed -> SearchErrorKind.SendFailed
            SearchError.ConnectionLost -> SearchErrorKind.ConnectionLost
        }

    private fun reconnectEvent(
        previous: ReconnectState,
        state: ReconnectState,
    ): DiagnosticEvent? =
        when (state) {
            is ReconnectState.Reconnecting -> DiagnosticEvent.Reconnecting(state.attempt)
            ReconnectState.Idle -> (previous as? ReconnectState.Reconnecting)?.let { DiagnosticEvent.ReconnectEnded(it.attempt) }
        }
}
