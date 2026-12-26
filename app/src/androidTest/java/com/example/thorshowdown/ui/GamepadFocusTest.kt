package com.example.thorshowdown.ui

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.NoticeContent
import com.example.thorshowdown.data.SearchState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How the bottom screen's dialogs, reconnect block and Back handlers treat the buttons (#9): a dialog
 * keeps focus while it's open and hands it back to its opener when it closes, a blocked screen takes
 * no focus and no Back (and gives the dialog on top its focus back when it lifts), and Back closes the
 * dialog on top before anything behind it, even over another dialog. The notice banner and the Share log
 * dialog (#11) are checked on the real bottom screen.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GamepadFocusTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var dialogOpen by mutableStateOf(false)
    private var innerDialogOpen by mutableStateOf(false)
    private var blocked by mutableStateOf(false)
    private var bottomNotice by mutableStateOf<NoticeUi?>(null)
    private val actions = mutableListOf<UserAction>()
    private var screenBacks = 0
    private lateinit var inputModes: InputModeManager

    @Test
    fun DialogHost_DialogOpenedWithButtons_TakesFocus() {
        showScreen()
        pressOn(OPENER, Key.Enter)

        compose.onNodeWithTag(DIALOG_FIRST).assertIsFocused()
    }

    @Test
    fun DialogHost_DPadPressedEveryWayInDialog_FocusStaysInDialog() {
        showScreen()
        pressOn(OPENER, Key.Enter)

        DIRECTIONS.forEach { key -> pressOnFocused(key) }

        compose.onNodeWithTag(OPENER).assertIsNotFocused()
        compose.onNodeWithTag(OTHER).assertIsNotFocused()
        assertEquals(1, compose.onAllNodes(isFocused()).fetchSemanticsNodes().size)
    }

    @Test
    fun DialogHost_MovedPastTheLastButtonOfStackedDialog_FocusStaysOnIt() {
        showScreen()
        pressOn(OPENER, Key.Enter)
        pressOn(DIALOG_SECOND, Key.Enter)
        pressOnFocused(Key.DirectionRight)

        // Tab goes on to the next control in order, the dialog below, wherever it sits on screen.
        repeat(TAB_PRESSES) { pressOnFocused(Key.Tab) }

        assertFocusOnOneOf(INNER_SECOND)
    }

    @Test
    fun DialogHost_DialogClosedWithButtons_FocusReturnsToOpener() {
        showScreen()
        pressOn(OPENER, Key.Enter)

        pressOn(DIALOG_FIRST, Key.Enter)

        compose.onNodeWithTag(OPENER).assertIsFocused()
    }

    @Test
    fun BlocksInput_BlockedWithDialogFocused_DropsFocus() {
        showScreen()
        pressOn(OPENER, Key.Enter)

        blocked = true
        compose.waitForIdle()

        compose.onNodeWithTag(DIALOG_FIRST).assertIsNotFocused()
        assertEquals(0, compose.onAllNodes(isFocused()).fetchSemanticsNodes().size)
    }

    @Test
    fun BlocksInput_UnblockedWithDialogOpen_DPadReachesDialog() {
        showScreen()
        pressOn(OPENER, Key.Enter)
        blocked = true
        compose.waitForIdle()

        blocked = false
        compose.waitForIdle()
        pressOnDevice(KeyEvent.KEYCODE_DPAD_DOWN)

        assertFocusOnOneOf(DIALOG_FIRST, DIALOG_SECOND)
    }

    @Test
    fun BlocksInput_Blocked_FocusRequestsCantEnter() {
        showScreen()
        blocked = true
        compose.waitForIdle()

        compose.onNodeWithTag(OPENER).requestFocus()

        compose.onNodeWithTag(OPENER).assertIsNotFocused()
    }

    @Test
    fun ScreenBackHandler_BackWithDialogOpen_ClosesOnlyTheDialog() {
        showScreen()
        dialogOpen = true
        compose.waitForIdle()

        pressBack()

        assertEquals(false, dialogOpen)
        assertEquals(0, screenBacks)
    }

    @Test
    fun ScreenBackHandler_BackWithStackedDialogs_ClosesOnlyTheTopDialog() {
        showScreen()
        dialogOpen = true
        innerDialogOpen = true
        compose.waitForIdle()

        pressBack()

        assertEquals(false, innerDialogOpen)
        assertEquals(true, dialogOpen)
        assertEquals(0, screenBacks)
    }

    @Test
    fun ScreenBackHandler_BackWithNothingOpen_RunsTheScreensBack() {
        showScreen()

        pressBack()

        assertEquals(1, screenBacks)
    }

    @Test
    fun ScreenBackHandler_BackWhileBlocked_DoesNothing() {
        showScreen()
        dialogOpen = true
        blocked = true
        compose.waitForIdle()

        pressBack()

        assertEquals(true, dialogOpen)
        assertEquals(0, screenBacks)
    }

    @Test
    fun NoticeBanner_DismissPressedWithButtons_SendsDismiss() {
        showBottomScreen(notice(SHORT_TEXT))

        pressOn(TestTags.NOTICE_DISMISS, Key.Enter)

        assertEquals(listOf<UserAction>(UserAction.DismissNotice(NOTICE_ID)), actions)
    }

    @Test
    fun NoticeBanner_DPadUpAndDown_ReachesTheBannerAndLeavesIt() {
        showBottomScreen(notice(SHORT_TEXT))

        compose.onNodeWithTag(TestTags.SHARE_LOG).requestFocus()
        repeat(BANNER_PRESSES) { pressOnFocused(Key.DirectionUp) }
        assertFocusOnOneOf(TestTags.NOTICE_DISMISS)

        repeat(BANNER_PRESSES) { pressOnFocused(Key.DirectionDown) }
        assertFocusOnOneOf(TestTags.SHARE_LOG)
    }

    @Test
    fun NoticeBanner_DPadDownOnLongText_ScrollsItBeforeMovingOn() {
        showBottomScreen(notice(LONG_TEXT))
        compose.onNodeWithTag(TestTags.NOTICE_TEXT).requestFocus()

        pressOnFocused(Key.DirectionDown)

        compose.onNodeWithTag(TestTags.NOTICE_TEXT).assertIsFocused()
        assertTrue(scrollOf(TestTags.NOTICE_TEXT) > 0f)

        repeat(LONG_TEXT_PRESSES) { pressOnFocused(Key.DirectionDown) }
        compose.onNodeWithTag(TestTags.NOTICE_TEXT).assertIsNotFocused()
    }

    @Test
    fun NoticeBanner_BackWithDialogOpen_ClosesOnlyTheDialog() {
        showBottomScreen(notice(SHORT_TEXT))
        pressOn(TestTags.SHARE_LOG, Key.Enter)

        pressBackOnDevice()

        assertEquals(emptyList<UserAction>(), actions)
        compose.onNodeWithTag(TestTags.SHARE_LOG_CONFIRM).assertDoesNotExist()
        compose.onNodeWithTag(TestTags.NOTICE_BANNER).assertExists()
    }

    @Test
    fun NoticeBanner_BackWithNothingOpen_KeepsTheBanner() {
        var activityBacks = 0
        // As in MainActivity, where the last callback swallows Back.
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.addCallback(compose.activity) { activityBacks++ } }
        showBottomScreen(notice(SHORT_TEXT))

        pressBackOnDevice()

        assertEquals(1, activityBacks)
        assertEquals(emptyList<UserAction>(), actions)
        compose.onNodeWithTag(TestTags.NOTICE_BANNER).assertExists()
    }

    @Test
    fun NoticeBanner_AppearsWithDialogOpen_DialogKeepsFocus() {
        showBottomScreen(notice = null)
        pressOn(TestTags.SHARE_LOG, Key.Enter)

        bottomNotice = notice(SHORT_TEXT)
        compose.waitForIdle()

        compose.onNodeWithTag(TestTags.NOTICE_BANNER).assertExists()
        assertFocusOnOneOf(TestTags.SHARE_LOG_DISMISS, TestTags.SHARE_LOG_CONFIRM)
        DIRECTIONS.forEach { key -> pressOnFocused(key) }
        assertFocusOnOneOf(TestTags.SHARE_LOG_DISMISS, TestTags.SHARE_LOG_CONFIRM)
    }

    @Test
    fun BattleScreen_DPadDownOnLongError_ScrollsIt() {
        val battle = BattleUiState.from(BattleSession(ROOM, serverWarning = LONG_TEXT))
        showBottomScreen(notice = null, BottomUiState(battle = battle))
        compose.onNodeWithTag(TestTags.BATTLE_ERROR).requestFocus()

        pressOnFocused(Key.DirectionDown)

        compose.onNodeWithTag(TestTags.BATTLE_ERROR).assertIsFocused()
        assertTrue(scrollOf(TestTags.BATTLE_ERROR) > 0f)
    }

    @Test
    fun ShareLogDialog_SharePressedWithButtons_SendsShareAndReturnsFocus() {
        showBottomScreen(notice = null)
        pressOn(TestTags.SHARE_LOG, Key.Enter)
        assertFocusOnOneOf(TestTags.SHARE_LOG_DISMISS)

        pressOnFocused(Key.DirectionRight)
        assertFocusOnOneOf(TestTags.SHARE_LOG_CONFIRM)
        pressOnFocused(Key.Enter)

        assertEquals(listOf<UserAction>(UserAction.ShareLog), actions)
        compose.onNodeWithTag(TestTags.SHARE_LOG_CONFIRM).assertDoesNotExist()
        assertFocusOnOneOf(TestTags.SHARE_LOG)
    }

    @Test
    fun ShareLogDialog_CancelPressedWithButtons_SharesNothing() {
        showBottomScreen(notice = null)
        pressOn(TestTags.SHARE_LOG, Key.Enter)

        pressOn(TestTags.SHARE_LOG_DISMISS, Key.Enter)

        assertEquals(emptyList<UserAction>(), actions)
        assertFocusOnOneOf(TestTags.SHARE_LOG)
    }

    @Test
    fun ShareLogDialog_Back_ClosesItAndSharesNothing() {
        showBottomScreen(notice = null)
        pressOn(TestTags.SHARE_LOG, Key.Enter)

        pressBackOnDevice()

        compose.onNodeWithTag(TestTags.SHARE_LOG_CONFIRM).assertDoesNotExist()
        assertEquals(emptyList<UserAction>(), actions)
        assertFocusOnOneOf(TestTags.SHARE_LOG)
    }

    @Test
    fun ShareLogDialog_ClosedInTheMenu_FocusReturnsToShareLog() {
        val menu = MenuUiState(SearchState.Idle(), FormatPickerUiState(), hasUnfinishedBattle = false)
        showBottomScreen(notice = null, BottomUiState(login = LoginUiState.LoggedIn(USERNAME), menu = menu))
        pressOn(TestTags.SHARE_LOG, Key.Enter)

        pressBackOnDevice()

        assertFocusOnOneOf(TestTags.SHARE_LOG)
    }

    /** The real bottom screen showing [state] with [notice] over it, in button mode; actions go to [actions]. */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun showBottomScreen(
        notice: NoticeUi?,
        state: BottomUiState = BottomUiState(login = LoginUiState.ChooseSaved(USERNAME)),
    ) {
        bottomNotice = notice
        compose.setContent {
            inputModes = LocalInputModeManager.current
            BottomScreen(state.copy(notice = bottomNotice), onAction = { actions += it })
        }
        compose.runOnIdle { inputModes.requestInputMode(InputMode.Keyboard) }
    }

    private fun notice(text: String) = NoticeUi(NOTICE_ID, NoticeContent.FromServer(text), more = 0)

    private fun scrollOf(tag: String): Float =
        compose
            .onNodeWithTag(tag)
            .fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .value()

    /** B, which Android turns into Back; sent to the focused window as the device would. */
    private fun pressBackOnDevice() = pressOnDevice(KeyEvent.KEYCODE_BACK)

    /**
     * A screen with another control, then a dialog opener, behind a dialog of two buttons, in button mode.
     * The dialog's second button opens an inner dialog over it.
     */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun showScreen() {
        compose.setContent {
            inputModes = LocalInputModeManager.current
            BlocksInput(blocked = blocked) {
                DialogHost {
                    Column(modifier = Modifier.fillMaxSize().behindDialogs()) {
                        ScreenBackHandler { screenBacks++ }
                        // The opener isn't first, so focus landing on the first control doesn't pass for restored.
                        Button(OTHER) {}
                        Button(OPENER) { dialogOpen = true }
                    }
                    if (dialogOpen) {
                        InlineDialog(
                            onDismissRequest = { dialogOpen = false },
                            title = { Text(TITLE) },
                            text = { Text(TITLE) },
                            confirmButton = { Button(DIALOG_SECOND) { innerDialogOpen = true } },
                            dismissButton = { Button(DIALOG_FIRST) { dialogOpen = false } },
                        )
                    }
                    if (innerDialogOpen) {
                        InlineDialog(
                            onDismissRequest = { innerDialogOpen = false },
                            title = { Text(INNER_TITLE) },
                            text = { Text(INNER_TITLE) },
                            confirmButton = { Button(INNER_SECOND) { innerDialogOpen = false } },
                            dismissButton = { Button(INNER_FIRST) { innerDialogOpen = false } },
                        )
                    }
                }
            }
        }
        compose.runOnIdle { inputModes.requestInputMode(InputMode.Keyboard) }
    }

    @Composable
    private fun Button(
        tag: String,
        onClick: () -> Unit,
    ) {
        TextButton(onClick = onClick, modifier = Modifier.testTag(tag)) { Text(tag) }
    }

    private fun pressOn(
        tag: String,
        key: Key,
    ) {
        compose.onNodeWithTag(tag).requestFocus().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun pressOnFocused(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** Sends [keyCode] as the device would, to whatever has focus, even when nothing does. */
    private fun pressOnDevice(keyCode: Int) {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(keyCode)
        compose.waitForIdle()
    }

    private fun assertFocusOnOneOf(vararg tags: String) {
        val focused = compose.onAllNodes(isFocused()).fetchSemanticsNodes()
        assertEquals(1, focused.size)
        assertTrue(tags.any { tag -> compose.onAllNodes(hasTestTag(tag) and isFocused()).fetchSemanticsNodes().isNotEmpty() })
    }

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private companion object {
        const val ROOM = "battle-1"
        const val OPENER = "opener"
        const val OTHER = "other"
        const val DIALOG_FIRST = "dialogFirst"
        const val DIALOG_SECOND = "dialogSecond"
        const val INNER_FIRST = "innerFirst"
        const val INNER_SECOND = "innerSecond"
        const val TITLE = "Dialog"
        const val INNER_TITLE = "Inner dialog"
        const val TAB_PRESSES = 3
        const val USERNAME = "qa-player"
        const val NOTICE_ID = 7L
        const val SHORT_TEXT = "The server is restarting soon."

        /** More than enough to cross every control between the banner and the bottom of the screen. */
        const val BANNER_PRESSES = 6
        const val LONG_TEXT_PRESSES = 40
        val LONG_TEXT = List(40) { "Line $it" }.joinToString("\n")
        val DIRECTIONS = listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
    }
}
