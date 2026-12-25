package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.Canaries
import com.example.thorshowdown.qa.Fixture
import com.example.thorshowdown.qa.QaRule
import com.example.thorshowdown.qa.robots.PadKey
import com.example.thorshowdown.ui.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Forfeit a battle after confirming, see the loss, then leave back to the menu, all with the buttons
 * (#9): A presses the focused control, the D-pad can't leave the dialog, B closes it and focus goes
 * back to Forfeit.
 * Spec: e2e/qa/scenarios/ForfeitAndLeave.md.
 */
@RunWith(AndroidJUnit4::class)
class ForfeitAndLeaveScenario {
    @get:Rule val qa = QaRule()

    @Test
    fun ForfeitAndLeave_ConfirmForfeitThenLeaveWithTheButtons_ReturnsToLobby() =
        runBlocking {
            // First, as a player's first touch would: typing into the login form with the window unfocused
            // leaves the keyboard to pop up when it gains focus later.
            qa.gamepad.focusBottomScreen()
            qa.logInToMenu()
            Fixture.BattleStart.pushTo(qa.server)
            qa.battle.assertMovesShown(count = MOVE_COUNT)

            qa.gamepad.moveFocusTo(TestTags.BATTLE_FORFEIT)
            qa.checkpoint(ForfeitAndLeaveCheckpoint.ForfeitFocused)

            qa.gamepad.press(PadKey.A)
            qa.gamepad.awaitFocused(TestTags.BATTLE_FORFEIT_DISMISS)
            // Every way out: Up and Down stay put, Right and Left move between the two buttons.
            listOf(PadKey.Up, PadKey.Down, PadKey.Right, PadKey.Left).forEach(qa.gamepad::press)
            qa.gamepad.assertFocused(TestTags.BATTLE_FORFEIT_DISMISS)
            qa.checkpoint(ForfeitAndLeaveCheckpoint.ConfirmForfeit)

            qa.gamepad.press(PadKey.B)
            qa.battle.assertNoForfeitDialog()
            qa.battle.assertMovesShown(count = MOVE_COUNT)
            qa.gamepad.awaitFocused(TestTags.BATTLE_FORFEIT)
            check(qa.server.sent.none { FORFEIT in it }) { FORFEITED_ON_B }
            qa.checkpoint(ForfeitAndLeaveCheckpoint.DialogClosedWithB)

            qa.gamepad.press(PadKey.A)
            qa.gamepad.moveFocusTo(TestTags.BATTLE_FORFEIT_CONFIRM)
            qa.gamepad.press(PadKey.A)
            qa.server.awaitSent(FORFEIT)

            Fixture.Forfeited.pushTo(qa.server)
            qa.battle.assertFinished()
            qa.checkpoint(ForfeitAndLeaveCheckpoint.Lost)

            qa.gamepad.moveFocusTo(TestTags.BATTLE_LEAVE)
            qa.gamepad.press(PadKey.A)
            qa.server.awaitSent(LEAVE)
            Fixture.Deinit.pushTo(qa.server)
            qa.menu.assertShownFor(Canaries.USERNAME)
            qa.checkpoint(ForfeitAndLeaveCheckpoint.BackInMenu)
        }

    private companion object {
        const val MOVE_COUNT = 4
        const val FORFEIT = "/forfeit"
        const val FORFEITED_ON_B = "B sent /forfeit instead of only closing the dialog"
        const val LEAVE = "/leave ${Fixture.ROOM_ID}"
    }
}

/** Screenshot points; each has a heading in e2e/qa/scenarios/ForfeitAndLeave.md. */
enum class ForfeitAndLeaveCheckpoint { ForfeitFocused, ConfirmForfeit, DialogClosedWithB, Lost, BackInMenu }
