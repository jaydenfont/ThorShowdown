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
import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.data.SessionsState
import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.moves.MoveDex
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.data.names.AbilityDex
import com.example.thorshowdown.data.names.ItemDex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.logging.Logger

/**
 * Top screen (display 0). [loggedInUsername] is null until the native login succeeds;
 * [battleRoomId] is the battle the WebView shows, null when idle.
 */
data class TopUiState(
    val loggedInUsername: String? = null,
    val battleRoomId: String? = null,
)

/**
 * Bottom screen (display 1). Once logged in, exactly one of [menu], [activeRooms] and [battle] is set:
 * what the player is looking at.
 */
data class BottomUiState(
    val login: LoginUiState = LoginUiState.Loading,
    val menu: MenuUiState? = null,
    val activeRooms: ActiveRoomsUiState? = null,
    val battle: BattleUiState? = null,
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

    data object CancelSearch : UserAction

    /** Leave battle [roomId], forfeiting it first if it isn't over. */
    data class LeaveBattle(
        val roomId: String,
    ) : UserAction

    /** Use move [slot] (1-based) in the current battle, Terastallizing first if [terastallize]. */
    data class ChooseMove(
        val slot: Int,
        val terastallize: Boolean,
    ) : UserAction

    /** Switch to party [slot] (1-based) in the current battle. */
    data class SwitchTo(
        val slot: Int,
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

    /** One step back: the active rooms to the menu, the menu to the battle. */
    data object Back : UserAction

    data object LogOut : UserAction
}

/** The bundled lookup tables, as of their latest loads. */
private data class DexNames(
    val moves: Map<String, MoveInfo>,
    val items: Map<String, String>,
    val abilities: Map<String, String>,
)

/** What the bottom screen is set to show, besides the repository's state. */
private data class Look(
    val dex: DexNames,
    val destination: Destination?,
)

private fun dexNames(
    moveDex: MoveDex,
    itemDex: ItemDex,
    abilityDex: AbilityDex,
) = combine(moveDex.moves, itemDex.names, abilityDex.names, ::DexNames)

/** The repository state the menu's search control is built from. */
private data class MenuInputs(
    val search: SearchState,
    val formats: FormatsState,
)

private fun menuInputs(repository: ShowdownRepository) = combine(repository.searchState, repository.formats, ::MenuInputs)

/** Shared by both displays. Turns repository state into per-screen UI state. */
class GameViewModel(
    private val repository: ShowdownRepository,
    moveDex: MoveDex,
    itemDex: ItemDex,
    abilityDex: AbilityDex,
) : ViewModel() {
    /** Set once the user declines the saved login; UI-only, so it lives here and not in the repository. */
    private val useDifferentAccount = MutableStateFlow(false)

    /** Menu or active rooms when the player opened one; null shows the current battle (or the menu when there is none). */
    private val destination = MutableStateFlow<Destination?>(null)

    val topState: StateFlow<TopUiState> =
        combine(repository.loginState, repository.sessions) { login, sessions ->
            val username = (login as? LoginState.LoggedIn)?.username
            TopUiState(loggedInUsername = username, battleRoomId = sessions.currentRoomId.takeIf { username != null })
        }.stateIn(viewModelScope, SharingStarted.Eagerly, TopUiState())

    val bottomState: StateFlow<BottomUiState> =
        combine(
            repository.loginState,
            useDifferentAccount,
            menuInputs(repository),
            repository.sessions,
            combine(dexNames(moveDex, itemDex, abilityDex), destination, ::Look),
        ) { state, declined, menuInputs, sessions, look ->
            val dex = look.dex
            val where = look.destination
            val login = LoginUiState.from(state, declined)
            if (state !is LoginState.LoggedIn) return@combine BottomUiState(login = login)
            val current = sessions.current()
            when {
                where == Destination.ActiveRooms -> BottomUiState(login, activeRooms = ActiveRoomsUiState.from(sessions))
                where == null && current != null ->
                    BottomUiState(login, battle = BattleUiState.from(current, dex.moves, dex.items, dex.abilities))
                else ->
                    BottomUiState(
                        login,
                        menu =
                            MenuUiState.from(
                                menuInputs.search,
                                menuInputs.formats,
                                hasUnfinishedBattle =
                                    sessions.sessions.values.any {
                                        it.result ==
                                            null
                                    },
                            ),
                    )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, BottomUiState())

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
            UserAction.CancelSearch -> viewModelScope.launch { repository.cancelSearch() }
            is UserAction.LeaveBattle -> viewModelScope.launch { repository.leave(action.roomId) }
            is UserAction.ChooseMove -> inCurrentBattle { repository.chooseMove(it, action.slot, action.terastallize) }
            is UserAction.SwitchTo -> inCurrentBattle { repository.switchTo(it, action.slot) }
            UserAction.UndoChoice -> inCurrentBattle { repository.undo(it) }
            UserAction.Forfeit -> inCurrentBattle { repository.forfeit(it) }
            UserAction.StartTimer -> inCurrentBattle { repository.startTimer(it) }
            UserAction.OpenMenu -> destination.value = Destination.Menu
            UserAction.OpenActiveRooms -> destination.value = Destination.ActiveRooms
            is UserAction.ShowRoom -> {
                repository.selectRoom(action.roomId)
                destination.value = null
            }
            UserAction.Back -> destination.update { if (it == Destination.ActiveRooms) Destination.Menu else null }
            UserAction.LogOut -> {
                destination.value = null
                useDifferentAccount.value = false
                viewModelScope.launch { repository.logout() }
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

    companion object {
        private val logger: Logger = Logger.getLogger(GameViewModel::class.java.name)

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ThorShowdownApp
                    GameViewModel(app.repository, app.moveDex, app.itemDex, app.abilityDex)
                }
            }
    }
}
