package com.example.thorshowdown.data.diagnostics

import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.LoginFailure
import com.example.thorshowdown.showdown.LoginResult
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticsTrackerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val client = FakeShowdownClient()

    @Test
    fun DiagnosticsTracker_WholeSession_RecordsEachStepInOrder() {
        val lines = DiagnosticSession(folder.root).runAndExport().substringAfter("\n\n").lines()

        val events = lines.filter { it.isNotEmpty() }.map { it.substringAfter("Z ") }
        assertEquals(EXPECTED_SESSION, events.dropLast(1))
        assertEquals("Crashed", events.last().substringBefore(" "))
    }

    @Test
    fun DiagnosticsTracker_LoginRefused_RecordsWhyAndNoLogout() =
        runTest(UnconfinedTestDispatcher()) {
            val log = RecordingLog()
            val repository = newRepository(log)
            repository.loadSavedLogin()
            client.loginResult = LoginResult.Failure(LoginFailure.WrongPassword, "refused")

            repository.login("Alice", "hunter2")

            assertEquals(listOf(DiagnosticEvent.LoginStarted, DiagnosticEvent.LoginFailed(LoginFailure.WrongPassword)), log.events)
        }

    @Test
    fun DiagnosticsTracker_PopupsWhileLoggedOutLoggingInAndIdle_RecordWhatThePlayerWasDoing() =
        runTest(UnconfinedTestDispatcher()) {
            val log = RecordingLog()
            val repository = newRepository(log)
            val gate = CompletableDeferred<Unit>()
            client.loginGate = gate

            client.emit(ShowdownEvent.Popup("x"))
            backgroundScope.launch { repository.login("Alice", "hunter2") }
            client.emit(ShowdownEvent.Popup("x"))
            gate.complete(Unit)
            client.emit(ShowdownEvent.Popup("x"))

            val activities = log.events.filterIsInstance<DiagnosticEvent.ServerMessageReceived>().map { it.activity }
            assertEquals(listOf(PlayerActivity.LoggedOut, PlayerActivity.LoggingIn, PlayerActivity.Idle), activities)
        }

    private fun TestScope.newRepository(log: DiagnosticLog) =
        ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), FakeTeamStore()),
            FakeWebSession(),
            TeamImporter.create(FakePasteFetcher()),
            backgroundScope,
            diagnostics = log,
        )

    private class RecordingLog : DiagnosticLog {
        val events = mutableListOf<DiagnosticEvent>()

        override fun record(event: DiagnosticEvent) {
            events += event
        }

        override suspend fun export(): File? = null
    }

    private companion object {
        /** Follows [DiagnosticSession], step by step. */
        val EXPECTED_SESSION =
            """
            AppStarted
            LoginStarted
            Connected
            LoginSucceeded
            StorageFailed store=Formats operation=Save cause=java.io.IOException
            StorageReset store=Teams cause=androidx.datastore.core.CorruptionException
            SearchChanged step=Requested
            ServerMessageReceived source=Popup activity=Searching
            SearchChanged step=Idle error=Refused
            SearchChanged step=Requested
            SearchChanged step=Searching
            ServerMessageReceived source=Popup activity=Searching
            SearchChanged step=Idle error=Interrupted
            SearchChanged step=Requested
            SearchChanged step=Searching
            BattleOpened battle=1
            SearchChanged step=Idle
            RequestReceived battle=1 kind=TeamPreview correction=false
            RequestReceived battle=1 kind=Move correction=false
            BattleErrorReceived battle=1 kind=UnavailableChoice
            RequestReceived battle=1 kind=Move correction=true
            BattleErrorReceived battle=1 kind=UndoRefused
            RequestReceived battle=1 kind=Switch correction=false
            RequestReceived battle=1 kind=Wait correction=false
            BigErrorReceived battle=1
            ServerMessageReceived source=Popup activity=InBattle
            ServerMessageReceived source=SystemMessage activity=InBattle
            BattleOpened battle=2
            Disconnected closedByClient=false
            Reconnecting attempt=1
            Connected
            ReconnectEnded attempt=1
            BattleRejoined battle=1
            BattleExpired battle=2
            BattleEnded battle=1
            BattleClosed battle=1
            Disconnected closedByClient=true
            LoggedOut
            """.trimIndent().lines()
    }
}
