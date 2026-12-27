package com.example.thorshowdown.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.thorshowdown.ThorShowdownApp
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.FormatsState
import com.example.thorshowdown.data.LoginState
import com.example.thorshowdown.data.Notice
import com.example.thorshowdown.data.ReconnectState
import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.data.SessionsState
import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.TeamImportResult
import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.data.moves.MoveDex
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.data.names.AbilityDex
import com.example.thorshowdown.data.names.ItemDex
import com.example.thorshowdown.data.types.TypeData
import com.example.thorshowdown.data.types.TypeDex
import com.example.thorshowdown.showdown.SlotChoice
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.logging.Logger

/**
 * Top screen (display 0). [loggedInUsername] is null until the native login succeeds;
 * [battleRoomId] is the battle the WebView shows, null when idle. [battleLoad] goes up each time the
 * battle is rejoined after a reconnect, so the WebView loads it again on its own fresh connection.
 */
data class TopUiState(
    val loggedInUsername: String? = null,
    val battleRoomId: String? = null,
    val battleLoad: Int = 0,
    /** True while a dropped connection is being got back. */
    val reconnecting: Boolean = false,
)

/** The bottom screen's "reconnecting" banner: [attempt] is the attempt being waited for or run, from 1. */
data class ReconnectingUi(
    val attempt: Int,
)

/**
 * Bottom screen (display 1). Once logged in, exactly one of [menu], [activeRooms], [teams] and [battle]
 * is set: what the player is looking at.
 */
data class BottomUiState(
    val login: LoginUiState = LoginUiState.Loading,
    val menu: MenuUiState? = null,
    val activeRooms: ActiveRoomsUiState? = null,
    val battle: BattleUiState? = null,
    val teams: TeamsUiState? = null,
    /** Shown over whatever is open while the connection is being got back; null when connected. */
    val reconnecting: ReconnectingUi? = null,
    /** A message to read, on any screen including login; null when there is none. */
    val notice: NoticeUi? = null,
)

/** Everything the user can do from either screen. */
sealed interface UserAction {
    data class LogIn(
        val username: String,
        val password: String,
    ) : UserAction

    /** Log in with the saved login. */
    data object ContinueAsSaved : UserAction

    /** Decline the saved login and show the form. */
    data object UseDifferentAccount : UserAction

    /** Pick ladder format [formatId] for the next search. */
    data class SelectFormat(
        val formatId: String,
    ) : UserAction

    /** Search the ladder for the picked format. */
    data object FindBattle : UserAction

    /** Use team [teamId] for its format from now on. */
    data class ChooseTeam(
        val teamId: String,
    ) : UserAction

    data object OpenTeams : UserAction

    data object OpenTeamImport : UserAction

    /** Import the next team for format [formatId] instead. */
    data class SelectImportFormat(
        val formatId: String,
    ) : UserAction

    /** Import [input] (export text or a pokepast.es link) for the import dialog's format. */
    data class ImportTeam(
        val input: String,
    ) : UserAction

    data object CloseTeamImport : UserAction

    data class DeleteTeam(
        val teamId: String,
    ) : UserAction

    data object CancelSearch : UserAction

    /** Leave battle [roomId], forfeiting it first if it isn't over. */
    data class LeaveBattle(
        val roomId: String,
    ) : UserAction

    /** Send this turn's [actions] in the current battle: one per active slot, left to right. */
    data class ChooseTurn(
        val actions: List<SlotChoice>,
    ) : UserAction

    /** At team preview in the current battle: bring party [slots] (1-based) in this order; the first leads. */
    data class ChooseTeamOrder(
        val slots: List<Int>,
    ) : UserAction

    /** Take back the choice sent in the current battle. */
    data object UndoChoice : UserAction

    /** Forfeit the current battle (it stays open to show the result). */
    data object Forfeit : UserAction

    /** Turn on the battle timer in the current battle. */
    data object StartTimer : UserAction

    data object OpenMenu : UserAction

    data object OpenActiveRooms : UserAction

    /** Show battle [roomId] on both screens. */
    data class ShowRoom(
        val roomId: String,
    ) : UserAction

    /** One step back: the active rooms or the teams to the menu, the menu to the battle. */
    data object Back : UserAction

    data object LogOut : UserAction

    /** Prepare the diagnostic log and offer it to other apps. */
    data object ShareLog : UserAction

    /** Close the notice with [id]. */
    data class DismissNotice(
        val id: Long,
    ) : UserAction
}

/** The bundled lookup tables, as of their latest loads. */
private data class DexNames(
    val moves: Map<String, MoveInfo>,
    val items: Map<String, String>,
    val abilities: Map<String, String>,
    val types: TypeData,
)

