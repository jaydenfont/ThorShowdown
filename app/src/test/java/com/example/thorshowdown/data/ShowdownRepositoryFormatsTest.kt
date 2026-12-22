package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeShowdownClient.SearchCommand
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShowdownRepositoryFormatsTest {
    private val client = FakeShowdownClient()
    private val preferences = FakeFormatPreferences()

    private fun TestScope.repository(): ShowdownRepository =
        ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), preferences, FakeTeamStore()),
            FakeWebSession(),
            TeamImporter.create(FakePasteFetcher()),
            backgroundScope,
        )

    private suspend fun TestScope.loggedInRepository(): ShowdownRepository =
        repository().also { it.login(FakeShowdownClient.USERNAME, PASSWORD) }

    @Test
    fun ShowdownRepository_BeforeCatalogue_HasNoFormatsAndNoneSelected() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()

            val formats = repository.formats.value

            assertNull(formats.formats)
            assertNull(formats.selected)
        }

    @Test
    fun ShowdownRepository_Catalogue_ListsOnlySearchableFormatsInServerOrder() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()

            client.emit(CATALOGUE)

            assertEquals(listOf(RANDOM_BATTLE, OU, BLITZ, UNRATED, RANDOM_DOUBLES), repository.formats.value.formats)
        }

    @Test
    fun ShowdownRepository_CatalogueWithNothingSaved_SelectsRandomBattle() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()

            client.emit(CATALOGUE)

            assertEquals(RANDOM_BATTLE, repository.formats.value.selected)
        }

    @Test
    fun ShowdownRepository_CatalogueWithSavedChoice_SelectsTheSavedFormat() =
        runTest(UnconfinedTestDispatcher()) {
            preferences.saved = listOf(BLITZ.id, RANDOM_BATTLE.id)
            val repository = repository()

            client.emit(CATALOGUE)

            assertEquals(BLITZ, repository.formats.value.selected)
            assertEquals(listOf(BLITZ, RANDOM_BATTLE), repository.formats.value.recent)
        }

    @Test
    fun ShowdownRepository_SavedChoiceNoLongerInCatalogue_SkipsIt() =
        runTest(UnconfinedTestDispatcher()) {
            preferences.saved = listOf(RETIRED_ID, BLITZ.id)
            val repository = repository()

            client.emit(CATALOGUE)

            assertEquals(BLITZ, repository.formats.value.selected)
            assertEquals(listOf(BLITZ), repository.formats.value.recent)
        }

    @Test
    fun ShowdownRepository_SelectFormat_SelectsItAndSavesItFirst() =
        runTest(UnconfinedTestDispatcher()) {
            preferences.saved = listOf(RANDOM_BATTLE.id)
            val repository = repository()
            client.emit(CATALOGUE)

            repository.selectFormat(BLITZ.id)

            assertEquals(BLITZ, repository.formats.value.selected)
            assertEquals(listOf(BLITZ.id, RANDOM_BATTLE.id), preferences.saved)
        }

    @Test
    fun ShowdownRepository_SelectAgain_MovesItToTheFrontWithoutDuplicates() =
        runTest(UnconfinedTestDispatcher()) {
            preferences.saved = listOf(BLITZ.id, RANDOM_BATTLE.id)
            val repository = repository()
            client.emit(CATALOGUE)

            repository.selectFormat(RANDOM_BATTLE.id)

            assertEquals(listOf(RANDOM_BATTLE.id, BLITZ.id), preferences.saved)
        }

    @Test
    fun ShowdownRepository_FourFormatsSelected_KeepsTheThreeMostRecent() =
        runTest(UnconfinedTestDispatcher()) {
            val playable = listOf(RANDOM_BATTLE, BLITZ, UNRATED, LAST_PLAYABLE)
            val repository = repository()
            client.emit(ShowdownEvent.Formats(playable))

            playable.forEach { repository.selectFormat(it.id) }

            assertEquals(listOf(LAST_PLAYABLE, UNRATED, BLITZ), repository.formats.value.recent)
        }

    @Test
    fun ShowdownRepository_SelectUnplayableFormat_IsIgnored() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()
            client.emit(CATALOGUE)

            repository.selectFormat(RANDOM_DOUBLES.id)

            assertEquals(RANDOM_BATTLE, repository.formats.value.selected)
            assertEquals(emptyList<String>(), preferences.saved)
        }

    @Test
    fun ShowdownRepository_Disconnected_KeepsTheCatalogue() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = repository()
            client.emit(CATALOGUE)

            client.emit(ShowdownEvent.Disconnected(reason = null))

            assertEquals(RANDOM_BATTLE, repository.formats.value.selected)
        }

    @Test
    fun ShowdownRepository_StartSearch_SearchesTheSelectedFormat() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(CATALOGUE)
            repository.selectFormat(BLITZ.id)

            repository.startSearch()

            assertEquals(listOf(SearchCommand.UseTeam(null), SearchCommand.Search(BLITZ.id)), client.searchCommands)
            assertEquals(SearchState.Requested(BLITZ), repository.searchState.value)
        }

    @Test
    fun ShowdownRepository_StartSearchBeforeCatalogue_SendsNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            repository.startSearch()

            assertEquals(emptyList<SearchCommand>(), client.searchCommands)
            assertEquals(SearchState.Idle(), repository.searchState.value)
        }

    @Test
    fun ShowdownRepository_ServerSearchingForAnotherCataloguedFormat_IsSearchingForIt() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(CATALOGUE)

            client.emit(ShowdownEvent.UpdateSearch(searching = listOf(UNRATED.id), games = emptyMap()))

            assertEquals(SearchState.Searching(UNRATED), repository.searchState.value)
        }

    private companion object {
        const val PASSWORD = "hunter2"
        const val FEATURED = "Featured Tiers"
        const val SV_SINGLES = "S/V Singles"
        const val SV_DOUBLES = "S/V Doubles"
        const val RETIRED_ID = "gen8randombattle"
        val RANDOM_BATTLE = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", FEATURED, presetTeam = true, searchable = true)
        val OU = FormatInfo("gen9ou", "[Gen 9] OU", FEATURED, presetTeam = false, searchable = true)
        val BLITZ =
            FormatInfo("gen9randombattleblitz", "[Gen 9] Random Battle (Blitz)", SV_SINGLES, presetTeam = true, searchable = true)
        val UNRATED =
            FormatInfo("gen9unratedrandombattle", "[Gen 9] Unrated Random Battle", SV_SINGLES, presetTeam = true, searchable = true)
        val CAP = FormatInfo("gen9cap", "[Gen 9] CAP", SV_SINGLES, presetTeam = false, searchable = false)
        val RANDOM_DOUBLES =
            FormatInfo("gen9randomdoublesbattle", "[Gen 9] Random Doubles Battle", SV_DOUBLES, presetTeam = true, searchable = true)
        val LAST_PLAYABLE =
            FormatInfo("gen9championsrandombattle", "[Gen 9 Champions] Random Battle", SV_SINGLES, presetTeam = true, searchable = true)
        val CATALOGUE = ShowdownEvent.Formats(listOf(RANDOM_BATTLE, OU, BLITZ, UNRATED, CAP, RANDOM_DOUBLES))
    }
}
