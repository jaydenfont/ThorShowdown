package com.example.thorshowdown.qa.robots

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.thorshowdown.ui.TestTags

/** The main menu shown after login, with its format picker. */
class MenuRobot(
    private val compose: ComposeTestRule,
) {
    /** Waits for the menu and checks it names [username]. */
    fun assertShownFor(username: String) {
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
        compose.onNodeWithTag(TestTags.MENU_USERNAME).assertTextContains(username, substring = true)
    }

    /** Checks the menu is on screen (not just in a hidden window). */
    fun assertDisplayed() {
        compose.onNodeWithTag(TestTags.MENU_FIND_BATTLE).assertIsDisplayed()
    }

    /** Checks the format button names [formatName]. */
    fun assertFormatPicked(formatName: String) {
        compose.onNodeWithTag(TestTags.MENU_FORMAT).assertTextContains(formatName, substring = true)
    }

    fun openFormatPicker() {
        compose.onNodeWithTag(TestTags.MENU_FORMAT).performScrollTo().performClick()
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
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
    }

    /** Checks the team row names [teamName]. */
    fun assertTeamPicked(teamName: String) {
        compose.onNodeWithTag(TestTags.MENU_TEAM).assertTextContains(teamName, substring = true)
    }

    fun openTeamPicker() {
        compose.onNodeWithTag(TestTags.MENU_TEAM).performScrollTo().performClick()
        compose.awaitTag(TestTags.TEAM_PICKER)
    }

    /** Chooses the team named [teamName] in the team picker and waits for it to close. */
    fun chooseTeam(teamName: String) {
        compose.onNode(hasText(teamName)).performClick()
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
    }

    /** Opens the Teams screen. */
    fun openTeams() {
        compose.onNodeWithTag(TestTags.MENU_TEAMS).performScrollTo().performClick()
        compose.awaitTag(TestTags.TEAMS_IMPORT)
    }

    fun findBattle() {
        compose.onNodeWithTag(TestTags.MENU_FIND_BATTLE).performClick()
    }

    /** Waits for the searching state with its Cancel button. */
    fun assertSearching() {
        compose.awaitTag(TestTags.MENU_SEARCHING)
        compose.awaitTag(TestTags.MENU_CANCEL_SEARCH)
    }

    /** Waits for the search error to read [message], with the menu idle and no notice banner. */
    fun assertSearchRefused(message: String) {
        compose.awaitText(TestTags.MENU_SEARCH_ERROR, message)
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
        compose.onNodeWithTag(TestTags.NOTICE_BANNER).assertDoesNotExist()
    }

    /** Waits for the notice banner to read [text]. */
    fun assertNotice(text: String) {
        compose.awaitText(TestTags.NOTICE_TEXT, text)
    }

    /** Dismisses the notice on show and waits for the banner to go. */
    fun dismissNotice() {
        compose.onNodeWithTag(TestTags.NOTICE_DISMISS).performClick()
        compose.awaitGone(TestTags.NOTICE_BANNER)
    }

    fun cancelSearch() {
        compose.onNodeWithTag(TestTags.MENU_CANCEL_SEARCH).performClick()
    }

    /** Opens Active rooms and waits for the list. */
    fun openActiveRooms() {
        compose.onNodeWithTag(TestTags.MENU_ACTIVE_ROOMS).performClick()
        compose.awaitTag(TestTags.BATTLE_BACK)
    }

    /** Waits for a row that shows [title]. */
    fun assertRoomRow(title: String) {
        compose.awaitTag(TestTags.ACTIVE_ROOMS_ROW)
        compose.onNode(hasTestTag(TestTags.ACTIVE_ROOMS_ROW)).assertTextContains(title, substring = true)
    }

    /** Taps the row, which shows that battle. */
    fun showRoom() {
        compose.onNodeWithTag(TestTags.ACTIVE_ROOMS_ROW).performClick()
    }

    fun logOut() {
        compose.onNodeWithTag(TestTags.MENU_LOGOUT).performClick()
    }

    /** Confirms the dialog that warns about an unfinished battle. */
    fun confirmLogOut() {
        compose.awaitTag(TestTags.MENU_LOGOUT_CONFIRM)
        compose.onNodeWithTag(TestTags.MENU_LOGOUT_CONFIRM).performClick()
    }

    /** Waits for the idle menu: Start battle is back. */
    fun assertIdle() {
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
    }

    /** The picker row for [formatId] in its section, scrolled into view. */
    private fun option(formatId: String) =
        (TestTags.FORMAT_OPTION_PREFIX + formatId).let { tag ->
            compose.onNodeWithTag(TestTags.FORMAT_PICKER).performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag)
        }
}