/** What the bottom screen is set to show, besides the repository's state. */
private data class Look(
    val dex: DexNames,
    val destination: Destination?,
    val teamImport: TeamImportDraft?,
)

private fun dexNames(
    moveDex: MoveDex,
    itemDex: ItemDex,
    abilityDex: AbilityDex,
    typeDex: TypeDex,
) = combine(moveDex.moves, itemDex.names, abilityDex.names, typeDex.types, ::DexNames)

/** What shows over or instead of the screens: the login, whether its connection is being got back, and the notices. */
private data class Account(
    val login: LoginState,
    val reconnect: ReconnectState,
    val notices: List<Notice>,
)

private fun account(repository: ShowdownRepository) = combine(repository.loginState, repository.reconnect, repository.notices, ::Account)

/** The repository state the menu and the Teams screen are built from. */
private data class MenuInputs(
    val search: SearchState,
    val formats: FormatsState,
    val teams: SavedTeams,
)

private fun menuInputs(repository: ShowdownRepository) = combine(repository.searchState, repository.formats, repository.teams, ::MenuInputs)

/** Shared by both displays. Turns repository state into per-screen UI state. */
class GameViewModel(
    private val repository: ShowdownRepository,
    moveDex: MoveDex,
    itemDex: ItemDex,
    abilityDex: AbilityDex,
    typeDex: TypeDex,
) : ViewModel() {
    /** Set once the user declines the saved login; UI-only, so it lives here and not in the repository. */
    private val useDifferentAccount = MutableStateFlow(false)

    /** Menu, active rooms or teams when the player opened one; null shows the current battle (or the menu when there is none). */
    private val destination = MutableStateFlow<Destination?>(null)

    /** The team import dialog, while it's open. */
    private val teamImport = MutableStateFlow<TeamImportDraft?>(null)

    /** Conflated: only the newest copy exists, so an older one that wasn't shared yet is no use. */
    private val exportedLogs = Channel<File>(Channel.CONFLATED)

    /** Log files the player asked to share, each delivered once; the activity opens the share sheet for them. */
    val logsToShare: Flow<File> = exportedLogs.receiveAsFlow()

    val topState: StateFlow<TopUiState> =
        combine(account(repository), repository.sessions) { account, sessions ->
            val username = (account.login as? LoginState.LoggedIn)?.username
            val current = sessions.current().takeIf { username != null }
            TopUiState(
                loggedInUsername = username,
                battleRoomId = current?.roomId,
                battleLoad = current?.rejoins ?: 0,
                reconnecting = account.reconnect is ReconnectState.Reconnecting,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TopUiState())

    val bottomState: StateFlow<BottomUiState> =
        combine(
            account(repository),
            useDifferentAccount,
            menuInputs(repository),
            repository.sessions,
            combine(dexNames(moveDex, itemDex, abilityDex, typeDex), destination, teamImport, ::Look),
        ) { account, declined, menuInputs, sessions, look ->
            val state = account.login
            val login = LoginUiState.from(state, declined)
            val notice = NoticeUi.from(account.notices)
            if (state !is LoginState.LoggedIn) return@combine BottomUiState(login = login, notice = notice)
            screenFor(login, menuInputs, sessions, look).copy(reconnecting = account.reconnect.toUi(), notice = notice)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, BottomUiState())

    /** What a logged-in player sees: the place they opened, else the current battle, else the menu. */
    private fun screenFor(
        login: LoginUiState,
        menuInputs: MenuInputs,
        sessions: SessionsState,
        look: Look,
    ): BottomUiState {
        val dex = look.dex
        val where = look.destination
        val current = sessions.current()
        return when {
            where == Destination.ActiveRooms -> BottomUiState(login, activeRooms = ActiveRoomsUiState.from(sessions))
            where == Destination.Teams ->
                BottomUiState(login, teams = TeamsUiState.from(menuInputs.teams, menuInputs.formats, look.teamImport))
            where == null && current != null ->
                BottomUiState(login, battle = BattleUiState.from(current, dex.moves, dex.items, dex.abilities, dex.types))
            else ->
                BottomUiState(
                    login,
                    menu =
                        MenuUiState.from(
                            menuInputs.search,
                            menuInputs.formats,
                            menuInputs.teams,
                            hasUnfinishedBattle = sessions.sessions.values.any { it.result == null },
                        ),
                )
        }
    }

    init {
        viewModelScope.launch { repository.loadSavedLogin() }
        viewModelScope.launch { showNewBattles() }
    }

    /** A battle that starts is shown at once, whatever was open. */
    private suspend fun showNewBattles() {
        var known = repository.sessions.value.sessions.keys
        repository.sessions.collect { state ->
            if ((state.sessions.keys - known).isNotEmpty()) destination.value = null
            known = state.sessions.keys
        }
    }

    fun onAction(action: UserAction) {
        when (action) {
            is UserAction.LogIn -> viewModelScope.launch { repository.login(action.username, action.password) }
            UserAction.ContinueAsSaved -> viewModelScope.launch { repository.loginWithSaved() }
            UserAction.UseDifferentAccount -> useDifferentAccount.value = true
            is UserAction.SelectFormat -> viewModelScope.launch { repository.selectFormat(action.formatId) }
            UserAction.FindBattle -> viewModelScope.launch { repository.startSearch() }
            is UserAction.ChooseTeam -> viewModelScope.launch { repository.chooseTeam(action.teamId) }
            UserAction.OpenTeams -> destination.value = Destination.Teams
            UserAction.OpenTeamImport -> teamImport.value = TeamImportDraft()
            is UserAction.SelectImportFormat -> teamImport.update { it?.copy(formatId = action.formatId, error = null) }
            is UserAction.ImportTeam -> importTeam(action.input)
            UserAction.CloseTeamImport -> teamImport.value = null
            is UserAction.DeleteTeam -> viewModelScope.launch { repository.deleteTeam(action.teamId) }
            UserAction.CancelSearch -> viewModelScope.launch { repository.cancelSearch() }
            is UserAction.LeaveBattle -> viewModelScope.launch { repository.leave(action.roomId) }
            is UserAction.ChooseTurn -> inCurrentBattle { repository.chooseTurn(it, action.actions) }
            is UserAction.ChooseTeamOrder -> inCurrentBattle { repository.chooseTeamOrder(it, action.slots) }
            UserAction.UndoChoice -> inCurrentBattle { repository.undo(it) }
            UserAction.Forfeit -> inCurrentBattle { repository.forfeit(it) }
            UserAction.StartTimer -> inCurrentBattle { repository.startTimer(it) }
            UserAction.OpenMenu -> destination.value = Destination.Menu
            UserAction.OpenActiveRooms -> destination.value = Destination.ActiveRooms
            is UserAction.ShowRoom -> {
                repository.selectRoom(action.roomId)
                destination.value = null
            }
            UserAction.Back ->
                destination.update {
                    if (it == Destination.ActiveRooms ||
                        it == Destination.Teams
                    ) {
                        Destination.Menu
                    } else {
                        null
                    }
                }
            UserAction.LogOut -> {
                destination.value = null
                teamImport.value = null
                useDifferentAccount.value = false
                viewModelScope.launch { repository.logout() }
            }
            UserAction.ShareLog -> viewModelScope.launch { repository.exportLog()?.let(exportedLogs::trySend) }
            is UserAction.DismissNotice -> repository.dismissNotice(action.id)
        }
    }

    /**
     * Imports [input] for the import dialog's format. The dialog closes when the team is saved and
     * shows why when it isn't. Ignored while an import runs or before a format can be offered.
     */
    private fun importTeam(input: String) {
        val dialog = bottomState.value.teams?.import
        val formatId = dialog?.format?.id
        if (dialog == null || formatId == null || dialog.importing) {
            logger.info("Ignoring a team import: the import dialog isn't ready")
            return
        }
        teamImport.update { it?.copy(importing = true, error = null) }
        viewModelScope.launch {
            when (val result = repository.importTeam(input, formatId)) {
                is TeamImportResult.Imported -> teamImport.value = null
                is TeamImportResult.Failed -> teamImport.update { it?.copy(importing = false, error = result.error) }
                TeamImportResult.FormatTakesNoTeam -> teamImport.update { it?.copy(importing = false) }
            }
        }
    }

    /** Runs [command] for the battle being shown; logged and ignored when there is none. */
    private fun inCurrentBattle(command: suspend (roomId: String) -> Unit) {
        val roomId = repository.sessions.value.currentRoomId
        if (roomId == null) {
            logger.info("Ignoring a battle action: no battle is shown")
            return
        }
        viewModelScope.launch { command(roomId) }
    }

    private fun SessionsState.current(): BattleSession? = currentRoomId?.let(sessions::get)

    private fun ReconnectState.toUi(): ReconnectingUi? = (this as? ReconnectState.Reconnecting)?.let { ReconnectingUi(it.attempt) }

    companion object {
        private val logger: Logger = Logger.getLogger(GameViewModel::class.java.name)

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ThorShowdownApp
                    GameViewModel(app.repository, app.moveDex, app.itemDex, app.abilityDex, app.typeDex)
                }
            }
    }
}
