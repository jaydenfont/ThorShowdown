package com.example.thorshowdown.data

import com.example.thorshowdown.data.diagnostics.DiagnosticLog
import com.example.thorshowdown.data.diagnostics.DiagnosticsTracker
import com.example.thorshowdown.data.diagnostics.NoDiagnosticLog
import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.SavedLogin
import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.data.web.WebSession
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.LoginFailure
import com.example.thorshowdown.showdown.LoginResult
import com.example.thorshowdown.showdown.ShowdownClient
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.SlotChoice
import com.example.thorshowdown.teams.ExportTextParser
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.logging.Logger

/**
 * App-scoped single source of truth. Combines the Showdown client and local data.
 * Collects the client's events in [scope] from construction, so none are missed before `connect()`.
 * Teams are imported through [teamImporter] and saved with IDs from [newTeamId]. Technical events go to [diagnostics].
 */
class ShowdownRepository(
    private val client: ShowdownClient,
    private val local: LocalDataSource,
    private val webSession: WebSession,
    teamImporter: TeamImporter,
    scope: CoroutineScope,
    newTeamId: () -> String = { UUID.randomUUID().toString() },
    private val diagnostics: DiagnosticLog = NoDiagnosticLog,
) {
    private val sessionManager = SessionManager(client)

    /** Every battle the user is in, and which one is shown. */
    val sessions: StateFlow<SessionsState> = sessionManager.state

    private val formatCatalog = FormatCatalog(local)

    /** The ladder formats and the one picked. */
    val formats: StateFlow<FormatsState> = formatCatalog.state

    private val matchmaker = Matchmaker(client, scope, formatCatalog::find)

    /** The ladder search, if any. */
    val searchState: StateFlow<SearchState> = matchmaker.state

    private val teamLibrary = TeamLibrary(local, teamImporter, ExportTextParser(), newTeamId)

    /** The saved teams and the team chosen for each format. */
    val teams: StateFlow<SavedTeams> = teamLibrary.state

    private val reconnector = Reconnector(scope)

    /** Whether a dropped connection is being got back; the login stays [LoginState.LoggedIn] meanwhile. */
    val reconnect: StateFlow<ReconnectState> = reconnector.state

    private val roomRejoiner = RoomRejoiner(client) { sessions.value.sessions.keys }

    private val noticeBoard = NoticeBoard()

    /** What the player should read, oldest first; each stays until dismissed. */
    val notices: StateFlow<List<Notice>> = noticeBoard.notices

    private val serverMessages = ServerMessages(noticeBoard)

    private val storageNotices = StorageNotices(noticeBoard)

    private val _loginState = MutableStateFlow<LoginState>(LoginState.Loading)
    val loginState: StateFlow<LoginState> = _loginState.asStateFlow()

    /** Held while a login runs, so overlapping attempts can't race each other. */
    private val loginInProgress = Mutex()

    private val diagnosticsTracker = DiagnosticsTracker(diagnostics, loginState, searchState, reconnect, sessions)

    // Stays below every property: the event collector runs at once, so what it uses must exist by now.
    init {
        // First, so nothing the others cause is missed.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { diagnosticsTracker.followLogin() }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { diagnosticsTracker.followSearch() }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { diagnosticsTracker.followReconnect() }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            client.events.collect { event ->
                diagnosticsTracker.handle(event)
                formatCatalog.handle(event)
                val shownBySearch = matchmaker.handle(event)
                serverMessages.handle(event, shownBySearch)
                sessionManager.handle(event)
                roomRejoiner.handle(event)
                if (event is ShowdownEvent.Disconnected && !event.closedByClient) onConnectionDropped()
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            local.failures.collect { failure ->
                diagnosticsTracker.handle(failure)
                storageNotices.handle(failure)
            }
        }
        scope.launch { formatCatalog.load() }
        scope.launch { teamLibrary.load() }
    }

    /** Reads the saved login so it can be offered; doesn't log in. */
    suspend fun loadSavedLogin() {
        _loginState.value = LoginState.LoggedOut(local.savedLogin()?.username)
    }

    /**
     * Logs in as [username], connecting first if needed. Saves the login when it succeeds.
     * Ignored while another login is running.
     */
    suspend fun login(
        username: String,
        password: String,
    ) {
        if (!loginInProgress.tryLock()) {
            logger.info { "Ignoring login as $username: another login is running" }
            return
        }
        try {
            _loginState.value = LoginState.LoggingIn(username)
            when (val result = connectAndLogin(username, password)) {
                is LoginResult.Success -> onLoggedIn(SavedLogin(username, password), result.username, result.sid)
                is LoginResult.Failure -> onLoginFailed(LoginError(username, result.reason, result.message))
            }
        } finally {
            loginInProgress.unlock()
        }
    }

    /** Logs in with the saved login; stays logged out if there is none. */
    suspend fun loginWithSaved() {
        val saved = local.savedLogin() ?: return
        login(saved.username, saved.password)
    }

    /** Connects (a no-op when already connected), then logs in. A failed connect is a [LoginFailure.Network] failure. */
    private suspend fun connectAndLogin(
        username: String,
        password: String,
    ): LoginResult {
        try {
            client.connect()
        } catch (e: IOException) {
            logger.warning { "Couldn't connect to Showdown: ${e.message}" }
            return LoginResult.Failure(LoginFailure.Network, e.message ?: CONNECT_FAILED_MESSAGE)
        }
        return client.login(username, password)
    }

    /** A refused password makes the saved login for that name useless, so it's forgotten. */
    private suspend fun onLoginFailed(error: LoginError) {
        val saved = local.savedLogin()
        val savedIsRefused = error.reason == LoginFailure.WrongPassword && saved?.username.equals(error.username, ignoreCase = true)
        if (savedIsRefused) local.forgetLogin()
        _loginState.value = LoginState.LoggedOut(saved?.username.takeUnless { savedIsRefused }, error)
    }

    /** Signs the WebView in before reporting the login, so "logged in" means the top screen is ready too. */
    private suspend fun onLoggedIn(
        login: SavedLogin,
        displayName: String,
        sid: String?,
    ) {
        local.saveLogin(login)
        if (sid != null) webSession.signIn(sid) else logger.warning { "Login gave no sid; the top screen will be a spectator" }
        _loginState.value = LoginState.LoggedIn(displayName)
    }

    /** A dropped connection is got back while logged in; before that, the login in progress reports it. */
    private fun onConnectionDropped() {
        if (_loginState.value !is LoginState.LoggedIn) return
        logger.warning { "Connection dropped; reconnecting" }
        reconnector.start { reconnectOnce() }
    }

    /**
     * One reconnect attempt: connect, log in again with the saved login, sign the WebView in again and
     * rejoin every battle. A refused login gives up and logs out; anything else is retried.
     */
    private suspend fun reconnectOnce(): ReconnectOutcome {
        val saved = local.savedLogin() ?: return giveUpReconnecting(error = null)
        return when (val result = connectAndLogin(saved.username, saved.password)) {
            is LoginResult.Success -> {
                onReconnected(result.sid)
                ReconnectOutcome.Reconnected
            }
            is LoginResult.Failure -> onReconnectFailed(LoginError(saved.username, result.reason, result.message))
        }
    }

    private suspend fun onReconnected(sid: String?) {
        if (sid != null) webSession.signIn(sid) else logger.warning { "Reconnect login gave no sid; the top screen keeps its old one" }
        roomRejoiner.rejoin(sessions.value.sessions.keys)
    }

    private suspend fun onReconnectFailed(error: LoginError): ReconnectOutcome =
        when (error.reason) {
            LoginFailure.WrongPassword, LoginFailure.NameTaken -> giveUpReconnecting(error)
            LoginFailure.Network, LoginFailure.Timeout, LoginFailure.NotConnected -> {
                // A half-open connection (connected, login unanswered) is closed so the next attempt starts fresh.
                client.disconnect()
                ReconnectOutcome.Retry
            }
        }

    /** Ends up logged out, like a failed login, with no battles or search left over from the lost connection. */
    private suspend fun giveUpReconnecting(error: LoginError?): ReconnectOutcome {
        noticeBoard.clear()
        matchmaker.reset()
        sessionManager.clear()
        if (error != null) onLoginFailed(error) else _loginState.value = LoginState.LoggedOut(null)
        return ReconnectOutcome.GaveUp
    }

    /**
     * Forgets the saved login, signs the WebView out, closes the connection and drops every battle
     * and search. Battles left unfinished are not forfeited; the server ends them on its own timeout.
     */
    suspend fun logout() {
        noticeBoard.clear()
        reconnector.stop()
        matchmaker.reset()
        sessionManager.clear()
        client.disconnect()
        local.forgetLogin()
        webSession.signOut()
        _loginState.value = LoginState.LoggedOut(null)
    }

    /** Writes a fresh copy of the diagnostic log for sharing. Null, with a notice for the player, if that fails. */
    suspend fun exportLog(): File? {
        val log = diagnostics.export()
        if (log == null) noticeBoard.post(NoticeContent.LogNotExported)
        return log
    }

    /** Removes the notice with [id]; ignored if it's gone. */
    fun dismissNotice(id: Long) = noticeBoard.dismiss(id)

    /** Sends this turn's [actions] (one per active slot, left to right) in battle [roomId] if a choice is awaited. */
    suspend fun chooseTurn(
        roomId: String,
        actions: List<SlotChoice>,
    ) = sessionManager.chooseTurn(roomId, actions)

    /** At team preview in battle [roomId]: brings party [slots] (1-based) in this order, the first one leading. */
    suspend fun chooseTeamOrder(
        roomId: String,
        slots: List<Int>,
    ) = sessionManager.chooseTeamOrder(roomId, slots)

    /** Turns on the battle timer in [roomId]. */
    suspend fun startTimer(roomId: String) = sessionManager.startTimer(roomId)

    /** Takes back the choice sent in battle [roomId], if it can still be taken back. */
    suspend fun undo(roomId: String) = sessionManager.undo(roomId)

    suspend fun forfeit(roomId: String) = sessionManager.forfeit(roomId)

    /** Leaves battle [roomId], forfeiting it first if it isn't over. */
    suspend fun leave(roomId: String) = sessionManager.leave(roomId)

    /** Shows battle [roomId]; doesn't leave or forfeit any other. */
    fun selectRoom(roomId: String) = sessionManager.selectRoom(roomId)

    /** Picks the ladder format to search; see [FormatCatalog.select]. */
    suspend fun selectFormat(formatId: String) = formatCatalog.select(formatId)

    /**
     * Searches the ladder for the picked format, with the team chosen for it unless the format gives
     * teams out. Ignored unless logged in, since Showdown refuses guests, until the catalogue has
     * arrived, and while the format has no team.
     */
    suspend fun startSearch() {
        val format = formats.value.selected
        when {
            _loginState.value !is LoginState.LoggedIn -> logger.info { "Ignoring search: not logged in" }
            format == null -> logger.info { "Ignoring search: no format catalogue yet" }
            format.presetTeam -> matchmaker.start(format, packedTeam = null)
            else -> searchWithTeam(format)
        }
    }

    private suspend fun searchWithTeam(format: FormatInfo) {
        val packedTeam = teamLibrary.packedTeamFor(format.id)
        if (packedTeam == null) {
            logger.info { "Ignoring search for ${format.id}: no team for it" }
            return
        }
        matchmaker.start(format, packedTeam)
    }

    /**
     * Imports [input] (export text or a pokepast.es link) as a team for format [formatId] and chooses it.
     * Refused unless the format is catalogued and players bring their own teams to it.
     */
    suspend fun importTeam(
        input: String,
        formatId: String,
    ): TeamImportResult {
        val format = formatCatalog.find(formatId)
        if (format == null || format.presetTeam) {
            logger.info { "Ignoring team import for '$formatId': the format takes no team" }
            return TeamImportResult.FormatTakesNoTeam
        }
        return teamLibrary.import(input, formatId)
    }

    /** Uses team [teamId] for its format from now on. */
    suspend fun chooseTeam(teamId: String) = teamLibrary.choose(teamId)

    /** Deletes team [teamId]. */
    suspend fun deleteTeam(teamId: String) = teamLibrary.delete(teamId)

    /** Stops the ladder search, if any. */
    suspend fun cancelSearch() = matchmaker.cancel()

    private companion object {
        val logger: Logger = Logger.getLogger(ShowdownRepository::class.java.name)
        const val CONNECT_FAILED_MESSAGE = "Couldn't connect to the Showdown server"
    }
}
