package com.example.thorshowdown.ui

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
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How the bottom screen's dialogs, reconnect block and Back handlers treat the buttons (#9): a dialog
 * keeps focus while it's open and hands it back to its opener when it closes, a blocked screen takes
 * no focus and no Back, and Back closes the dialog on top before anything behind it.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GamepadFocusTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var dialogOpen by mutableStateOf(false)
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

    /** A screen with another control, then a dialog opener, behind a dialog of two buttons, in button mode. */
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
                            confirmButton = { Button(DIALOG_SECOND) { dialogOpen = false } },
                            dismissButton = { Button(DIALOG_FIRST) { dialogOpen = false } },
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

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private companion object {
        const val OPENER = "opener"
        const val OTHER = "other"
        const val DIALOG_FIRST = "dialogFirst"
        const val DIALOG_SECOND = "dialogSecond"
        const val TITLE = "Dialog"
        val DIRECTIONS = listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
    }
}
