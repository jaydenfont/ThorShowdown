package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.SavedTeam
import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeShowdownClient.SearchCommand
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImportError
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ShowdownRepositoryTeamsTest {
    private val client = FakeShowdownClient()
    private val store = FakeTeamStore()
    private val fetcher = FakePasteFetcher()
    private var nextId = 0

    private suspend fun TestScope.repository(): ShowdownRepository =
        ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), store),
            FakeWebSession(),
            TeamImporter.create(fetcher),
            backgroundScope,
            newTeamId = { "team-${++nextId}" },
        ).also {
            it.login(FakeShowdownClient.USERNAME, PASSWORD)
            client.emit(CATALOGUE)
        }

    @Test
    fun ShowdownRepository_ImportExportText_SavesTheTeamForItsFormatAndChoosesIt() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()

            val result = repository.importTeam(RAIN_TEXT, OU.id)

            val expected = SavedTeam("team-1", "Pelipper, Barraskewda", OU.id, RAIN_TEXT)
            assertEquals(TeamImportResult.Imported(expected), result)
            assertEquals(SavedTeams(listOf(expected), mapOf(OU.id to expected.id)), repository.teams.value)
            assertEquals(repository.teams.value, store.saved)
        }

    @Test
    fun ShowdownRepository_ImportPokePasteLink_NamesTheTeamAfterThePaste() =
        runTest(UnconfinedTestDispatcher()) {
            fetcher.pastes = mapOf(PASTE_ID to """{"title":"Rain","paste":"Pelipper"}""")
            val repository = repository()

            val result = repository.importTeam("https://pokepast.es/$PASTE_ID", OU.id)

            assertEquals(TeamImportResult.Imported(SavedTeam("team-1", "Rain", OU.id, "Pelipper")), result)
        }

    @Test
    fun ShowdownRepository_ImportFails_SavesNothingAndSaysWhy() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()

            val result = repository.importTeam("https://pokepast.es/$PASTE_ID", OU.id)

            assertEquals(TeamImportResult.Failed(TeamImportError.FetchFailed), result)
            assertEquals(SavedTeams(), repository.teams.value)
        }

    @Test
    fun ShowdownRepository_ImportForFormatWithoutOwnTeams_IsRefused() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()

            val results = listOf(RANDOM_BATTLE.id, "gen9notaformat").map { repository.importTeam(RAIN_TEXT, it) }

            assertEquals(listOf(TeamImportResult.FormatTakesNoTeam, TeamImportResult.FormatTakesNoTeam), results)
            assertEquals(SavedTeams(), repository.teams.value)
        }

    @Test
    fun ShowdownRepository_SavedTeams_AreLoadedAtStart() =
        runTest(UnconfinedTestDispatcher()) {
            store.saved = SavedTeams(listOf(SAVED_RAIN), mapOf(OU.id to SAVED_RAIN.id))

            val repository = repository()

            assertEquals(store.saved, repository.teams.value)
        }

    @Test
    fun ShowdownRepository_ChooseTeam_RemembersItForItsFormat() =
        runTest(UnconfinedTestDispatcher()) {
            store.saved = SavedTeams(listOf(SAVED_RAIN, SAVED_SUN), mapOf(OU.id to SAVED_RAIN.id))
            val repository = repository()

            repository.chooseTeam(SAVED_SUN.id)

            assertEquals(mapOf(OU.id to SAVED_SUN.id), repository.teams.value.chosenByFormat)
            assertEquals(repository.teams.value, store.saved)
        }

    @Test
    fun ShowdownRepository_DeleteChosenTeam_RemovesItAndFallsBackToAnother() =
        runTest(UnconfinedTestDispatcher()) {
            store.saved = SavedTeams(listOf(SAVED_RAIN, SAVED_SUN), mapOf(OU.id to SAVED_RAIN.id))
            val repository = repository()

            repository.deleteTeam(SAVED_RAIN.id)

            assertEquals(SavedTeams(listOf(SAVED_SUN)), repository.teams.value)
            assertEquals(SAVED_SUN, repository.teams.value.chosenFor(OU.id))
            assertEquals(repository.teams.value, store.saved)
        }

    @Test
    fun ShowdownRepository_StartSearchForFormatWithChosenTeam_SendsThePackedTeamThenSearches() =
        runTest(UnconfinedTestDispatcher()) {
            store.saved = SavedTeams(listOf(SAVED_RAIN), mapOf(OU.id to SAVED_RAIN.id))
            val repository = repository()
            repository.selectFormat(OU.id)

            repository.startSearch()

            assertEquals(listOf(SearchCommand.UseTeam(RAIN_PACKED), SearchCommand.Search(OU.id)), client.searchCommands)
            assertEquals(SearchState.Requested(OU), repository.searchState.value)
        }

    @Test
    fun ShowdownRepository_StartSearchForFormatWithoutTeam_SendsNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()
            repository.selectFormat(OU.id)

            repository.startSearch()

            assertEquals(emptyList<SearchCommand>(), client.searchCommands)
            assertEquals(SearchState.Idle(), repository.searchState.value)
        }

    private companion object {
        const val PASSWORD = "hunter2"
        const val FEATURED = "Featured Tiers"
        const val PASTE_ID = "5c46f9ec443664cb"
        val RANDOM_BATTLE = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", FEATURED, presetTeam = true, searchable = true)
        val OU = FormatInfo("gen9ou", "[Gen 9] OU", FEATURED, presetTeam = false, searchable = true)
        val CATALOGUE = ShowdownEvent.Formats(listOf(RANDOM_BATTLE, OU))
        const val RAIN_TEXT = "Pelipper @ Damp Rock\nAbility: Drizzle\n- Hurricane\n\nBarraskewda @ Choice Band\n- Liquidation"
        const val RAIN_PACKED = "Pelipper||DampRock|Drizzle|Hurricane|||||||]Barraskewda||ChoiceBand||Liquidation|||||||"
        val SAVED_RAIN = SavedTeam("saved-rain", "Rain", OU.id, RAIN_TEXT)
        val SAVED_SUN = SavedTeam("saved-sun", "Sun", OU.id, "Torkoal @ Heat Rock")
    }
}
