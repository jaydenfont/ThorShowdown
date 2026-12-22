package com.example.thorshowdown.qa.robots

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.thorshowdown.ui.TestTags

/** The bottom-screen battle menu. The only place workflow tests learn how it is laid out. */
class BattleRobot(
    private val compose: ComposeTestRule,
) {
    /** Waits until moves 1..[count] are shown and can be chosen. */
    fun assertMovesShown(count: Int) {
        (1..count).forEach { slot ->
            compose.awaitTag(TestTags.move(slot))
            compose.onNodeWithTag(TestTags.move(slot)).assertIsEnabled()
        }
    }

    fun chooseMove(slot: Int) {
        compose.onNodeWithTag(TestTags.move(slot)).performClick()
    }

    /** Waits for team preview: our [teamSize] cards, the opponent's team and the Confirm button. */
    fun assertTeamPreview(teamSize: Int) {
        (1..teamSize).forEach { slot -> compose.awaitTag(TestTags.previewMember(slot)) }
        compose.awaitTag(TestTags.PREVIEW_OPPONENT)
        compose.awaitTag(TestTags.PREVIEW_CONFIRM)
    }

    /** Taps our Pokémon in party [slot] at team preview and waits for its card to show it picked. */
    fun pickForTeam(slot: Int) {
        compose.onNodeWithTag(TestTags.previewMember(slot)).performClick()
        compose.awaitSelected(TestTags.previewMember(slot))
    }

    /** Confirms the picked team; Confirm must be enabled. */
    fun confirmTeam() {
        compose.onNodeWithTag(TestTags.PREVIEW_CONFIRM).assertIsEnabled().performClick()
    }

    /** Waits for the "waiting for your opponent" state with its Cancel choice button. */
    fun assertWaitingWithUndo() {
        compose.awaitTag(TestTags.BATTLE_WAITING)
        compose.awaitTag(TestTags.BATTLE_UNDO)
    }

    fun undo() {
        compose.onNodeWithTag(TestTags.BATTLE_UNDO).performClick()
    }

    fun openParty() {
        compose.onNodeWithTag(TestTags.BATTLE_PARTY).performClick()
        compose.awaitTag(TestTags.partyMember(1))
    }

    /** Opens the battle log panel and waits for it. */
    fun openLog() {
        compose.onNodeWithTag(TestTags.BATTLE_LOG).performClick()
        compose.awaitTag(TestTags.BATTLE_LOG_PANEL)
    }

    /** Opens the main menu from the battle header and waits for it. */
    fun openMenu() {
        compose.onNodeWithTag(TestTags.BATTLE_MENU).performClick()
        compose.awaitTag(TestTags.MENU_FIND_BATTLE)
    }

    /** Closes the log or party panel and waits for the move tiles to return. */
    fun back() {
        compose.onNodeWithTag(TestTags.BATTLE_BACK).performClick()
    }

    /** Expands party slot [slot] and waits for its Switch in button. */
    fun expandMember(slot: Int) {
        compose.onNodeWithTag(TestTags.partyMember(slot)).performClick()
        compose.awaitTag(TestTags.switchIn(slot))
    }

    fun switchIn(slot: Int) {
        compose.onNodeWithTag(TestTags.switchIn(slot)).performClick()
    }

    /** Waits for the forced-switch prompt after our Pokémon fainted. */
    fun assertMustSwitch() {
        compose.awaitTag(TestTags.BATTLE_MUST_SWITCH)
    }

    /** Opens the forfeit confirmation and confirms it. */
    fun forfeit() {
        compose.onNodeWithTag(TestTags.BATTLE_FORFEIT).performClick()
        compose.awaitTag(TestTags.BATTLE_FORFEIT_CONFIRM)
    }

    fun confirmForfeit() {
        compose.onNodeWithTag(TestTags.BATTLE_FORFEIT_CONFIRM).performClick()
    }

    /** Waits for the finished state: the result and Leave battle. */
    fun assertFinished() {
        compose.awaitTag(TestTags.BATTLE_RESULT)
        compose.awaitTag(TestTags.BATTLE_LEAVE)
    }

    fun leave() {
        compose.onNodeWithTag(TestTags.BATTLE_LEAVE).performClick()
    }
}
