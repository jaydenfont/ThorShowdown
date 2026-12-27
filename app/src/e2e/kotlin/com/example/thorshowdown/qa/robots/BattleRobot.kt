package com.example.thorshowdown.qa.robots

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.TargetLoc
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

    /** Waits until move [slot]'s tile shows [text], e.g. its effectiveness "2× super effective". */
    fun assertMoveShows(
        slot: Int,
        text: String,
    ) {
        compose.awaitText(TestTags.move(slot), text)
    }

    /** Checks move [slot]'s tile says nothing about effectiveness, as for a status move. */
    fun assertMoveHasNoEffectiveness(slot: Int) = assertNoEffectiveness(TestTags.move(slot))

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

    /**
     * Waits for the server's [reason] for refusing a move, with the [count] moves on offer again. A disabled
     * tile still opens its description, so its semantics don't say it's disabled: the screenshot shows that.
     */
    fun assertMoveRefused(
        reason: String,
        count: Int,
    ) {
        compose.awaitText(TestTags.BATTLE_ERROR, reason)
        compose.awaitGone(TestTags.BATTLE_WAITING)
        assertMovesShown(count)
    }

    /** Waits for the "waiting for your opponent" state with its Cancel choice button. */
    fun assertWaitingWithUndo() {
        compose.awaitTag(TestTags.BATTLE_WAITING)
        compose.awaitTag(TestTags.BATTLE_UNDO)
    }

    /** Waits for the "reconnecting" banner and scrim on the bottom screen and the bar on the top one. */
    fun assertReconnecting() {
        compose.awaitTag(TestTags.RECONNECT_BANNER)
        compose.awaitTag(TestTags.RECONNECT_SCRIM)
        compose.awaitTag(TestTags.TOP_RECONNECTING)
    }

    /** Waits until the connection is back: the banner, scrim and top bar are gone. */
    fun assertReconnected() {
        compose.awaitGone(TestTags.RECONNECT_BANNER)
        compose.awaitGone(TestTags.RECONNECT_SCRIM)
        compose.awaitGone(TestTags.TOP_RECONNECTING)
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

    /** Doubles: waits for the forced-switch prompt naming the fainted [species] to replace. */
    fun assertMustReplace(species: String) {
        compose.awaitText(TestTags.BATTLE_MUST_SWITCH, species)
    }

    /** Doubles: waits for the prompt asking what [species] will do. */
    fun assertSlotPrompt(species: String) {
        compose.awaitText(TestTags.BATTLE_SLOT_PROMPT, species)
    }

    /** Doubles: checks the slot prompt offers no Back, e.g. while the target picker (with its own Back) is open. */
    fun assertNoSlotBack() {
        compose.onNodeWithTag(TestTags.BATTLE_SLOT_BACK).assertDoesNotExist()
    }

    /** Doubles: waits for the party panel to name [species] as the Pokémon being switched out. */
    fun assertPartyReplacing(species: String) {
        compose.awaitText(TestTags.BATTLE_PARTY_REPLACING, species)
    }

    /** Doubles: goes back to the previous slot's choice. */
    fun backToPreviousSlot() {
        compose.onNodeWithTag(TestTags.BATTLE_SLOT_BACK).performClick()
    }

    /** Taps [gimmick]'s chip (e.g. Terastallize) for the slot being decided. */
    fun pickGimmick(gimmick: Gimmick) {
        compose.onNodeWithTag(TestTags.gimmick(gimmick)).performClick()
    }

    /** Waits until a chip for [gimmick] is offered for the slot being decided. */
    fun assertGimmickOffered(gimmick: Gimmick) {
        compose.awaitTag(TestTags.gimmick(gimmick))
    }

    /** Checks no chip for [gimmick] is offered for the slot being decided. */
    fun assertNoGimmick(gimmick: Gimmick) {
        compose.onNodeWithTag(TestTags.gimmick(gimmick)).assertDoesNotExist()
    }

    /** Waits for the target picker with [enabled] targets that can be picked and [disabled] ones that can't. */
    fun assertTargets(
        enabled: List<TargetLoc>,
        disabled: List<TargetLoc> = emptyList(),
    ) {
        compose.awaitTag(TestTags.BATTLE_TARGET_PICKER)
        enabled.forEach { compose.onNodeWithTag(TestTags.target(it)).assertIsEnabled() }
        disabled.forEach { compose.onNodeWithTag(TestTags.target(it)).assertIsNotEnabled() }
    }

    /** Waits until the target button for [target] reads [label], e.g. "Tatsugiri (foe, right, commanding)". */
    fun assertTargetLabel(
        target: TargetLoc,
        label: String,
    ) {
        compose.awaitText(TestTags.target(target), label)
    }

    /** Checks the target button for [target] says nothing about effectiveness. */
    fun assertTargetHasNoEffectiveness(target: TargetLoc) = assertNoEffectiveness(TestTags.target(target))

    /** Closes the target picker with its own Back, returning to the moves. */
    fun cancelTarget() {
        compose.onNodeWithTag(TestTags.BATTLE_TARGET_CANCEL).performClick()
    }

    /** Waits until the open log panel shows [text] in one of its lines. */
    fun assertLogShows(text: String) {
        compose.awaitTextWithin(TestTags.BATTLE_LOG_PANEL, text)
    }

    fun chooseTarget(target: TargetLoc) {
        compose.onNodeWithTag(TestTags.target(target)).performClick()
    }

    /** Waits for the forced-switch Pass button ("Send no one"), shown when the bench is short. */
    fun assertPassOffered() {
        compose.awaitTag(TestTags.BATTLE_PASS)
    }

    fun pass() {
        compose.onNodeWithTag(TestTags.BATTLE_PASS).performClick()
    }

    /** Checks party slot [slot]'s expanded card has no Switch in button. */
    fun assertCannotSwitchIn(slot: Int) {
        compose.onNodeWithTag(TestTags.switchIn(slot)).assertDoesNotExist()
    }

    /** Waits until the forfeit confirmation is gone. */
    fun assertNoForfeitDialog() {
        compose.awaitGone(TestTags.BATTLE_FORFEIT_CONFIRM)
    }

    /** Waits for the finished state: the result and Leave battle. */
    fun assertFinished() {
        compose.awaitTag(TestTags.BATTLE_RESULT)
        compose.awaitTag(TestTags.BATTLE_LEAVE)
    }

    /** Waits for the finished battle with [message] as its result, and Leave. */
    fun assertFinishedWith(message: String) {
        compose.awaitText(TestTags.BATTLE_RESULT, message)
        compose.awaitTag(TestTags.BATTLE_LEAVE)
    }

    fun leave() {
        compose.onNodeWithTag(TestTags.BATTLE_LEAVE).performClick()
    }

    private fun assertNoEffectiveness(tag: String) {
        compose.onNodeWithTag(tag).assert(hasText(MULTIPLIER_SIGN, substring = true).not())
    }

    private companion object {
        /** In every multiplier label, and in nothing else on a tile or target button. */
        const val MULTIPLIER_SIGN = "×"
    }
}
