package com.example.thorshowdown.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.thorshowdown.data.local.CredentialStore
import com.example.thorshowdown.data.local.DataStoreFormatPreferences
import com.example.thorshowdown.data.local.DataStoreTeamStore
import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.data.local.SavedLogin
import com.example.thorshowdown.data.local.SavedTeams
import com.example.thorshowdown.data.local.StorageOperation
import com.example.thorshowdown.data.local.StorageResets
import com.example.thorshowdown.data.local.StoreKind
import com.example.thorshowdown.data.local.resettingDataStore
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.LoginFailure
import com.example.thorshowdown.showdown.LoginResult
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/** What the player is told, and what still works, when the device's storage fails or a file is damaged. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShowdownRepositoryStorageTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val client = FakeShowdownClient()
    private val credentials = FakeCredentialStore()
    private val formats = FakeFormatPreferences()
    private val teams = FakeTeamStore()

    @Test
    fun ShowdownRepository_ReadsFail_LoggedOutWithNoticesForLoginAndTeamsOnly() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.loadFailure = FAILURE
            formats.loadFailure = FAILURE
            teams.loadFailure = FAILURE
            val repository = newRepository()

            repository.loadSavedLogin()

            assertEquals(LoginState.LoggedOut(null), repository.loginState.value)
            assertEquals(SavedTeams(), repository.teams.value)
            assertEquals(
                setOf(storage(StoreKind.Login, StorageOperation.Read), storage(StoreKind.Teams, StorageOperation.Read)),
                repository.noticeContents().toSet(),
            )
        }

    @Test
    fun ShowdownRepository_LoginCantBeSaved_IsLoggedInAndStillReconnects() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.saveFailure = FAILURE
            val repository = newRepository()

            repository.login(FakeShowdownClient.USERNAME, PASSWORD)
            assertEquals(LoginState.LoggedIn(FakeShowdownClient.USERNAME), repository.loginState.value)
            assertEquals(listOf(storage(StoreKind.Login, StorageOperation.Save)), repository.noticeContents())

            client.emit(ShowdownEvent.Disconnected("network lost", closedByClient = false))
            advanceTimeBy(FIRST_ATTEMPT)
            runCurrent()

            assertEquals(listOf(LOGIN, LOGIN), client.logins)
            assertEquals(ReconnectState.Idle, repository.reconnect.value)
            assertEquals(LoginState.LoggedIn(FakeShowdownClient.USERNAME), repository.loginState.value)
        }

    @Test
    fun ShowdownRepository_LoginCantBeDeletedAtLogout_LogsOutAndSaysSo() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.clearFailure = FAILURE
            val repository = newRepository()
            repository.login(FakeShowdownClient.USERNAME, PASSWORD)

            repository.logout()

            assertEquals(LoginState.LoggedOut(null), repository.loginState.value)
            assertEquals(1, client.disconnects)
            assertEquals(listOf(storage(StoreKind.Login, StorageOperation.Delete)), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_RefusedLoginCantBeDeleted_ShowsTheRefusal() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.saved = SavedLogin(FakeShowdownClient.USERNAME, PASSWORD)
            credentials.clearFailure = FAILURE
            client.loginResult = LoginResult.Failure(LoginFailure.WrongPassword, "refused")
            val repository = newRepository()

            repository.loginWithSaved()

            assertEquals(LoginFailure.WrongPassword, (repository.loginState.value as LoginState.LoggedOut).error?.reason)
            assertEquals(listOf(storage(StoreKind.Login, StorageOperation.Delete)), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_FormatAndTeamCantBeSaved_AreKeptInMemory() =
        runTest(UnconfinedTestDispatcher()) {
            formats.saveFailure = FAILURE
            teams.saveFailure = FAILURE
            val repository = newRepository()
            client.emit(ShowdownEvent.Formats(listOf(OU)))

            repository.selectFormat(OU.id)
            repository.importTeam(TEAM_TEXT, OU.id)

            assertEquals(listOf(OU), repository.formats.value.recent)
            assertEquals(
                TEAM_TEXT,
                repository.teams.value.teams
                    .single()
                    .text,
            )
            assertEquals(
                listOf(storage(StoreKind.Formats, StorageOperation.Save), storage(StoreKind.Teams, StorageOperation.Save)),
                repository.noticeContents(),
            )
        }

    @Test
    fun ShowdownRepository_ImportAfterTeamsCouldntBeRead_KeepsItInMemoryAndTheFileUntouched() =
        runTest(UnconfinedTestDispatcher()) {
            teams.loadFailure = FAILURE
            val repository = newRepository()
            client.emit(ShowdownEvent.Formats(listOf(OU)))

            repository.importTeam(TEAM_TEXT, OU.id)

            assertEquals(1, repository.teams.value.teams.size)
            assertEquals(0, teams.saveCalls)
            assertEquals(
                listOf(storage(StoreKind.Teams, StorageOperation.Read), storage(StoreKind.Teams, StorageOperation.Save)),
                repository.noticeContents(),
            )
        }

    @Test
    fun ShowdownRepository_DamagedFile_GivesOneResetNoticeAndNoneAfterARestart() {
        StoreKind.entries.forEach { damaged ->
            runTest(UnconfinedTestDispatcher()) {
                val files = StoreKind.entries.associateWith { folder.newFolder().resolve("${it.name}.preferences_pb") }
                files.getValue(damaged).writeBytes(JUNK)

                val firstRun = Job(backgroundScope.coroutineContext.job)
                val local = localDataSource(files, CoroutineScope(backgroundScope.coroutineContext + firstRun))
                val repository = newRepository(local, CoroutineScope(backgroundScope.coroutineContext + firstRun))
                repository.loadSavedLogin()
                assertEquals(listOf(storage(damaged, StorageOperation.Reset)), repository.noticeContents())
                // Saving works again: the rule for teams that couldn't be read doesn't apply.
                client.emit(ShowdownEvent.Formats(listOf(OU)))
                repository.importTeam(TEAM_TEXT, OU.id)
                repository.login(FakeShowdownClient.USERNAME, PASSWORD)
                repository.selectFormat(OU.id)
                assertEquals(listOf(storage(damaged, StorageOperation.Reset)), repository.noticeContents())
                firstRun.cancelAndJoin()

                val afterRestart = newRepository(localDataSource(files, backgroundScope), backgroundScope)
                afterRestart.loadSavedLogin()
                client.emit(ShowdownEvent.Formats(listOf(OU)))

                assertEquals(emptyList<NoticeContent>(), afterRestart.noticeContents())
                assertEquals(LoginState.LoggedOut(FakeShowdownClient.USERNAME), afterRestart.loginState.value)
                assertEquals(1, afterRestart.teams.value.teams.size)
                assertEquals(listOf(OU), afterRestart.formats.value.recent)
            }
        }
    }

    @Test
    fun ShowdownRepository_DamagedFileReadBeforeTheRepositoryExists_StillGivesOneNotice() {
        StoreKind.entries.forEach { damaged ->
            runTest(UnconfinedTestDispatcher()) {
                val files = StoreKind.entries.associateWith { folder.newFolder().resolve("${it.name}.preferences_pb") }
                files.getValue(damaged).writeBytes(JUNK)
                val local = localDataSource(files, backgroundScope)
                assertNull(local.savedLogin())
                assertTrue(local.recentFormatIds().isEmpty())
                assertEquals(SavedTeams(), local.savedTeams())

                val repository = newRepository(local, backgroundScope)
                repository.loadSavedLogin()

                assertEquals(listOf(storage(damaged, StorageOperation.Reset)), repository.noticeContents())
            }
        }
    }

    /** The real stores on [files], except the login, which the Keystore can't encrypt on the JVM. */
    private fun localDataSource(
        files: Map<StoreKind, File>,
        scope: CoroutineScope,
    ): LocalDataSource {
        val resets = StorageResets()

        fun store(kind: StoreKind) = resettingDataStore(files.getValue(kind), onReset = { resets.mark(kind, it) }, scope = scope)
        return LocalDataSource(
            PlainCredentialStore(store(StoreKind.Login)),
            DataStoreFormatPreferences(store(StoreKind.Formats)),
            DataStoreTeamStore(store(StoreKind.Teams)),
            resets,
        )
    }

    private fun TestScope.newRepository() = newRepository(LocalDataSource(credentials, formats, teams), backgroundScope)

    private fun newRepository(
        local: LocalDataSource,
        scope: CoroutineScope,
    ) = ShowdownRepository(client, local, FakeWebSession(), TeamImporter.create(FakePasteFetcher()), scope)

    private fun ShowdownRepository.noticeContents(): List<NoticeContent> = notices.value.map { it.content }

    private fun storage(
        store: StoreKind,
        operation: StorageOperation,
    ) = NoticeContent.Storage(store, operation)

    /** Keeps the login unencrypted; for tests only. */
    private class PlainCredentialStore(
        private val dataStore: DataStore<Preferences>,
    ) : CredentialStore {
        override suspend fun load(): SavedLogin? {
            val saved = dataStore.data.first()
            return SavedLogin(saved[USERNAME] ?: return null, saved[PASSWORD_KEY] ?: return null)
        }

        override suspend fun save(login: SavedLogin) {
            dataStore.edit {
                it[USERNAME] = login.username
                it[PASSWORD_KEY] = login.password
            }
        }

        override suspend fun clear() {
            dataStore.edit { it.clear() }
        }
    }

    private companion object {
        const val PASSWORD = "hunter2"
        const val TEAM_TEXT = "Pelipper @ Damp Rock\nAbility: Drizzle\n- Hurricane"
        val LOGIN = FakeShowdownClient.Login(FakeShowdownClient.USERNAME, PASSWORD)
        val OU = FormatInfo("gen9ou", "[Gen 9] OU", "S/V Singles", presetTeam = false, searchable = true)
        val FAILURE = IOException("disk full")

        /** Not valid Protocol Buffers. Junk that happens to parse reads as other data, which nothing can detect. */
        val JUNK = ByteArray(64) { 0xFF.toByte() }
        val FIRST_ATTEMPT = 1.seconds
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD_KEY = stringPreferencesKey("password")
    }
}
