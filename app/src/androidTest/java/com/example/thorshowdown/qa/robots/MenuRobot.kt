package com.example.thorshowdown.qa.robots

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.thorshowdown.ui.TestTags

/** The main menu shown after login. */
class MenuRobot(
    private val compose: ComposeTestRule,
) {
    /** Waits for the menu and checks it names [username]. */
    fun assertShownFor(username: String) {
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
        compose.onNodeWithTag(TestTags.MENU_USERNAME).assertTextContains(username, substring = true)
    }

    fun findBattle() {
        compose.onNodeWithTag(TestTags.MENU_FIND_BATTLE).performClick()
    }

    /** Waits for the searching state with its Cancel button. */
    fun assertSearching() {
        compose.awaitTag(TestTags.MENU_SEARCHING)
        compose.awaitTag(TestTags.MENU_CANCEL_SEARCH)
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
}
