package com.example.thorshowdown.ui

import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.fakes.FakeAbilityDex
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakeItemDex
import com.example.thorshowdown.fakes.FakeMoveDex
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeTypeDex
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.fakes.MainDispatcherRule
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class GameViewModelNavigationTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val client = FakeShowdownClient()
    private val eventScope = CoroutineScope(UnconfinedTestDispatcher())

    @After
    fun cancelEventCollection() {
        eventScope.cancel()
    }

    @Test
    fun GameViewModel_BattleInProgress_ShowsTheBattleNotTheMenu() =
        runTest {
            val viewModel = loggedInViewModel()

            startBattle(BATTLE_1)

            assertNotNull(viewModel.bottomState.value.battle)
            assertNull(viewModel.bottomState.value.menu)
        }

    @Test
    fun GameViewModel_OpenMenuInBattle_ShowsMenuAndTopKeepsTheBattle() =
        runTest {
            val viewModel = loggedInViewModel()
            startBattle(BATTLE_1)

            viewModel.onAction(UserAction.OpenMenu)

            assertEquals(
                MenuUiState(SearchState.Idle(), FormatPickerUiState(), hasUnfinishedBattle = true),
                viewModel.bottomState.value.menu,
            )
            assertNull(viewModel.bottomState.value.battle)
            assertEquals(BATTLE_1, viewModel.topState.value.battleRoomId)
        }

    @Test
    fun GameViewModel_BackFromMenu_ReturnsToTheBattle() =
        runTest {
            val viewModel = loggedInViewModel()
            startBattle(BATTLE_1)
            viewModel.onAction(UserAction.OpenMenu)

            viewModel.onAction(UserAction.Back)

            assertNotNull(viewModel.bottomState.value.battle)
            assertNull(viewModel.bottomState.value.menu)
        }

    @Test
    fun GameViewModel_BackFromMenuWithoutBattle_StaysOnTheMenu() {
        val viewModel = loggedInViewModel()

        viewModel.onAction(UserAction.Back)

        assertNotNull(viewModel.bottomState.value.menu)
    }

    @Test
    fun GameViewModel_OpenActiveRooms_ListsEachBattle() =
        runTest {
            val viewModel = loggedInViewModel()
            startBattle(BATTLE_1)
            startBattle(BATTLE_2)

            viewModel.onAction(UserAction.OpenActiveRooms)

            assertEquals(
                listOf(BATTLE_1, BATTLE_2),
                viewModel.bottomState.value.activeRooms
                    ?.rooms
                    ?.map { it.roomId },
            )
            assertNull(viewModel.bottomState.value.menu)
        }

    @Test
    fun GameViewModel_BackFromActiveRooms_ReturnsToTheMenu() {
        val viewModel = loggedInViewModel()
        viewModel.onAction(UserAction.OpenActiveRooms)

        viewModel.onAction(UserAction.Back)

        assertNotNull(viewModel.bottomState.value.menu)
        assertNull(viewModel.bottomState.value.activeRooms)
    }

    @Test
    fun GameViewModel_ShowRoom_ShowsThatBattleOnBothScreens() =
        runTest {
            val viewModel = loggedInViewModel()
            startBattle(BATTLE_1)
            startBattle(BATTLE_2)
            viewModel.onAction(UserAction.OpenActiveRooms)

            viewModel.onAction(UserAction.ShowRoom(BATTLE_1))

            assertEquals(
                BATTLE_TITLE_1,
                viewModel.bottomState.value.battle
                    ?.title,
            )
            assertEquals(BATTLE_1, viewModel.topState.value.battleRoomId)
        }

    @Test
    fun GameViewModel_BattleStartsWhileMenuIsOpen_ShowsTheNewBattle() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenMenu)

            startBattle(BATTLE_1)

            assertNotNull(viewModel.bottomState.value.battle)
            assertNull(viewModel.bottomState.value.menu)
        }

    @Test
    fun GameViewModel_LeaveLastBattle_ReturnsToTheMenu() =
        runTest {
            val viewModel = loggedInViewModel()
            startBattle(BATTLE_1)

            viewModel.onAction(UserAction.LeaveBattle(BATTLE_1))
            client.emit(ShowdownEvent.RoomDeinit(BATTLE_1))

            assertNotNull(viewModel.bottomState.value.menu)
            assertNull(viewModel.bottomState.value.battle)
        }

    @Test
    fun GameViewModel_LeaveFromActiveRooms_StaysOnTheList() =
        runTest {
            val viewModel = loggedInViewModel()
            startBattle(BATTLE_1)
            startBattle(BATTLE_2)
            viewModel.onAction(UserAction.OpenActiveRooms)

            viewModel.onAction(UserAction.LeaveBattle(BATTLE_2))
            client.emit(ShowdownEvent.RoomDeinit(BATTLE_2))

            assertEquals(
                listOf(BATTLE_1),
                viewModel.bottomState.value.activeRooms
                    ?.rooms
                    ?.map { it.roomId },
            )
        }

    @Test
    fun GameViewModel_LogOut_ReturnsToTheLoginScreen() {
        val viewModel = loggedInViewModel()
        viewModel.onAction(UserAction.OpenActiveRooms)

        viewModel.onAction(UserAction.LogOut)

        assertEquals(LoginUiState.Form(username = "", error = null), viewModel.bottomState.value.login)
        assertNull(viewModel.bottomState.value.menu)
        assertNull(viewModel.bottomState.value.activeRooms)
        assertNull(viewModel.topState.value.loggedInUsername)
    }

    @Test
    fun GameViewModel_LogInAfterLogOut_LandsOnTheMenu() {
        val viewModel = loggedInViewModel()
        viewModel.onAction(UserAction.OpenActiveRooms)
        viewModel.onAction(UserAction.LogOut)

        viewModel.onAction(UserAction.LogIn(FakeShowdownClient.USERNAME, PASSWORD))

        assertNotNull(viewModel.bottomState.value.menu)
    }

    private suspend fun startBattle(roomId: String) {
        client.emit(ShowdownEvent.RoomInit(roomId, RoomType.BATTLE))
        client.emit(ShowdownEvent.Title(roomId, if (roomId == BATTLE_1) BATTLE_TITLE_1 else BATTLE_TITLE_2))
    }

    private fun loggedInViewModel(): GameViewModel =
        GameViewModel(
            ShowdownRepository(
                client,
                LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), FakeTeamStore()),
                FakeWebSession(),
                TeamImporter.create(FakePasteFetcher()),
                eventScope,
            ),
            FakeMoveDex(),
            FakeItemDex(),
            FakeAbilityDex(),
            FakeTypeDex(),
        ).also { it.onAction(UserAction.LogIn(FakeShowdownClient.USERNAME, PASSWORD)) }

    private companion object {
        const val PASSWORD = "hunter2"
        const val BATTLE_1 = "battle-gen9randombattle-1"
        const val BATTLE_2 = "battle-gen9randombattle-2"
        const val BATTLE_TITLE_1 = "Alice vs. Bob"
        const val BATTLE_TITLE_2 = "Alice vs. Carol"
    }
}
