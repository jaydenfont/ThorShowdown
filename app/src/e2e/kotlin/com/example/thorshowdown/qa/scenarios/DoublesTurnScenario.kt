package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.Fixture
import com.example.thorshowdown.qa.QaRule
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.TargetLoc
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A VGC doubles battle (#28): bring four at team preview; on turn 1 aim Gholdengo's Shadow Ball, go
 * Back, Terastallize into Make It Rain instead, aim Amoonguss's Spore, and send both as one choice;
 * later both faint with one Pokémon left, so one slot switches and the other passes. Then (#37) the
 * opponent's Ally Switch swaps the names in the target picker, their Tatsugiri commands their Dondozo
 * (still a target, labelled), and the log shows both.
 * Spec: e2e/qa/scenarios/DoublesTurn.md.
 */
@RunWith(AndroidJUnit4::class)
class DoublesTurnScenario {
    @get:Rule val qa = QaRule()

    @Test
    fun DoublesTurn_PickTargetsGoBackTeraAndPass_SendsOneChoicePerTurn() =
        runBlocking<Unit> {
            qa.logInToMenu()
            Fixture.DoublesTeamPreview.pushTo(qa.server)
            qa.battle.assertTeamPreview(teamSize = TEAM_SIZE)
            BROUGHT.forEach(qa.battle::pickForTeam)
            qa.checkpoint(DoublesTurnCheckpoint.FourPicked)
            qa.battle.confirmTeam()
            qa.server.awaitSent(TEAM)

            Fixture.DoublesTurnOne.pushTo(qa.server)
            qa.battle.assertSlotPrompt(GHOLDENGO)
            qa.battle.assertMovesShown(count = MOVE_COUNT)
            qa.battle.assertMoveShows(MAKE_IT_RAIN, "Left 1× · Right 1×")
            qa.battle.assertMoveShows(SHADOW_BALL, "Left 0× · Right 1×")
            qa.battle.assertMoveHasNoEffectiveness(NASTY_PLOT)
            qa.battle.assertMoveHasNoEffectiveness(PROTECT)
            qa.checkpoint(DoublesTurnCheckpoint.FirstSlot)

            qa.battle.chooseMove(SHADOW_BALL)
            qa.battle.assertTargets(enabled = listOf(GARCHOMP, FARIGIRAF, AMOONGUSS))
            qa.battle.assertTargetLabel(FARIGIRAF, NO_EFFECT)
            qa.battle.assertTargetLabel(GARCHOMP, NEUTRAL)
            qa.battle.assertTargetLabel(AMOONGUSS, NEUTRAL)
            qa.checkpoint(DoublesTurnCheckpoint.TargetPicker)
            qa.battle.chooseTarget(GARCHOMP)
            qa.battle.assertSlotPrompt(AMOONGUSS_NAME)
            qa.battle.assertMoveShows(POLLEN_PUFF, "Left 2× · Right 1×")
            listOf(SPORE, RAGE_POWDER, PROTECT).forEach(qa.battle::assertMoveHasNoEffectiveness)
            qa.checkpoint(DoublesTurnCheckpoint.SecondSlot)

            qa.battle.openParty()
            qa.battle.assertPartyReplacing(AMOONGUSS_NAME)
            qa.checkpoint(DoublesTurnCheckpoint.PartyForSecondSlot)
            qa.battle.back()
            qa.battle.assertSlotPrompt(AMOONGUSS_NAME)

            qa.battle.backToPreviousSlot()
            qa.battle.assertSlotPrompt(GHOLDENGO)
            qa.battle.pickGimmick(Gimmick.Terastallize)
            qa.battle.chooseMove(MAKE_IT_RAIN)
            qa.battle.assertSlotPrompt(AMOONGUSS_NAME)
            qa.battle.assertNoGimmick(Gimmick.Terastallize)
            qa.checkpoint(DoublesTurnCheckpoint.TeraTaken)

            qa.battle.chooseMove(SPORE)
            qa.battle.assertTargets(enabled = listOf(GARCHOMP, FARIGIRAF, GHOLDENGO_ALLY))
            qa.battle.assertNoSlotBack()
            listOf(GARCHOMP, FARIGIRAF, GHOLDENGO_ALLY).forEach(qa.battle::assertTargetHasNoEffectiveness)
            qa.checkpoint(DoublesTurnCheckpoint.SecondTargetPicker)
            qa.battle.chooseTarget(FARIGIRAF)
            qa.server.awaitSent(TURN_ONE)
            qa.battle.assertWaitingWithUndo()
            qa.checkpoint(DoublesTurnCheckpoint.ChoiceSent)

            Fixture.DoublesBothFaint.pushTo(qa.server)
            qa.battle.assertMustReplace(GHOLDENGO)
            qa.battle.assertPassOffered()
            qa.checkpoint(DoublesTurnCheckpoint.ReplaceFirst)

            qa.battle.expandMember(RILLABOOM)
            qa.battle.switchIn(RILLABOOM)
            qa.battle.assertMustReplace(AMOONGUSS_NAME)
            qa.battle.assertPassOffered()
            qa.battle.assertCannotSwitchIn(RILLABOOM)
            qa.checkpoint(DoublesTurnCheckpoint.PassOnly)
            qa.battle.pass()
            qa.server.awaitSent(SWITCH_AND_PASS)

            Fixture.DoublesAllySwitch.pushTo(qa.server)
            qa.battle.assertSlotPrompt(RILLABOOM_NAME)
            qa.battle.chooseMove(WOOD_HAMMER)
            qa.battle.assertTargets(enabled = listOf(FOE_RIGHT, FOE_LEFT), disabled = listOf(AMOONGUSS))
            qa.battle.assertTargetLabel(FOE_LEFT, GARCHOMP_SWAPPED)
            qa.battle.assertTargetLabel(FOE_LEFT, NEUTRAL)
            qa.battle.assertTargetLabel(FOE_RIGHT, NEUTRAL)
            qa.battle.assertTargetHasNoEffectiveness(AMOONGUSS)
            qa.checkpoint(DoublesTurnCheckpoint.SwappedTargets)
            qa.battle.chooseTarget(FOE_LEFT)
            qa.server.awaitSent(WOOD_HAMMER_LEFT)

            Fixture.DoublesCommander.pushTo(qa.server)
            qa.battle.assertSlotPrompt(RILLABOOM_NAME)
            qa.battle.chooseMove(WOOD_HAMMER)
            qa.battle.assertTargets(enabled = listOf(FOE_RIGHT, FOE_LEFT), disabled = listOf(AMOONGUSS))
            qa.battle.assertTargetLabel(FOE_RIGHT, TATSUGIRI_COMMANDING)
            qa.battle.assertTargetLabel(FOE_LEFT, SUPER_EFFECTIVE)
            qa.battle.assertTargetHasNoEffectiveness(FOE_RIGHT)
            qa.checkpoint(DoublesTurnCheckpoint.CommandingTarget)
            qa.battle.cancelTarget()
            qa.battle.assertSlotPrompt(RILLABOOM_NAME)

            qa.battle.openLog()
            qa.battle.assertLogShows(COMMANDING_LINE)
            qa.battle.assertLogShows(SWAP_LINE)
            qa.checkpoint(DoublesTurnCheckpoint.CommanderLogged)
            qa.battle.back()
            qa.battle.assertSlotPrompt(RILLABOOM_NAME)
            qa.battle.chooseMove(WOOD_HAMMER)
            qa.battle.chooseTarget(FOE_RIGHT)
            qa.server.awaitSent(WOOD_HAMMER_RIGHT)
        }

    private companion object {
        const val TEAM_SIZE = 6
        const val MOVE_COUNT = 4

        /** Gholdengo, Amoonguss, Rillaboom and Incineroar, in team order. */
        val BROUGHT = listOf(1, 2, 3, 5)
        const val TEAM = "/choose team 1,2,3,5"
        const val GHOLDENGO = "Gholdengo"
        const val AMOONGUSS_NAME = "Amoonguss"
        const val MAKE_IT_RAIN = 1
        const val SHADOW_BALL = 2
        const val NASTY_PLOT = 3
        const val SPORE = 1
        const val RAGE_POWDER = 2
        const val POLLEN_PUFF = 3

        /** Gholdengo's and Amoonguss's last move. */
        const val PROTECT = 4
        const val NO_EFFECT = "0× no effect"
        const val NEUTRAL = "1× neutral"
        const val SUPER_EFFECTIVE = "2× super effective"
        val GARCHOMP = TargetLoc.foe(1)
        val FARIGIRAF = TargetLoc.foe(2)
        val AMOONGUSS = TargetLoc.ally(2)
        val GHOLDENGO_ALLY = TargetLoc.ally(1)
        const val TURN_ONE = "/choose move 1 terastallize, move 1 +2"

        /** Party slot 3 in the request after the faint (the brought four, in team order). */
        const val RILLABOOM = 3
        const val SWITCH_AND_PASS = "/choose switch 3, pass"

        const val RILLABOOM_NAME = "Rillaboom"
        const val WOOD_HAMMER = 3

        /** The opponent's positions as the player sees them: +1 is on the right, across from our -2. */
        val FOE_RIGHT = TargetLoc.foe(1)
        val FOE_LEFT = TargetLoc.foe(2)

        /** After Ally Switch Garchomp is in p2b, which is on the left. */
        const val GARCHOMP_SWAPPED = "Garchomp (foe, left)"
        const val TATSUGIRI_COMMANDING = "Tatsugiri (foe, right, commanding)"
        const val COMMANDING_LINE = "The opposing Tatsugiri is now commanding its ally Dondozo."
        const val SWAP_LINE = "The opposing Farigiraf switched places with its ally."

        /** Amoonguss's slot fainted with nobody to replace it, so it passes. */
        const val WOOD_HAMMER_LEFT = "/choose move 3 +2, pass"
        const val WOOD_HAMMER_RIGHT = "/choose move 3 +1, pass"
    }
}

/** Screenshot points; each has a heading in e2e/qa/scenarios/DoublesTurn.md. */
enum class DoublesTurnCheckpoint {
    FourPicked,
    FirstSlot,
    TargetPicker,
    SecondSlot,
    PartyForSecondSlot,
    TeraTaken,
    SecondTargetPicker,
    ChoiceSent,
    ReplaceFirst,
    PassOnly,
    SwappedTargets,
    CommandingTarget,
    CommanderLogged,
}
