package com.example.thorshowdown.data.diagnostics

import androidx.datastore.core.CorruptionException
import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.StorageResets
import com.example.thorshowdown.data.local.StoreKind
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.DefaultShowdownClient
import com.example.thorshowdown.showdown.ShowdownConfig
import com.example.thorshowdown.showdown.SlotChoice
import com.example.thorshowdown.showdown.fakes.FakeLoginApi
import com.example.thorshowdown.showdown.fakes.FakeShowdownServer
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/**
 * One busy session of the real client, Repository and [FileDiagnosticLog] in [directory], full of
 * private values ([SECRETS]): a login, a team, refused, interrupted and matched searches, two battles
 * with errors, messages, storage failures, a reconnect, a logout and a crash.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticSession(
    private val directory: File,
) {
    private val server = FakeShowdownServer().apply { autoLogin(USERNAME) }
    private val formatPreferences = FakeFormatPreferences()
    private val resets = StorageResets()
    private val log =
        FileDiagnosticLog(directory.resolve("diagnostics"), directory.resolve("shared-log"), LogHeader("1.0", true, "AYN", "Thor", "13"))

    private fun TestScope.newRepository(): ShowdownRepository {
        val client = DefaultShowdownClient(ShowdownConfig(), server, FakeLoginApi(ASSERTION, sid = SID), backgroundScope)
        return ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), formatPreferences, FakeTeamStore(), resets),
            FakeWebSession(),
            TeamImporter.create(FakePasteFetcher()),
            backgroundScope,
            diagnostics = log,
        )
    }

    /** Runs the session and returns the exported file's text. */
    fun runAndExport(): String {
        var exported = ""
        runTest(UnconfinedTestDispatcher()) {
            log.record(DiagnosticEvent.AppStarted)
            val repository = newRepository()
            repository.logIn()
            repository.importTeamWithFailingStorage()
            repository.searchUntilMatched()
            repository.playWithErrors()
            loseTheConnection()
            repository.endBothBattlesAndLogOut()
            crash()
            exported = checkNotNull(repository.exportLog()).readText()
        }
        return exported
    }

    private suspend fun ShowdownRepository.logIn() {
        loadSavedLogin()
        login(USERNAME, PASSWORD)
        server.push("|formats|,1|S/V Singles|[Gen 9] OU,e")
    }

    private suspend fun ShowdownRepository.importTeamWithFailingStorage() {
        formatPreferences.saveFailure = IOException(EXCEPTION_MESSAGE)
        selectFormat(OU)
        resets.mark(StoreKind.Teams, CorruptionException(EXCEPTION_MESSAGE))
        importTeam("$NICKNAME (Pelipper) @ $ITEM\nAbility: Drizzle\n- $MOVE", OU)
    }

    private suspend fun ShowdownRepository.searchUntilMatched() {
        startSearch()
        server.push("|popup|$POPUP")
        startSearch()
        server.push(SEARCHING)
        server.push("|popup|$POPUP")
        startSearch()
        server.push(SEARCHING)
        openBattle(ROOM_1)
        server.push(NOT_SEARCHING)
    }

    private suspend fun ShowdownRepository.playWithErrors() {
        server.push(">$ROOM_1\n|request|{\"teamPreview\":true,$SIDE,\"rqid\":1}")
        server.push(">$ROOM_1\n|request|${moveRequest(rqid = 2)}")
        server.push(">$ROOM_1\n|move|p1a: $NICKNAME|$MOVE|p2a: Gengar")
        chooseTurn(ROOM_1, listOf(SlotChoice.Move(1)))
        server.push(">$ROOM_1\n|error|[Unavailable choice] $BATTLE_ERROR")
        server.push(">$ROOM_1\n|request|${moveRequest(rqid = 2, update = true)}")
        chooseTurn(ROOM_1, listOf(SlotChoice.Move(1)))
        undo(ROOM_1)
        server.push(">$ROOM_1\n|error|[Invalid choice] Can't undo: $BATTLE_ERROR")
        server.push(">$ROOM_1\n|request|{\"forceSwitch\":[true],$SIDE,\"rqid\":4}")
        server.push(">$ROOM_1\n|request|{\"wait\":true,$SIDE,\"rqid\":6}")
        server.push(">$ROOM_1\n|bigerror|$BATTLE_ERROR")
        server.push("|popup|$POPUP")
        server.push("|pm| $OPPONENT| $USERNAME|$PRIVATE_MESSAGE")
        server.push("|pm| $USERNAME|~|/error $PRIVATE_MESSAGE")
    }

    private fun TestScope.loseTheConnection() {
        openBattle(ROOM_2)
        server.drop(EXCEPTION_MESSAGE)
        advanceTimeBy(2.seconds)
        runCurrent()
        openBattle(ROOM_1)
        server.push(">$ROOM_2\n|noinit|nonexistent|The room $ROOM_2 does not exist.")
    }

    private suspend fun ShowdownRepository.endBothBattlesAndLogOut() {
        server.push(">$ROOM_1\n|win|$OPPONENT")
        server.push(">$ROOM_1\n|deinit")
        logout()
    }

    private fun crash() {
        CrashRecorder(log, previous = null)
            .uncaughtException(Thread.currentThread(), IllegalStateException(EXCEPTION_MESSAGE, IOException(EXCEPTION_MESSAGE)))
    }

    private fun openBattle(room: String) = server.push(">$room\n|init|battle\n|title|$USERNAME vs. $OPPONENT")

    private fun moveRequest(
        rqid: Int,
        update: Boolean = false,
    ) = "{\"active\":[{\"moves\":[{\"move\":\"$MOVE\",\"id\":\"hurricane\"}]}],$SIDE,\"rqid\":$rqid,\"update\":$update}"

    companion object {
        private const val USERNAME = "SecretUser"
        private const val PASSWORD = "secret-password"
        private const val ASSERTION = "secret-assertion"
        private const val SID = "secret-sid"
        private const val OPPONENT = "SecretOpponent"
        private const val ROOM_1 = "battle-gen9ou-1234567"
        private const val ROOM_2 = "battle-gen9ou-7654321"
        private const val NICKNAME = "SecretNickname"
        private const val ITEM = "Damp Rock"
        private const val MOVE = "Hurricane"
        private const val POPUP = "secret popup text"
        private const val BATTLE_ERROR = "secret battle error text"
        private const val PRIVATE_MESSAGE = "secret private message"
        private const val EXCEPTION_MESSAGE = "secret exception message"
        private const val OU = "gen9ou"
        private const val SEARCHING = "|updatesearch|{\"searching\":[\"$OU\"],\"games\":null}"
        private const val NOT_SEARCHING = "|updatesearch|{\"searching\":[],\"games\":null}"
        private const val SIDE = "\"side\":{\"name\":\"$USERNAME\",\"id\":\"p1\",\"pokemon\":[]}"

        /** Everything private the session uses; none of it may be in the log. */
        val SECRETS =
            listOf(
                USERNAME,
                PASSWORD,
                ASSERTION,
                SID,
                OPPONENT,
                ROOM_1,
                ROOM_2,
                "1234567",
                "7654321",
                NICKNAME,
                "Pelipper",
                ITEM,
                MOVE,
                POPUP,
                BATTLE_ERROR,
                PRIVATE_MESSAGE,
                EXCEPTION_MESSAGE,
                "secret",
            )
    }
}
