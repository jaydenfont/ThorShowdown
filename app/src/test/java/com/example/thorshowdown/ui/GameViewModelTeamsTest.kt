package com.example.thorshowdown.ui

import com.example.thorshowdown.data.FormatSupport
import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.SavedTeam
import com.example.thorshowdown.data.local.SavedTeams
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
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImportError
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GameViewModelTeamsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val client = FakeShowdownClient()
    private val store = FakeTeamStore()
    private var nextId = 0

    /** Where the repository collects client events and runs timers; cancelled after each test. */
    private val eventScope = CoroutineScope(UnconfinedTestDispatcher())

    @After
    fun cancelEventCollection() {
        eventScope.cancel()
    }

    @Test
    fun GameViewModel_PresetTeamFormatPicked_HasNoTeamRowAndCanStart() =
        runTest {
            val viewModel = loggedInViewModel()

            val menu = viewModel.bottomState.value.menu

            assertNull(menu?.team)
            assertEquals(true, menu?.canStart)
        }

    @Test
    fun GameViewModel_OwnTeamFormatWithoutTeams_ShowsEmptyTeamRowAndCannotStart() =
        runTest {
            val viewModel = loggedInViewModel()

            viewModel.onAction(UserAction.SelectFormat(OU.id))

            val menu = viewModel.bottomState.value.menu
            assertEquals(TeamChoiceUiState(chosen = null, options = emptyList()), menu?.team)
            assertEquals(false, menu?.canStart)
        }

    @Test
    fun GameViewModel_OwnTeamFormatWithTeams_ShowsTheChosenOneAndCanStart() =
        runTest {
            store.saved = SavedTeams(listOf(RAIN, SUN, UBERS_TEAM), mapOf(OU.id to SUN.id))
            val viewModel = loggedInViewModel()

            viewModel.onAction(UserAction.SelectFormat(OU.id))

            val menu = viewModel.bottomState.value.menu
            assertEquals(TeamChoiceUiState(chosen = SUN_OPTION, options = listOf(RAIN_OPTION, SUN_OPTION)), menu?.team)
            assertEquals(true, menu?.canStart)
        }

    @Test
    fun GameViewModel_ChooseTeam_ShowsItChosen() =
        runTest {
            store.saved = SavedTeams(listOf(RAIN, SUN), mapOf(OU.id to SUN.id))
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.SelectFormat(OU.id))

            viewModel.onAction(UserAction.ChooseTeam(RAIN.id))

            assertEquals(
                RAIN_OPTION,
                viewModel.bottomState.value.menu
                    ?.team
                    ?.chosen,
            )
        }

    @Test
    fun GameViewModel_OpenTeams_ListsEveryTeamWithItsFormatName() =
        runTest {
            store.saved = SavedTeams(listOf(RAIN, UBERS_TEAM))
            val viewModel = loggedInViewModel()

            viewModel.onAction(UserAction.OpenTeams)

            val expected =
                TeamsUiState(
                    teams =
                        listOf(
                            TeamRowUi(RAIN.id, RAIN.name, OU.name, RAIN.text),
                            TeamRowUi(UBERS_TEAM.id, UBERS_TEAM.name, UBERS.name, UBERS_TEAM.text),
                        ),
                    import = null,
                )
            assertEquals(expected, viewModel.bottomState.value.teams)
            assertNull(viewModel.bottomState.value.menu)
        }

    @Test
    fun GameViewModel_OpenTeamImportWithOwnTeamFormatPicked_ImportsForThatFormat() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.SelectFormat(UBERS.id))
            viewModel.onAction(UserAction.OpenTeams)

            viewModel.onAction(UserAction.OpenTeamImport)

            val import =
                viewModel.bottomState.value.teams
                    ?.import
            assertEquals(UBERS_OPTION, import?.format)
            assertEquals(listOf(FormatSection(FEATURED, listOf(OU_OPTION, UBERS_OPTION))), import?.formats?.sections)
        }

    @Test
    fun GameViewModel_OpenTeamImportWithPresetTeamFormatPicked_ImportsForTheFirstOwnTeamFormat() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenTeams)

            viewModel.onAction(UserAction.OpenTeamImport)

            assertEquals(
                OU_OPTION,
                viewModel.bottomState.value.teams
                    ?.import
                    ?.format,
            )
        }

    @Test
    fun GameViewModel_SelectImportFormatThenImport_SavesTheTeamForThatFormatAndKeepsTheMenuFormat() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenTeams)
            viewModel.onAction(UserAction.OpenTeamImport)

            viewModel.onAction(UserAction.SelectImportFormat(UBERS.id))
            viewModel.onAction(UserAction.ImportTeam(PIKACHU))
            viewModel.onAction(UserAction.Back)

            assertEquals(
                UBERS.id,
                store.saved.teams
                    .single()
                    .formatId,
            )
            assertEquals(RANDOM_BATTLE.id, selectedFormatId(viewModel))
        }

    @Test
    fun GameViewModel_ImportTeamSucceeds_ClosesTheDialogAndListsTheTeam() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenTeams)
            viewModel.onAction(UserAction.OpenTeamImport)

            viewModel.onAction(UserAction.ImportTeam(PIKACHU))

            val teams = viewModel.bottomState.value.teams
            assertNull(teams?.import)
            assertEquals(listOf(TeamRowUi("team-1", "Pikachu", OU.name, PIKACHU)), teams?.teams)
        }

    @Test
    fun GameViewModel_ImportTeamFails_KeepsTheDialogOpenWithTheReason() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenTeams)
            viewModel.onAction(UserAction.OpenTeamImport)

            viewModel.onAction(UserAction.ImportTeam("https://pokepast.es/5c46f9ec443664cb"))

            val import =
                viewModel.bottomState.value.teams
                    ?.import
            assertEquals(TeamImportError.FetchFailed, import?.error)
            assertFalse(import?.importing ?: true)
        }

    @Test
    fun GameViewModel_CloseTeamImport_ClosesTheDialogAndForgetsTheError() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenTeams)
            viewModel.onAction(UserAction.OpenTeamImport)
            viewModel.onAction(UserAction.ImportTeam(""))

            viewModel.onAction(UserAction.CloseTeamImport)
            viewModel.onAction(UserAction.OpenTeamImport)

            assertNull(
                viewModel.bottomState.value.teams
                    ?.import
                    ?.error,
            )
        }

    @Test
    fun GameViewModel_DeleteTeam_RemovesItFromTheList() =
        runTest {
            store.saved = SavedTeams(listOf(RAIN, SUN))
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenTeams)

            viewModel.onAction(UserAction.DeleteTeam(RAIN.id))

            assertEquals(
                listOf(SUN.id),
                viewModel.bottomState.value.teams
                    ?.teams
                    ?.map(TeamRowUi::id),
            )
        }

    @Test
    fun GameViewModel_BackFromTeams_ShowsTheMenu() =
        runTest {
            val viewModel = loggedInViewModel()
            viewModel.onAction(UserAction.OpenTeams)

            viewModel.onAction(UserAction.Back)

            assertNull(viewModel.bottomState.value.teams)
            assertTrue(viewModel.bottomState.value.menu != null)
        }

    private fun selectedFormatId(viewModel: GameViewModel): String? =
        viewModel.bottomState.value.menu
            ?.picker
            ?.selected
            ?.id

    private suspend fun loggedInViewModel(): GameViewModel =
        GameViewModel(
            ShowdownRepository(
                client,
                LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), store),
                FakeWebSession(),
                TeamImporter.create(FakePasteFetcher()),
                eventScope,
                newTeamId = { "team-${++nextId}" },
            ),
            FakeMoveDex(),
            FakeItemDex(),
            FakeAbilityDex(),
            FakeTypeDex(),
        ).also {
            it.onAction(UserAction.LogIn(FakeShowdownClient.USERNAME, PASSWORD))
            client.emit(CATALOGUE)
        }

    private companion object {
        const val PASSWORD = "hunter2"
        const val FEATURED = "Featured Tiers"
        const val PIKACHU = "Pikachu"
        val RANDOM_BATTLE = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", FEATURED, presetTeam = true, searchable = true)
        val OU = FormatInfo("gen9ou", "[Gen 9] OU", FEATURED, presetTeam = false, searchable = true)
        val UBERS = FormatInfo("gen9ubers", "[Gen 9] Ubers", FEATURED, presetTeam = false, searchable = true)
        val FREE_FOR_ALL = FormatInfo("gen9freeforall", "[Gen 9] Free-For-All", FEATURED, presetTeam = false, searchable = true)
        val CATALOGUE = ShowdownEvent.Formats(listOf(RANDOM_BATTLE, OU, UBERS, FREE_FOR_ALL))
        val OU_OPTION = FormatOption(OU.id, OU.name, FormatSupport.Playable)
        val UBERS_OPTION = FormatOption(UBERS.id, UBERS.name, FormatSupport.Playable)
        val RAIN = SavedTeam("rain", "Rain", OU.id, "Pelipper")
        val SUN = SavedTeam("sun", "Sun", OU.id, "Torkoal")
        val UBERS_TEAM = SavedTeam("ubers", "Ubers", UBERS.id, "Koraidon")
        val RAIN_OPTION = TeamOption(RAIN.id, RAIN.name)
        val SUN_OPTION = TeamOption(SUN.id, SUN.name)
    }
}
