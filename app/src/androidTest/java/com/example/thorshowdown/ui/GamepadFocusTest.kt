package com.example.thorshowdown.ui

import android.view.KeyEvent
import androidx.activity.ComponentActivity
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How the bottom screen's dialogs, reconnect block and Back handlers treat the buttons (#9): a dialog
 * keeps focus while it's open and hands it back to its opener when it closes, a blocked screen takes
 * no focus and no Back (and gives the dialog on top its focus back when it lifts), and Back closes the
 * dialog on top before anything behind it, even over another dialog.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GamepadFocusTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var dialogOpen by mutableStateOf(false)
    private var innerDialogOpen by mutableStateOf(false)
    private var blocked by mutableStateOf(false)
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
        const val OPENER = "opener"
        const val OTHER = "other"
        const val DIALOG_FIRST = "dialogFirst"
        const val DIALOG_SECOND = "dialogSecond"
        const val INNER_FIRST = "innerFirst"
        const val INNER_SECOND = "innerSecond"
        const val TITLE = "Dialog"
        const val INNER_TITLE = "Inner dialog"
        const val TAB_PRESSES = 3
        val DIRECTIONS = listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
    }
}
