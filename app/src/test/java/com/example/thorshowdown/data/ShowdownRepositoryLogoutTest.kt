package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.SavedLogin
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShowdownRepositoryLogoutTest {
    private val client = FakeShowdownClient()
    private val credentials = FakeCredentialStore()
    private val webSession = FakeWebSession()

    private fun TestScope.newRepository(): ShowdownRepository =
        ShowdownRepository(
            client,
            LocalDataSource(credentials, FakeFormatPreferences(), FakeTeamStore()),
            webSession,
            TeamImporter.create(FakePasteFetcher()),
            backgroundScope,
        )

    @Test
    fun ShowdownRepository_Logout_ForgetsTheSavedLogin() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()
            repository.login(FakeShowdownClient.USERNAME, PASSWORD)

            repository.logout()

            assertNull(credentials.saved)
        }

    @Test
    fun ShowdownRepository_Logout_SignsTheWebViewOutAndDisconnects() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()
            repository.login(FakeShowdownClient.USERNAME, PASSWORD)

            repository.logout()

            assertEquals(1, webSession.signOuts)
            assertEquals(1, client.disconnects)
        }

    @Test
    fun ShowdownRepository_Logout_ReportsLoggedOutWithoutASavedName() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()
            repository.login(FakeShowdownClient.USERNAME, PASSWORD)

            repository.logout()

            assertEquals(LoginState.LoggedOut(null), repository.loginState.value)
        }

    @Test
    fun ShowdownRepository_Logout_DropsEveryBattle() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()
            repository.login(FakeShowdownClient.USERNAME, PASSWORD)
            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

            repository.logout()

            assertEquals(SessionsState(), repository.sessions.value)
        }

    @Test
    fun ShowdownRepository_LogoutWhileSearching_EndsTheSearch() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()
            repository.login(FakeShowdownClient.USERNAME, PASSWORD)
            client.emit(ShowdownEvent.Formats(listOf(RANDOM_BATTLE)))
            repository.startSearch()

            repository.logout()

            assertEquals(SearchState.Idle(), repository.searchState.value)
        }

    @Test
    fun ShowdownRepository_LogoutThenLoadSavedLogin_OffersNoAccount() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.saved = SavedLogin(FakeShowdownClient.USERNAME, PASSWORD)
            val repository = newRepository()
            repository.loginWithSaved()

            repository.logout()
            repository.loadSavedLogin()

            assertEquals(LoginState.LoggedOut(null), repository.loginState.value)
        }

    private companion object {
        val RANDOM_BATTLE = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", "Featured Tiers", presetTeam = true, searchable = true)
        const val PASSWORD = "hunter2"
        const val BATTLE_1 = "battle-gen9randombattle-1"
    }
}
