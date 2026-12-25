package com.example.thorshowdown.qa.robots

import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.thorshowdown.qa.shell

/**
 * A key the scenario sends to the bottom screen. A and B go through the fallbacks in the emulator's
 * virtual keyboard map (`Virtual.kcm`), which match the Thor's gamepad one (`Generic.kcm`) for them.
 */
enum class PadKey(
    val keyCode: String,
) {
    A("KEYCODE_BUTTON_A"),
    B("KEYCODE_BUTTON_B"),
    Up("KEYCODE_DPAD_UP"),
    Down("KEYCODE_DPAD_DOWN"),
    Left("KEYCODE_DPAD_LEFT"),
    Right("KEYCODE_DPAD_RIGHT"),

    /** Not a Thor button: moves focus to the next control, to reach one without depending on the layout. */
    Tab("KEYCODE_TAB"),
}

/**
 * The Thor's buttons on the bottom screen (#9), as key presses injected into the bottom display.
 * Android sends keys to the window touched last, and the Compose test rule's clicks don't count as
 * touches, so [focusBottomScreen] taps the display for real first.
 */
class GamepadRobot(
    private val compose: ComposeTestRule,
) {
    private val bottomDisplayId: Int by lazy {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context
            .getSystemService(DisplayManager::class.java)
            .displays
            .first { it.displayId != Display.DEFAULT_DISPLAY }
            .displayId
    }

    /** Taps the bottom screen's top-left corner, which is padding on every screen, so its window has input focus. */
    fun focusBottomScreen() {
        shell("$INPUT -d $bottomDisplayId tap $CORNER_PX $CORNER_PX")
        compose.waitForIdle()
    }

    /** Presses [key] on the bottom display, as the Thor's button would, and waits for the UI to settle. */
    fun press(key: PadKey) {
        shell("$INPUT -d $bottomDisplayId keyevent ${key.keyCode}")
        compose.waitForIdle()
    }

    /** Presses Tab until the control tagged [tag] has focus. */
    fun moveFocusTo(tag: String) {
        repeat(MAX_TABS) {
            if (isFocused(tag)) return
            press(PadKey.Tab)
        }
        check(isFocused(tag)) { "$NEVER_FOCUSED $tag" }
    }

    /** Waits until the control tagged [tag] has focus. */
    fun awaitFocused(tag: String) {
        compose.waitUntil(FOCUS_TIMEOUT_MILLIS) { isFocused(tag) }
    }

    /** Checks that the control tagged [tag] has focus. */
    fun assertFocused(tag: String) {
        check(isFocused(tag)) { "$FOCUS_ELSEWHERE $tag" }
    }

    private fun isFocused(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag) and isFocused()).fetchSemanticsNodes().isNotEmpty()

    private companion object {
        const val INPUT = "input"
        const val CORNER_PX = 4
        const val MAX_TABS = 30
        const val FOCUS_TIMEOUT_MILLIS = 5_000L
        const val NEVER_FOCUSED = "Tab never reached"
        const val FOCUS_ELSEWHERE = "Focus isn't on"
    }
}
