package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.Fixture
import com.example.thorshowdown.qa.QaRule
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Team preview, then one turn of a battle: pick Gengar to lead, confirm, undo and confirm again;
 * then choose a move and undo it, switch to Lucario, which faints, then the
 * forced switch to Landorus-Therian, then opens the battle log. Spec: e2e/qa/scenarios/BattleTurn.md.
 */
@RunWith(AndroidJUnit4::class)
class BattleTurnScenario {
    @get:Rule val qa = QaRule()

    @Test
    fun BattleTurn_PickLeadThenChooseUndoSwitchAndForcedSwitch_SendsEachChoice() =
        runBlocking {
            qa.logInToMenu()
            Fixture.TeamPreview.pushTo(qa.server)
            qa.battle.assertTeamPreview(teamSize = TEAM_SIZE)
            qa.checkpoint(BattleTurnCheckpoint.PreviewShown)

            qa.battle.pickForTeam(GENGAR)
            qa.checkpoint(BattleTurnCheckpoint.LeadPicked)
            qa.battle.confirmTeam()
            qa.server.awaitSent(TEAM_GENGAR_LEADS)
            qa.battle.assertWaitingWithUndo()
            qa.checkpoint(BattleTurnCheckpoint.PreviewSent)

            qa.battle.undo()
            qa.server.awaitSent(UNDO)
            qa.battle.confirmTeam()
            qa.server.awaitSent(TEAM_GENGAR_LEADS)

            Fixture.TurnOne.pushTo(qa.server)
            qa.battle.assertMovesShown(count = MOVE_COUNT)
            qa.checkpoint(BattleTurnCheckpoint.MovesShown)

            qa.battle.chooseMove(1)
            qa.server.awaitSent(MOVE_1)
            qa.battle.assertWaitingWithUndo()
            qa.checkpoint(BattleTurnCheckpoint.ChoiceSent)

            qa.battle.undo()
            qa.server.awaitSent(UNDO)
            qa.battle.assertMovesShown(count = MOVE_COUNT)

            qa.battle.openParty()
            qa.battle.expandMember(LUCARIO)
            qa.checkpoint(BattleTurnCheckpoint.PartyOpen)
            qa.battle.switchIn(LUCARIO)
            qa.server.awaitSent(SWITCH_TO_LUCARIO)

            Fixture.LucarioFaints.pushTo(qa.server)
            qa.battle.assertMustSwitch()
            qa.checkpoint(BattleTurnCheckpoint.ForcedSwitch)

            qa.battle.expandMember(LANDORUS_AFTER_FAINT)
            qa.battle.switchIn(LANDORUS_AFTER_FAINT)
            qa.server.awaitSent(SWITCH_TO_LANDORUS)
            Fixture.TurnTwo.pushTo(qa.server)
            qa.battle.assertMovesShown(count = MOVE_COUNT)
            qa.checkpoint(BattleTurnCheckpoint.TurnTwo)

            qa.battle.openLog()
            qa.checkpoint(BattleTurnCheckpoint.LogOpen)
            qa.battle.back()
            qa.battle.assertMovesShown(count = MOVE_COUNT)
        }

    private companion object {
        const val MOVE_COUNT = 4
        const val TEAM_SIZE = 6
        const val GENGAR = 1
        const val TEAM_GENGAR_LEADS = "/choose team 1"
        const val LUCARIO = 2

        /** The server lists the active Pokémon first, so after Lucario came in Landorus is third. */
        const val LANDORUS_AFTER_FAINT = 3
        const val MOVE_1 = "/choose move 1"
        const val UNDO = "/choose undo"
        const val SWITCH_TO_LUCARIO = "/choose switch 2"
        const val SWITCH_TO_LANDORUS = "/choose switch 3"
    }
}

/** Screenshot points; each has a heading in e2e/qa/scenarios/BattleTurn.md. */
enum class BattleTurnCheckpoint { PreviewShown, LeadPicked, PreviewSent, MovesShown, ChoiceSent, PartyOpen, ForcedSwitch, TurnTwo, LogOpen }
