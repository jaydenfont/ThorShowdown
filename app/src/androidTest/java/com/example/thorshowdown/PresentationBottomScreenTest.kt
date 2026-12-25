package com.example.thorshowdown

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityWindowInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.FormatSupport
import com.example.thorshowdown.data.SearchState
import com.example.thorshowdown.qa.shell
import com.example.thorshowdown.showdown.ActivePokemon
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.MoveSlot
import com.example.thorshowdown.ui.BattleUiState
import com.example.thorshowdown.ui.BottomScreen
import com.example.thorshowdown.ui.BottomUiState
import com.example.thorshowdown.ui.FormatOption
import com.example.thorshowdown.ui.FormatPickerUiState
import com.example.thorshowdown.ui.LoginUiState
import com.example.thorshowdown.ui.MenuUiState
import com.example.thorshowdown.ui.TeamImportUiState
import com.example.thorshowdown.ui.TeamsUiState
import com.example.thorshowdown.ui.TestTags
import com.example.thorshowdown.ui.theme.ThorShowdownTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * What fits in the app's real bottom window (#11): the whole menu, and with the keyboard open, every
 * control of the screens that take text. Needs a secondary display, like the workflow tests.
 */
@RunWith(AndroidJUnit4::class)
class PresentationBottomScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var bottomScreen: BottomScreenWindow

    /** The emulator may count as having a hardware keyboard, which hides the one on screen unless this is set. */
    private val keyboardSetting: String? = Settings.Secure.getString(instrumentation.targetContext.contentResolver, SHOW_KEYBOARD_SETTING)

    @Before
    fun setUp() {
        shell("settings put secure $SHOW_KEYBOARD_SETTING 1")
        // Without this flag the keyboard isn't among the windows the test can see.
        instrumentation.uiAutomation.serviceInfo =
            instrumentation.uiAutomation.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
    }

    @After
    fun tearDown() {
        compose.runOnUiThread { bottomScreen.dismiss() }
        shell(keyboardSetting?.let { "settings put secure $SHOW_KEYBOARD_SETTING $it" } ?: "settings delete secure $SHOW_KEYBOARD_SETTING")
    }

    @Test
    fun LoginForm_KeyboardOpen_EveryControlCanBeReached() {
        show(BottomUiState(login = LoginUiState.Form(username = "")))

        openKeyboardOn(TestTags.LOGIN_PASSWORD)

        listOf(TestTags.LOGIN_USERNAME, TestTags.LOGIN_PASSWORD, TestTags.LOGIN_SUBMIT, TestTags.SHARE_LOG)
            .forEach(::assertCanBeBroughtAboveKeyboard)
    }

    @Test
    fun TeamImport_KeyboardOpen_EveryControlCanBeReached() {
        show(teamImport())

        openKeyboardOn(TestTags.TEAM_IMPORT_INPUT)

        listOf(TestTags.TEAM_IMPORT_INPUT, TestTags.TEAM_IMPORT_FORMAT, TestTags.TEAM_IMPORT_SUBMIT)
            .forEach(::assertCanBeBroughtAboveKeyboard)
    }

    @Test
    fun MenuScreen_Idle_FitsWithoutScrolling() {
        val menu = MenuUiState(SearchState.Idle(), FormatPickerUiState(), hasUnfinishedBattle = false)
        show(BottomUiState(login = LoginUiState.LoggedIn(USERNAME), menu = menu))

        val scroll = compose.onNode(hasScrollAction()).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertEquals(0f, scroll.maxValue())
        compose.onNodeWithTag(TestTags.MENU_LOGOUT).assertIsDisplayed()
    }

    @Test
    fun BattleScreen_OverlongServerWarning_ScrollsAndLeavesRoomForTheControls() {
        val session = BattleSession("battle-1", request = moveRequest(), serverWarning = "warning ".repeat(600), lastError = "refused")
        show(BottomUiState(battle = BattleUiState.from(session)))

        (1..MOVES).forEach { compose.onNodeWithTag(TestTags.move(it)).assertIsDisplayed() }
        compose.onNodeWithTag(TestTags.BATTLE_PARTY).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.BATTLE_FORFEIT).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.BATTLE_ERROR).assert(hasScrollAction())
    }

    private fun moveRequest(): BattleRequest {
        val moves = List(MOVES) { MoveSlot(move = "Move $it", id = "move$it", pp = 10, maxPp = 10) }
        return BattleRequest(rqid = 1, active = listOf(ActivePokemon(moves)))
    }

    private fun teamImport(): BottomUiState {
        val format = FormatOption("gen9ou", "[Gen 9] OU", FormatSupport.Playable)
        val import = TeamImportUiState(format, FormatPickerUiState(selected = format))
        return BottomUiState(login = LoginUiState.LoggedIn(USERNAME), teams = TeamsUiState(teams = emptyList(), import = import))
    }

    /** Opens the app's own bottom window on the second display, showing [state]. */
    private fun show(state: BottomUiState) {
        compose.runOnUiThread {
            val activity = compose.activity
            val content = ComposeView(activity).apply { setContent { ThorShowdownTheme { BottomScreen(state, onAction = {}) } } }
            bottomScreen = PresentationBottomScreen(activity, bottomDisplay(), content, onBack = {}).apply { show() }
        }
        compose.waitForIdle()
    }

    private fun bottomDisplay(): Display =
        compose.activity
            .getSystemService(DisplayManager::class.java)
            .displays
            .first { it.displayId != Display.DEFAULT_DISPLAY }

    /** Taps the field tagged [tag] as a finger would, and waits for the keyboard to finish opening. */
    private fun openKeyboardOn(tag: String) {
        val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsOnScreen()
        shell("input -d ${bottomDisplay().displayId} tap ${bounds.centerX()} ${bounds.centerY()}")
        var previousTop: Int? = null
        compose.waitUntil(KEYBOARD_TIMEOUT_MILLIS) {
            Thread.sleep(KEYBOARD_POLL_MILLIS)
            val top = keyboardTop()
            (top != null && top == previousTop).also { previousTop = top }
        }
        compose.onNode(hasTestTag(tag) and isFocused()).assertExists()
    }

    /** Drags what's above the keyboard as a finger would, up and then down, until all of the control shows. */
    private fun assertCanBeBroughtAboveKeyboard(tag: String) {
        val top = checkNotNull(keyboardTop()) { KEYBOARD_CLOSED }
        val high = top / 3
        val low = top * 2 / 3
        val drags = List(MAX_DRAGS) { low to high } + List(MAX_DRAGS) { high to low }
        drags.forEach { (from, to) ->
            if (isAboveKeyboard(tag)) return@forEach
            val x =
                compose
                    .onNodeWithTag(tag)
                    .fetchSemanticsNode()
                    .boundsOnScreen()
                    .centerX()
            shell("input -d ${bottomDisplay().displayId} swipe $x $from $x $to $DRAG_MILLIS")
            compose.waitForIdle()
        }
        assertTrue("$tag can't be brought above the keyboard", isAboveKeyboard(tag))
    }

    /** Whether the whole control is on screen, and the keyboard is open and covers none of it. */
    private fun isAboveKeyboard(tag: String): Boolean {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        val keyboardTop = checkNotNull(keyboardTop()) { KEYBOARD_CLOSED }
        val isWhole = node.boundsInWindow.height.roundToInt() >= node.size.height
        return isWhole && node.boundsOnScreen().bottom <= keyboardTop
    }

    private fun SemanticsNode.boundsOnScreen(): Rect {
        val left = positionOnScreen.x.roundToInt()
        val top = positionOnScreen.y.roundToInt()
        return Rect(left, top, left + size.width, top + size.height)
    }

    /** Where the keyboard starts on the bottom display, or null while it isn't there. */
    private fun keyboardTop(): Int? =
        instrumentation.uiAutomation.windowsOnAllDisplays
            .get(bottomDisplay().displayId)
            .orEmpty()
            .firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            ?.let { window -> Rect().also(window::getBoundsInScreen).top }

    private companion object {
        const val SHOW_KEYBOARD_SETTING = "show_ime_with_hard_keyboard"
        const val MOVES = 4
        const val USERNAME = "qa-player"
        const val KEYBOARD_TIMEOUT_MILLIS = 10_000L
        const val KEYBOARD_CLOSED = "The keyboard closed"
        const val MAX_DRAGS = 4
        const val DRAG_MILLIS = 400
        const val KEYBOARD_POLL_MILLIS = 300L
    }
}
