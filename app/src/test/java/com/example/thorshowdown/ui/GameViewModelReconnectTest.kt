package com.example.thorshowdown.ui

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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GameViewModelReconnectTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val client = FakeShowdownClient()

    /** Where the repository collects client events and reconnects; cancelled after each test. */
    private val eventScope = CoroutineScope(UnconfinedTestDispatcher())

    private val repository =
        ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), FakeTeamStore()),
            FakeWebSession(),
            TeamImporter.create(FakePasteFetcher()),
            eventScope,
        )

    @After
    fun cancelEventCollection() {
        eventScope.cancel()
    }

    @Test
    fun GameViewModel_Connected_ShowsNoReconnectBanner() {
        val viewModel = loggedInViewModel()

        assertNull(viewModel.bottomState.value.reconnecting)
        assertFalse(viewModel.topState.value.reconnecting)
    }

    @Test
    fun GameViewModel_ConnectionDrops_BottomScreenShowsTheBannerWithTheAttempt() =
        runTest {
            val viewModel = loggedInViewModel()

            client.emit(dropped())

            assertEquals(ReconnectingUi(attempt = 1), viewModel.bottomState.value.reconnecting)
        }

    @Test
    fun GameViewModel_ConnectionDropsDuringABattle_KeepsShowingTheBattle() =
        runTest {
            val viewModel = loggedInViewModel()
            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

            client.emit(dropped())

            assertNotNull(viewModel.bottomState.value.battle)
            assertEquals(BATTLE_1, viewModel.topState.value.battleRoomId)
        }

    @Test
    fun GameViewModel_ConnectionDrops_TopScreenSaysReconnecting() =
        runTest {
            val viewModel = loggedInViewModel()

            client.emit(dropped())

            assertTrue(viewModel.topState.value.reconnecting)
        }

    @Test
    fun GameViewModel_BattleRejoined_TopScreenLoadsTheRoomAgain() =
        runTest {
            val viewModel = loggedInViewModel()
            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))
            val before = viewModel.topState.value.battleLoad

            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

            assertEquals(before + 1, viewModel.topState.value.battleLoad)
            assertEquals(BATTLE_1, viewModel.topState.value.battleRoomId)
        }

    private fun loggedInViewModel(): GameViewModel =
        GameViewModel(repository, FakeMoveDex(), FakeItemDex(), FakeAbilityDex(), FakeTypeDex()).also {
            it.onAction(UserAction.LogIn(FakeShowdownClient.USERNAME, PASSWORD))
        }

    private fun dropped() = ShowdownEvent.Disconnected(reason = NETWORK_LOST, closedByClient = false)

    private companion object {
        const val BATTLE_1 = "battle-gen9randombattle-1"
        const val PASSWORD = "hunter2"
        const val NETWORK_LOST = "network lost"
    }
}
