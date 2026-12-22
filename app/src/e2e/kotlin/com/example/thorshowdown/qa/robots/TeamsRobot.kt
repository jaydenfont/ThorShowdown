package com.example.thorshowdown.qa.robots

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.thorshowdown.ui.TestTags

/** The Teams screen: the saved teams, the import dialog and the read-only team view. */
class TeamsRobot(
    private val compose: ComposeTestRule,
) {
    /** Waits for the "no teams yet" text. */
    fun assertEmpty() {
        compose.awaitTag(TestTags.TEAMS_EMPTY)
    }

    /** Opens the import dialog and waits for its text box. */
    fun openImport() {
        compose.onNodeWithTag(TestTags.TEAMS_IMPORT).performClick()
        compose.awaitTag(TestTags.TEAM_IMPORT_INPUT)
    }

    /** Checks the import dialog imports for [formatName]. */
    fun assertImportFormat(formatName: String) {
        compose.onNodeWithTag(TestTags.TEAM_IMPORT_FORMAT).assertTextContains(formatName, substring = true)
    }

    /** Replaces the import text with [input] and taps Import. */
    fun importTeam(input: String) {
        compose.onNodeWithTag(TestTags.TEAM_IMPORT_INPUT).performTextReplacement(input)
        compose.onNodeWithTag(TestTags.TEAM_IMPORT_SUBMIT).performClick()
    }

    /** Waits for the import dialog's error text. */
    fun assertImportError() {
        compose.awaitTag(TestTags.TEAM_IMPORT_ERROR)
    }

    /** Waits for a team named [teamName] in the list (the import dialog has closed). */
    @OptIn(ExperimentalTestApi::class)
    fun awaitTeam(teamName: String) {
        compose.waitUntilDoesNotExist(hasTestTag(TestTags.TEAM_IMPORT_INPUT), WAIT_MILLIS)
        compose.waitUntilAtLeastOneExists(hasText(teamName), WAIT_MILLIS)
    }

    /** Opens the read-only view of team [teamName]. */
    fun openTeam(teamName: String) {
        compose.onNode(hasText(teamName)).performClick()
        compose.awaitTag(TestTags.TEAM_VIEW_TEXT)
    }

    /** Checks the open team's text contains [text]. */
    fun assertTeamText(text: String) {
        compose.onNodeWithTag(TestTags.TEAM_VIEW_TEXT).assertTextContains(text, substring = true)
    }

    fun closeTeam() {
        compose.onNodeWithTag(TestTags.TEAM_VIEW_CLOSE).performClick()
        compose.awaitTag(TestTags.TEAMS_IMPORT)
    }

    /** Taps Delete in the open team's view and waits for the confirmation. */
    fun deleteTeam() {
        compose.onNodeWithTag(TestTags.TEAM_VIEW_DELETE).performClick()
        compose.awaitTag(TestTags.TEAM_DELETE_CONFIRM)
    }

    fun confirmDelete() {
        compose.onNodeWithTag(TestTags.TEAM_DELETE_CONFIRM).performClick()
    }

    /** Goes back to the menu. */
    fun back() {
        compose.onNodeWithTag(TestTags.TEAMS_BACK).performClick()
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
    }

    private companion object {
        /** A fixture paste is served at once; this only covers a slow emulator. */
        const val WAIT_MILLIS = 10_000L
    }
}
