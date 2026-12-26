package com.example.thorshowdown.data.local

import androidx.datastore.core.CorruptionException
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakeTeamStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LocalDataSourceTest {
    private val credentials = FakeCredentialStore()
    private val formats = FakeFormatPreferences()
    private val teams = FakeTeamStore()
    private val resets = StorageResets()
    private val local = LocalDataSource(credentials, formats, teams, resets)

    @Test
    fun LocalDataSource_EverythingWorks_ReportsNothing() =
        runTest(UnconfinedTestDispatcher()) {
            local.saveLogin(ALICE)
            local.saveRecentFormatIds(FORMATS)
            local.saveTeams(TEAMS)

            assertEquals(ALICE, local.savedLogin())
            assertEquals(FORMATS, local.recentFormatIds())
            assertEquals(TEAMS, local.savedTeams())
            local.forgetLogin()
            assertNull(local.savedLogin())
            assertEquals(emptyList<Report>(), reports())
        }

    @Test
    fun LocalDataSource_ReadsFail_AreTheSameAsNothingSavedAndAreReported() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.loadFailure = FAILURE
            formats.loadFailure = FAILURE
            teams.loadFailure = FAILURE

            assertNull(local.savedLogin())
            assertEquals(emptyList<String>(), local.recentFormatIds())
            assertEquals(SavedTeams(), local.savedTeams())

            assertEquals(StoreKind.entries.map { it to StorageOperation.Read }, reports())
        }

    @Test
    fun LocalDataSource_SavesFail_AreReportedAndDontThrow() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.saveFailure = FAILURE
            formats.saveFailure = FAILURE
            teams.saveFailure = FAILURE

            local.saveLogin(ALICE)
            local.saveRecentFormatIds(FORMATS)
            local.saveTeams(TEAMS)

            assertEquals(StoreKind.entries.map { it to StorageOperation.Save }, reports())
        }

    @Test
    fun LocalDataSource_LoginSaveFails_KeepsThatLoginUntilItsForgotten() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.saved = BOB
            credentials.saveFailure = FAILURE

            local.saveLogin(ALICE)
            assertEquals(ALICE, local.savedLogin())

            local.forgetLogin()
            assertNull(local.savedLogin())
        }

    @Test
    fun LocalDataSource_LoginSaveWorksAfterFailing_ReturnsTheSavedOne() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.saveFailure = FAILURE
            local.saveLogin(ALICE)
            credentials.saveFailure = null

            local.saveLogin(BOB)

            assertEquals(BOB, local.savedLogin())
            assertEquals(BOB, credentials.saved)
        }

    @Test
    fun LocalDataSource_ForgetLoginFails_IsReportedAndDropsTheUnsavedLogin() =
        runTest(UnconfinedTestDispatcher()) {
            credentials.saveFailure = FAILURE
            credentials.clearFailure = FAILURE
            local.saveLogin(ALICE)

            local.forgetLogin()

            assertNull(local.savedLogin())
            assertEquals(listOf(StoreKind.Login to StorageOperation.Save, StoreKind.Login to StorageOperation.Delete), reports())
        }

    @Test
    fun LocalDataSource_SaveTeamsAfterTheyCouldntBeRead_NeverTouchesTheDevice() =
        runTest(UnconfinedTestDispatcher()) {
            teams.saved = TEAMS
            teams.loadFailure = FAILURE
            local.savedTeams()
            teams.loadFailure = null

            local.saveTeams(SavedTeams())
            local.saveTeams(SavedTeams())

            assertEquals(0, teams.saveCalls)
            assertEquals(TEAMS, teams.saved)
            val expected = listOf(StorageOperation.Read, StorageOperation.Save, StorageOperation.Save).map { StoreKind.Teams to it }
            assertEquals(expected, reports())
        }

    @Test
    fun LocalDataSource_FileResetDuringAnOperationThatWorked_ReportsTheResetOnce() =
        runTest(UnconfinedTestDispatcher()) {
            resets.mark(StoreKind.Teams, CORRUPTION)

            local.savedTeams()
            local.savedTeams()
            local.saveTeams(TEAMS)

            val reported = collectFailures().single()
            assertEquals(StoreKind.Teams, reported.store)
            assertEquals(StorageOperation.Reset, reported.operation)
            assertSame(CORRUPTION, reported.cause)
            assertEquals(TEAMS, teams.saved)
        }

    @Test
    fun LocalDataSource_ReplacingTheDamagedFileFails_ReportsOnlyTheReadFailure() =
        runTest(UnconfinedTestDispatcher()) {
            val damaged =
                object : TeamStore {
                    override suspend fun load(): SavedTeams {
                        resets.mark(StoreKind.Teams, CORRUPTION)
                        throw CORRUPTION
                    }

                    override suspend fun save(teams: SavedTeams) = Unit
                }
            val local = LocalDataSource(credentials, formats, damaged, resets)

            local.savedTeams()
            local.saveTeams(TEAMS)

            val expected = listOf(StorageOperation.Read, StorageOperation.Save).map { StoreKind.Teams to it }
            assertEquals(expected, reports(local))
        }

    @Test
    fun LocalDataSource_AnotherStoresReset_IsReportedWithThatStore() =
        runTest(UnconfinedTestDispatcher()) {
            resets.mark(StoreKind.Formats, CORRUPTION)

            local.savedTeams()
            assertEquals(emptyList<Report>(), reports())
            local.recentFormatIds()

            assertEquals(listOf(StoreKind.Formats to StorageOperation.Reset), reports())
        }

    private fun TestScope.collectFailures(from: LocalDataSource = local): List<StorageFailure> {
        val collected = mutableListOf<StorageFailure>()
        backgroundScope.launch { from.failures.toList(collected) }.cancel()
        return collected
    }

    private fun TestScope.reports(from: LocalDataSource = local): List<Report> = collectFailures(from).map { it.store to it.operation }

    private companion object {
        val ALICE = SavedLogin("Alice", "hunter2")
        val BOB = SavedLogin("Bob", "hunter3")
        val FORMATS = listOf("gen9ou")
        val TEAMS = SavedTeams(listOf(SavedTeam("team-1", "Rain", "gen9ou", "Pelipper")))
        val FAILURE = IOException("disk full")
        val CORRUPTION = CorruptionException("damaged")
    }
}

/** A failure without its cause, which is easier to compare. */
private typealias Report = Pair<StoreKind, StorageOperation>
