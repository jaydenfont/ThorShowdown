package com.example.thorshowdown.ui

import com.example.thorshowdown.data.FormatSupport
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
import com.example.thorshowdown.fakes.FakeShowdownClient.RoomCommand
import com.example.thorshowdown.fakes.FakeShowdownClient.SearchCommand
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeTypeDex
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.fakes.MainDispatcherRule
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class GameViewModelMenuTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val client = FakeShowdownClient()

    /** Where the repository collects client events and runs timers; cancelled after each test. */
    private val eventScope = CoroutineScope(UnconfinedTestDispatcher())

    @After
    fun cancelEventCollection() {
        eventScope.cancel()
    }

    @Test
    fun GameViewModel_LoggedOut_HasNoMenu() {
        val viewModel = newViewModel()

        assertNull(viewModel.bottomState.value.menu)
    }

    @Test
    fun GameViewModel_LoggedInBeforeCatalogue_ShowsIdleMenuWithFormatsLoading() {
        val viewModel = loggedInViewModel()

        assertEquals(
            MenuUiState(search = SearchState.Idle(), picker = FormatPickerUiState(), hasUnfinishedBattle = false),
            viewModel.bottomState.value.menu,
        )
    }

    @Test
    fun GameViewModel_Catalogue_ShowsFormatsBySectionWithSupportAndRandomBattleSelected() =
        runTest {
            val viewModel = loggedInViewModel()

            client.emit(CATALOGUE)

            val expected =
                FormatPickerUiState(
                    selected = RANDOM_BATTLE_OPTION,
                    recent = emptyList(),
                    sections =
                        listOf(
                            FormatSection(FEATURED, listOf(RANDOM_BATTLE_OPTION, OU_OPTION, BLITZ_OPTION)),
                            FormatSection(SV_DOUBLES, listOf(RANDOM_DOUBLES_OPTION)),
                        ),
                )
            assertEquals(
                expected,
                viewModel.bottomState.value.menu
                    ?.picker,
            )
        }

    @Test
    fun GameViewModel_SelectFormat_ShowsItSelectedAndRecent() =
        runTest {
            val viewModel = loggedInViewModel()
            client.emit(CATALOGUE)

            viewModel.onAction(UserAction.SelectFormat(BLITZ.id))

            val picker =
                viewModel.bottomState.value.menu
                    ?.picker
            assertEquals(BLITZ_OPTION, picker?.selected)
            assertEquals(listOf(BLITZ_OPTION), picker?.recent)
        }

    @Test
    fun GameViewModel_FindBattle_SearchesSelectedFormatAndShowsRequested() =
        runTest {
            val viewModel = loggedInViewModel()
            client.emit(CATALOGUE)
            viewModel.onAction(UserAction.SelectFormat(BLITZ.id))

            viewModel.onAction(UserAction.FindBattle)

            assertEquals(SearchCommand.Search(BLITZ.id), client.searchCommands.last())
            assertEquals(
                SearchState.Requested(BLITZ),
                viewModel.bottomState.value.menu
                    ?.search,
            )
        }

    @Test
    fun GameViewModel_FindBattle_SearchesAndShowsRequested() =
        runTest {
            val viewModel = loggedInViewModel()
            client.emit(CATALOGUE)

            viewModel.onAction(UserAction.FindBattle)

            assertEquals(SearchCommand.Search(FORMAT.id), client.searchCommands.last())
            assertEquals(
                SearchState.Requested(FORMAT),
                viewModel.bottomState.value.menu
                    ?.search,
            )
        }

    @Test
    fun GameViewModel_CancelSearch_SendsCancelAndShowsIdle() =
        runTest {
            val viewModel = loggedInViewModel()
            client.emit(CATALOGUE)
            viewModel.onAction(UserAction.FindBattle)

            viewModel.onAction(UserAction.CancelSearch)

            assertEquals(SearchCommand.CancelSearch, client.searchCommands.last())
            assertEquals(
                SearchState.Idle(),
                viewModel.bottomState.value.menu
                    ?.search,
            )
        }

    @Test
    fun GameViewModel_LeaveUnfinishedBattle_ForfeitsThenLeaves() =
        runTest {
            val viewModel = loggedInViewModel()
            startBattle()

            viewModel.onAction(UserAction.LeaveBattle(BATTLE_1))

            assertEquals(listOf(RoomCommand.Forfeit(BATTLE_1), RoomCommand.Leave(BATTLE_1)), client.roomCommands)
        }

    private suspend fun startBattle() {
        client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))
        client.emit(ShowdownEvent.Title(BATTLE_1, BATTLE_TITLE))
    }

    private fun newViewModel(): GameViewModel =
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
        )

    private fun loggedInViewModel(): GameViewModel =
        newViewModel().also { it.onAction(UserAction.LogIn(FakeShowdownClient.USERNAME, PASSWORD)) }

    private companion object {
        const val FEATURED = "Featured Tiers"
        const val SV_DOUBLES = "S/V Doubles"
        val FORMAT = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", FEATURED, presetTeam = true, searchable = true)
        val OU = FormatInfo("gen9ou", "[Gen 9] OU", FEATURED, presetTeam = false, searchable = true)
        val BLITZ = FormatInfo("gen9randombattleblitz", "[Gen 9] Random Battle (Blitz)", FEATURED, presetTeam = true, searchable = true)
        val RANDOM_DOUBLES =
            FormatInfo("gen9randomdoublesbattle", "[Gen 9] Random Doubles Battle", SV_DOUBLES, presetTeam = true, searchable = true)
        val CATALOGUE = ShowdownEvent.Formats(listOf(FORMAT, OU, BLITZ, RANDOM_DOUBLES))
        val RANDOM_BATTLE_OPTION = FormatOption(FORMAT.id, FORMAT.name, FormatSupport.Playable)
        val OU_OPTION = FormatOption(OU.id, OU.name, FormatSupport.Playable)
        val RANDOM_DOUBLES_OPTION = FormatOption(RANDOM_DOUBLES.id, RANDOM_DOUBLES.name, FormatSupport.Playable)
        val BLITZ_OPTION = FormatOption(BLITZ.id, BLITZ.name, FormatSupport.Playable)
        const val PASSWORD = "hunter2"
        const val BATTLE_1 = "battle-gen9randombattle-1"
        const val BATTLE_TITLE = "Alice vs. Bob"
        const val SIDE_ID = "p1"
        const val RAW_JSON = "{}"
    }
}
