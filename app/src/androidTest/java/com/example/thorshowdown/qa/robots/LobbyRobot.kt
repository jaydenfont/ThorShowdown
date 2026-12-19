package com.example.thorshowdown.qa.robots

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.thorshowdown.ui.TestTags

/** The lobby shown after login (until a main menu exists): format picker and search. */
class LobbyRobot(
    private val compose: ComposeTestRule,
) {
    /** Waits for the lobby and checks it names [username]. */
    fun assertShownFor(username: String) {
        compose.awaitTag(TestTags.LOBBY_FIND_BATTLE)
        compose.onNodeWithTag(TestTags.LOBBY_USERNAME).assertTextContains(username, substring = true)
    }

    /** Checks the format button names [formatName]. */
    fun assertFormatPicked(formatName: String) {
        compose.onNodeWithTag(TestTags.LOBBY_FORMAT).assertTextContains(formatName, substring = true)
    }

    fun openFormatPicker() {
        compose.onNodeWithTag(TestTags.LOBBY_FORMAT).performClick()
        compose.awaitTag(TestTags.FORMAT_PICKER)
    }

    /** Checks format [formatId] is listed and can be picked. */
    fun assertFormatPlayable(formatId: String) {
        option(formatId).assertIsEnabled()
    }

    /** Checks format [formatId] is listed but disabled. */
    fun assertFormatDisabled(formatId: String) {
        option(formatId).assertIsNotEnabled()
    }

    /** Checks the Recent list starts the picker with format [formatId]. */
    fun assertRecent(formatId: String) {
        compose.onNodeWithTag(TestTags.FORMAT_OPTION_PREFIX + formatId + TestTags.FORMAT_RECENT_SUFFIX).assertIsEnabled()
    }

    /** Picks format [formatId] from its section and waits for the picker to close. */
    fun pickFormat(formatId: String) {
        option(formatId).performClick()
        compose.awaitTag(TestTags.LOBBY_FIND_BATTLE)
    }

    fun findBattle() {
        compose.onNodeWithTag(TestTags.LOBBY_FIND_BATTLE).performClick()
    }

    /** Waits for the searching state with its Cancel button. */
    fun assertSearching() {
        compose.awaitTag(TestTags.LOBBY_SEARCHING)
        compose.awaitTag(TestTags.LOBBY_CANCEL_SEARCH)
    }

    fun cancelSearch() {
        compose.onNodeWithTag(TestTags.LOBBY_CANCEL_SEARCH).performClick()
    }

    /** Waits for the idle lobby: the Find button is back. */
    fun assertIdle() {
        compose.awaitTag(TestTags.LOBBY_FIND_BATTLE)
    }

    /** The picker row for [formatId] in its section, scrolled into view. */
    private fun option(formatId: String) =
        (TestTags.FORMAT_OPTION_PREFIX + formatId).let { tag ->
            compose.onNodeWithTag(TestTags.FORMAT_PICKER).performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag)
        }
}
