package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.SavedLogin
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.LoginFailure
import com.example.thorshowdown.showdown.LoginResult
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ShowdownRepositoryReconnectTest {
    private val client = FakeShowdownClient()
    private val credentials = FakeCredentialStore()
    private val webSession = FakeWebSession()

    @Test
    fun ShowdownRepository_ConnectionDrops_ReportsReconnectingAndStaysLoggedIn() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            client.emit(dropped())

            assertEquals(ReconnectState.Reconnecting(attempt = 1), repository.reconnect.value)
            assertEquals(LoginState.LoggedIn(FakeShowdownClient.USERNAME), repository.loginState.value)
        }

    @Test
    fun ShowdownRepository_ConnectionDrops_ReconnectsAndLogsInWithTheSavedLogin() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            client.emit(dropped())
            waitForAttempt()

            assertEquals(2, client.connectCount)
            assertEquals(FakeShowdownClient.Login(FakeShowdownClient.USERNAME, PASSWORD), client.logins.last())
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
        }

    @Test
    fun ShowdownRepository_Reconnected_SignsTheWebViewInAgain() =
        runTest(UnconfinedTestDispatcher()) {
            loggedInRepository()

            client.emit(dropped())
            waitForAttempt()

            assertEquals(listOf(FakeShowdownClient.SID, FakeShowdownClient.SID), webSession.signedInSids)
        }

    @Test
    fun ShowdownRepository_Reconnected_RejoinsEveryBattle() =
        runTest(UnconfinedTestDispatcher()) {
            loggedInRepository()
            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))
            client.emit(ShowdownEvent.RoomInit(BATTLE_2, RoomType.BATTLE))

            client.emit(dropped())
            waitForAttempt()

            assertEquals(listOf(BATTLE_1, BATTLE_2), client.joins)
        }

    @Test
    fun ShowdownRepository_ReconnectFailsOnTheNetwork_RetriesUntilItWorks() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.connectFailure = IOException(NETWORK_LOST)
            client.emit(dropped())
            waitForAttempt()

            client.connectFailure = null
            advanceTimeBy(SECOND_ATTEMPT_DELAY_MS)
            runCurrent()

            assertEquals(ReconnectState.Idle, repository.reconnect.value)
            assertEquals(LoginState.LoggedIn(FakeShowdownClient.USERNAME), repository.loginState.value)
        }

    @Test
    fun ShowdownRepository_ReconnectLoginTimesOut_RetriesOnAFreshConnection() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.loginResult = LoginResult.Failure(LoginFailure.Timeout, TIMED_OUT)
            client.emit(dropped())
            waitForAttempt()

            client.loginResult = LoginResult.Success(FakeShowdownClient.USERNAME, FakeShowdownClient.SID)
            advanceTimeBy(SECOND_ATTEMPT_DELAY_MS)
            runCurrent()

            assertEquals(1, client.disconnects)
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
        }

    @Test
    fun ShowdownRepository_ReconnectPasswordRefused_GivesUpAndLogsOutWithTheError() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))
            client.loginResult = LoginResult.Failure(LoginFailure.WrongPassword, REFUSED)

            client.emit(dropped())
            waitForAttempt()

            val expected =
                LoginState.LoggedOut(
                    savedUsername = null,
                    error = LoginError(FakeShowdownClient.USERNAME, LoginFailure.WrongPassword, REFUSED),
                )
            assertEquals(expected, repository.loginState.value)
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
            assertEquals(SessionsState(), repository.sessions.value)
        }

    @Test
    fun ShowdownRepository_ReconnectNameTaken_GivesUpWithoutRetrying() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.loginResult = LoginResult.Failure(LoginFailure.NameTaken, NAME_TAKEN)

            client.emit(dropped())
            waitForAttempt()
            advanceTimeBy(LONG_WAIT_MS)

            assertEquals(2, client.connectCount)
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
        }

    @Test
    fun ShowdownRepository_LogoutWhileReconnecting_StopsTrying() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(dropped())

            repository.logout()
            advanceTimeBy(LONG_WAIT_MS)

            assertEquals(1, client.connectCount)
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
        }

    @Test
    fun ShowdownRepository_ClosedByTheApp_DoesNotReconnect() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            client.emit(ShowdownEvent.Disconnected(reason = null, closedByClient = true))
            advanceTimeBy(LONG_WAIT_MS)

            assertEquals(1, client.connectCount)
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
        }

    @Test
    fun ShowdownRepository_DropWhileLoggedOut_DoesNotReconnect() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()
            repository.loadSavedLogin()

            client.emit(dropped())
            advanceTimeBy(LONG_WAIT_MS)

            assertEquals(0, client.connectCount)
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
        }

    @Test
    fun ShowdownRepository_ServerListsAnUnknownBattle_JoinsIt() =
        runTest(UnconfinedTestDispatcher()) {
            loggedInRepository()

            client.emit(gamesUpdate(BATTLE_1))

            assertEquals(listOf(BATTLE_1), client.joins)
        }

    @Test
    fun ShowdownRepository_ServerListsAKnownBattle_DoesNotJoinItAgain() =
        runTest(UnconfinedTestDispatcher()) {
            loggedInRepository()
            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

            client.emit(gamesUpdate(BATTLE_1))

            assertEquals(emptyList<String>(), client.joins)
        }

    @Test
    fun ShowdownRepository_ServerListsABattleTwiceBeforeItOpens_JoinsItOnce() =
        runTest(UnconfinedTestDispatcher()) {
            loggedInRepository()

            client.emit(gamesUpdate(BATTLE_1))
            client.emit(gamesUpdate(BATTLE_1))

            assertEquals(listOf(BATTLE_1), client.joins)
        }

    @Test
    fun ShowdownRepository_JoinFailedThenListedAgain_JoinsItAgain() =
        runTest(UnconfinedTestDispatcher()) {
            loggedInRepository()
            client.emit(gamesUpdate(BATTLE_1))

            client.emit(ShowdownEvent.RoomJoinFailed(BATTLE_1, ROOM_GONE))
            client.emit(gamesUpdate(BATTLE_1))

            assertEquals(listOf(BATTLE_1, BATTLE_1), client.joins)
        }

    @Test
    fun ShowdownRepository_JoinSentBeforeADrop_IsSentAgainAfterReconnecting() =
        runTest(UnconfinedTestDispatcher()) {
            loggedInRepository()
            client.emit(gamesUpdate(BATTLE_1))
            client.emit(dropped())
            waitForAttempt()

            client.emit(gamesUpdate(BATTLE_1))

            assertEquals(listOf(BATTLE_1, BATTLE_1), client.joins)
        }

    private suspend fun TestScope.loggedInRepository(): ShowdownRepository {
        val repository = newRepository()
        credentials.saved = SavedLogin(FakeShowdownClient.USERNAME, PASSWORD)
        repository.loginWithSaved()
        return repository
    }

    private fun TestScope.newRepository(): ShowdownRepository =
        ShowdownRepository(
            client,
            LocalDataSource(credentials, FakeFormatPreferences(), FakeTeamStore()),
            webSession,
            TeamImporter.create(FakePasteFetcher()),
            backgroundScope,
        )

    /** Runs the first reconnect attempt, which comes one second after the drop. */
    private fun TestScope.waitForAttempt() {
        advanceTimeBy(FIRST_ATTEMPT_DELAY_MS)
        runCurrent()
    }

    private fun dropped() = ShowdownEvent.Disconnected(reason = NETWORK_LOST, closedByClient = false)

    private fun gamesUpdate(vararg roomIds: String) =
        ShowdownEvent.UpdateSearch(searching = emptyList(), games = roomIds.associateWith { BATTLE_TITLE })

    private companion object {
        const val PASSWORD = "hunter2"
        const val BATTLE_1 = "battle-gen9randombattle-1"
        const val BATTLE_2 = "battle-gen9randombattle-2"
        const val BATTLE_TITLE = "[Gen 9] Random Battle"
        const val NETWORK_LOST = "network lost"
        const val TIMED_OUT = "The server didn't confirm the login in time"
        const val REFUSED = "Login refused; check the password"
        const val NAME_TAKEN = "That name is taken"
        const val ROOM_GONE = "The room does not exist."
        const val FIRST_ATTEMPT_DELAY_MS = 1_001L
        const val SECOND_ATTEMPT_DELAY_MS = 2_001L
        const val LONG_WAIT_MS = 60_000L
    }
}
