package com.example.thorshowdown.ui

import com.example.thorshowdown.data.NoticeContent
import com.example.thorshowdown.data.ShowdownRepository
import com.example.thorshowdown.data.diagnostics.DiagnosticEvent
import com.example.thorshowdown.data.diagnostics.DiagnosticLog
import com.example.thorshowdown.data.local.LocalDataSource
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
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelShareLogTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val client = FakeShowdownClient()
    private val log = FakeDiagnosticLog()

    /** Where the repository collects client events; cancelled after each test. */
    private val eventScope = CoroutineScope(UnconfinedTestDispatcher())

    private val repository =
        ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), FakeTeamStore()),
            FakeWebSession(),
            TeamImporter.create(FakePasteFetcher()),
            eventScope,
            diagnostics = log,
        )

    /** Created in the test, once the main dispatcher is in place. */
    private val viewModel by lazy { GameViewModel(repository, FakeMoveDex(), FakeItemDex(), FakeAbilityDex(), FakeTypeDex()) }

    @After
    fun cancelEventCollection() {
        eventScope.cancel()
    }

    @Test
    fun GameViewModel_ShareLog_OffersTheExportedFileOnce() =
        runTest {
            log.export = File("thorshowdown-log.txt")
            val offered = mutableListOf<File>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.logsToShare.toList(offered) }

            viewModel.onAction(UserAction.ShareLog)

            assertEquals(listOf(File("thorshowdown-log.txt")), offered)
            assertNull(viewModel.bottomState.value.notice)
        }

    @Test
    fun GameViewModel_ShareLogWhenTheExportFails_OffersNothingAndSaysSo() =
        runTest {
            val offered = mutableListOf<File>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.logsToShare.toList(offered) }

            viewModel.onAction(UserAction.ShareLog)

            assertEquals(emptyList<File>(), offered)
            assertEquals(
                NoticeContent.LogNotExported,
                viewModel.bottomState.value.notice
                    ?.content,
            )
        }

    /** Exports [export], or fails when it's null. */
    private class FakeDiagnosticLog : DiagnosticLog {
        var export: File? = null

        override fun record(event: DiagnosticEvent) = Unit

        override suspend fun export(): File? = export
    }
}
