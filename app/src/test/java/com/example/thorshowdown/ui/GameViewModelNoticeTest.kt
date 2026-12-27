package com.example.thorshowdown.ui

import com.example.thorshowdown.data.NoticeContent
import com.example.thorshowdown.data.ShowdownRepository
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
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelNoticeTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val client = FakeShowdownClient()

    /** Where the repository collects client events; cancelled after each test. */
    private val eventScope = CoroutineScope(UnconfinedTestDispatcher())

    private val repository =
        ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), FakeTeamStore()),
            FakeWebSession(),
            TeamImporter.create(FakePasteFetcher()),
            eventScope,
        )

    /** Created in the test, once the main dispatcher is in place. */
    private val viewModel by lazy { GameViewModel(repository, FakeMoveDex(), FakeItemDex(), FakeAbilityDex(), FakeTypeDex()) }

    @After
    fun cancelEventCollection() {
        eventScope.cancel()
    }

    @Test
    fun GameViewModel_NoMessages_ShowsNoNotice() {
        assertNull(viewModel.bottomState.value.notice)
    }

    @Test
    fun GameViewModel_MessagesOnEachScreen_ShowsTheOldestAndHowManyWait() =
        runTest {
            assertNull(viewModel.bottomState.value.notice)
            client.emit(ShowdownEvent.Popup("one"))
            assertNotice("one", more = 0)

            logIn()
            client.emit(ShowdownEvent.Popup("two"))
            assertNotNull(viewModel.bottomState.value.menu)
            assertNotice("one", more = 1)

            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))
            client.emit(ShowdownEvent.Popup("three"))
            assertNotNull(viewModel.bottomState.value.battle)
            assertNotice("one", more = 2)
        }

    @Test
    fun GameViewModel_DismissNotice_ShowsTheNextThenNone() =
        runTest {
            logIn()
            client.emit(ShowdownEvent.Popup("one"))
            client.emit(ShowdownEvent.Popup("two"))

            dismissShownNotice()
            assertNotice("two", more = 0)

            dismissShownNotice()
            assertNull(viewModel.bottomState.value.notice)
        }

    private fun logIn() = viewModel.onAction(UserAction.LogIn(FakeShowdownClient.USERNAME, "hunter2"))

    private fun dismissShownNotice() = viewModel.onAction(UserAction.DismissNotice(checkNotNull(viewModel.bottomState.value.notice).id))

    private fun assertNotice(
        text: String,
        more: Int,
    ) {
        val notice = checkNotNull(viewModel.bottomState.value.notice)
        assertEquals(NoticeContent.FromServer(text), notice.content)
        assertEquals(more, notice.more)
    }

    private companion object {
        const val BATTLE_1 = "battle-gen9randombattle-1"
    }
}
