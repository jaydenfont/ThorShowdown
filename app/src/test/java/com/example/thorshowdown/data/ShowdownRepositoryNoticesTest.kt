package com.example.thorshowdown.data

import com.example.thorshowdown.data.local.LocalDataSource
import com.example.thorshowdown.fakes.FakeCredentialStore
import com.example.thorshowdown.fakes.FakeFormatPreferences
import com.example.thorshowdown.fakes.FakePasteFetcher
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeTeamStore
import com.example.thorshowdown.fakes.FakeWebSession
import com.example.thorshowdown.showdown.FormatInfo
import com.example.thorshowdown.showdown.LoginFailure
import com.example.thorshowdown.showdown.LoginResult
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.ShowdownEvent.PrivateMessage.Companion.SYSTEM_SENDER
import com.example.thorshowdown.teams.TeamImporter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ShowdownRepositoryNoticesTest {
    private val client = FakeShowdownClient()

    private fun TestScope.newRepository() =
        ShowdownRepository(
            client,
            LocalDataSource(FakeCredentialStore(), FakeFormatPreferences(), FakeTeamStore()),
            FakeWebSession(),
            TeamImporter.create(FakePasteFetcher()),
            backgroundScope,
        )

    private suspend fun TestScope.loggedInRepository() =
        newRepository().also {
            it.login(FakeShowdownClient.USERNAME, PASSWORD)
            client.emit(ShowdownEvent.Formats(listOf(FORMAT)))
        }

    @Test
    fun ShowdownRepository_PopupWhileIdle_IsANoticeInReadableText() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            client.emit(ShowdownEvent.Popup(HTML_POPUP))

            assertEquals(listOf(NoticeContent.FromServer(HTML_POPUP_SHOWN)), repository.noticeContents())
            assertEquals(SearchState.Idle(), repository.searchState.value)
        }

    @Test
    fun ShowdownRepository_PopupInBattle_IsANotice() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

            client.emit(ShowdownEvent.Popup(POPUP))

            assertEquals(listOf(NoticeContent.FromServer(POPUP)), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_PopupWhileLoggedOut_IsANotice() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()

            client.emit(ShowdownEvent.Popup(POPUP))

            assertEquals(listOf(NoticeContent.FromServer(POPUP)), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_PopupWhileLoggingIn_IsANoticeThatOutlivesTheLogin() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()
            val gate = CompletableDeferred<Unit>()
            client.loginGate = gate
            backgroundScope.launch { repository.login(FakeShowdownClient.USERNAME, PASSWORD) }

            client.emit(ShowdownEvent.Popup(POPUP))
            gate.complete(Unit)

            assertEquals(LoginState.LoggedIn(FakeShowdownClient.USERNAME), repository.loginState.value)
            assertEquals(listOf(NoticeContent.FromServer(POPUP)), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_PopupWithNothingReadable_IsNoNotice() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            client.emit(ShowdownEvent.Popup("|html|<br>"))

            assertEquals(emptyList<NoticeContent>(), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_ServerReplyNamingItselfOnEitherSide_IsANotice() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            client.emit(ShowdownEvent.PrivateMessage(SYSTEM_SENDER, FakeShowdownClient.USERNAME, "/error As sender"))
            client.emit(ShowdownEvent.PrivateMessage(FakeShowdownClient.USERNAME, SYSTEM_SENDER, "/error As receiver"))

            assertEquals(
                listOf(NoticeContent.FromServer("As sender"), NoticeContent.FromServer("As receiver")),
                repository.noticeContents(),
            )
        }

    @Test
    fun ShowdownRepository_MessageFromAPlayer_IsNoNotice() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            client.emit(ShowdownEvent.PrivateMessage(OTHER_PLAYER, FakeShowdownClient.USERNAME, POPUP))

            assertEquals(emptyList<NoticeContent>(), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_MessagesThatEndASearch_AreOnlyTheSearchError() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()

            repository.startSearch()
            client.emit(ShowdownEvent.Popup(HTML_POPUP))
            assertEquals(SearchState.Idle(SearchError.Refused(HTML_POPUP_SHOWN)), repository.searchState.value)

            repository.startSearch()
            client.emit(ShowdownEvent.PrivateMessage(FakeShowdownClient.USERNAME, SYSTEM_SENDER, "/error $POPUP"))
            assertEquals(SearchState.Idle(SearchError.Refused(POPUP)), repository.searchState.value)

            repository.startSearch()
            client.emit(ShowdownEvent.UpdateSearch(listOf(FORMAT.id), emptyMap()))
            client.emit(ShowdownEvent.Popup(HTML_POPUP))
            assertEquals(SearchState.Idle(SearchError.Interrupted(HTML_POPUP_SHOWN)), repository.searchState.value)

            assertEquals(emptyList<NoticeContent>(), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_ServerReplyDuringAConfirmedSearch_IsANoticeAndTheSearchGoesOn() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            repository.startSearch()
            client.emit(ShowdownEvent.UpdateSearch(listOf(FORMAT.id), emptyMap()))

            client.emit(ShowdownEvent.PrivateMessage(FakeShowdownClient.USERNAME, SYSTEM_SENDER, "/error $POPUP"))

            assertEquals(SearchState.Searching(FORMAT), repository.searchState.value)
            assertEquals(listOf(NoticeContent.FromServer(POPUP)), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_DismissNotice_RemovesThatOne() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(ShowdownEvent.Popup("one"))
            client.emit(ShowdownEvent.Popup("two"))

            repository.dismissNotice(
                repository.notices.value
                    .first()
                    .id,
            )

            assertEquals(listOf(NoticeContent.FromServer("two")), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_Logout_ClearsTheNotices() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(ShowdownEvent.Popup(POPUP))

            repository.logout()

            assertEquals(emptyList<NoticeContent>(), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_ReconnectGivesUp_ClearsTheNotices() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = loggedInRepository()
            client.emit(ShowdownEvent.Popup(POPUP))
            client.loginResult = LoginResult.Failure(LoginFailure.WrongPassword, "refused")

            client.emit(ShowdownEvent.Disconnected("network lost", closedByClient = false))
            advanceTimeBy(FIRST_ATTEMPT)
            runCurrent()

            assertEquals(LoginFailure.WrongPassword, (repository.loginState.value as LoginState.LoggedOut).error?.reason)
            assertEquals(emptyList<NoticeContent>(), repository.noticeContents())
        }

    @Test
    fun ShowdownRepository_LogExportFails_IsANoticeAndNoFile() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = newRepository()

            assertNull(repository.exportLog())

            assertEquals(listOf(NoticeContent.LogNotExported), repository.noticeContents())
        }

    private fun ShowdownRepository.noticeContents(): List<NoticeContent> = notices.value.map { it.content }

    private companion object {
        const val PASSWORD = "hunter2"
        const val BATTLE_1 = "battle-gen9randombattle-1"
        const val OTHER_PLAYER = "Bob"
        const val POPUP = "Your battle is currently paused."
        const val HTML_POPUP = "|modal||html|<b>Restarting</b> soon.<br>Finish up."
        const val HTML_POPUP_SHOWN = "Restarting soon.\nFinish up."
        val FORMAT = FormatInfo("gen9randombattle", "[Gen 9] Random Battle", "Featured Tiers", presetTeam = true, searchable = true)
        val FIRST_ATTEMPT = 1.seconds
    }
}
