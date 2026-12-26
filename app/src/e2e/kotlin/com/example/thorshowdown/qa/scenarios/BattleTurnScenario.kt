package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.Canaries
import com.example.thorshowdown.qa.Fixture
import com.example.thorshowdown.qa.QaRule
import com.example.thorshowdown.qa.robots.PadKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.seconds

/**
 * Team preview, then one turn of a battle: pick Gengar to lead, confirm, undo and confirm again;
 * then choose a move and undo it, switch to Lucario, which faints, then the
 * forced switch to Landorus-Therian, then opens the battle log and closes it with B (#9). On turn 2 a move is chosen and the
 * connection drops: the app reconnects, rejoins the room and shows the turn as already chosen (#12).
 * Then it drops again and the room is gone: the battle shows as timed out, and Leave returns to the menu.
 * Spec: e2e/qa/scenarios/BattleTurn.md.
 */
@RunWith(AndroidJUnit4::class)
class BattleTurnScenario {
    @get:Rule val qa = QaRule()

    @Test
    fun BattleTurn_PickLeadThenChooseUndoSwitchForcedSwitchLogAndReconnect_SendsEachChoiceAndRejoinsOrExpires() =
        runBlocking {
            // Before login, as in ForfeitAndLeave: B later needs the bottom window to have input focus.
            qa.gamepad.focusBottomScreen()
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
            qa.battle.assertMoveShows(SHADOW_BALL, "2× super effective")
            qa.battle.assertMoveShows(SLUDGE_WAVE, "½× not very effective")
            qa.battle.assertMoveShows(FOCUS_BLAST, "0× no effect")
            qa.battle.assertMoveHasNoEffectiveness(NASTY_PLOT)
            qa.checkpoint(BattleTurnCheckpoint.MovesShown)

            qa.battle.chooseMove(1)
            qa.server.awaitSent(MOVE_1)
            qa.battle.assertWaitingWithUndo()
            qa.checkpoint(BattleTurnCheckpoint.ChoiceSent)

            qa.battle.undo()
            qa.server.awaitSent(UNDO)
            qa.battle.assertMovesShown(count = MOVE_COUNT)

            qa.battle.chooseMove(FOCUS_BLAST)
            qa.server.awaitSent(MOVE_FOCUS_BLAST)
            Fixture.MoveRefused.pushTo(qa.server)
            qa.battle.assertMoveRefused(MOVE_REFUSED_REASON, count = MOVE_COUNT)
            qa.checkpoint(BattleTurnCheckpoint.MoveRefused)
            // Disabled now, so this sends nothing: checked once the next choice has gone out.
            qa.battle.chooseMove(FOCUS_BLAST)

            qa.battle.openParty()
            qa.battle.expandMember(LUCARIO)
            qa.checkpoint(BattleTurnCheckpoint.PartyOpen)
            qa.battle.switchIn(LUCARIO)
            qa.server.awaitSent(SWITCH_TO_LUCARIO)
            assertEquals(1, qa.server.sent.count { MOVE_FOCUS_BLAST in it })

            Fixture.LucarioFaints.pushTo(qa.server)
            qa.battle.assertMustSwitch()
            qa.checkpoint(BattleTurnCheckpoint.ForcedSwitch)

            qa.battle.expandMember(LANDORUS_AFTER_FAINT)
            qa.battle.switchIn(LANDORUS_AFTER_FAINT)
            qa.server.awaitSent(SWITCH_TO_LANDORUS)
            Fixture.TurnTwo.pushTo(qa.server)
            qa.battle.assertMovesShown(count = MOVE_COUNT)
            qa.battle.assertMoveShows(EARTHQUAKE, "1× neutral")
            qa.battle.assertMoveShows(U_TURN, "½× not very effective")
            qa.battle.assertMoveHasNoEffectiveness(STEALTH_ROCK)
            qa.battle.assertMoveShows(STONE_EDGE, "1× neutral")
            qa.checkpoint(BattleTurnCheckpoint.TurnTwo)

            qa.battle.openLog()
            qa.checkpoint(BattleTurnCheckpoint.LogOpen)
            qa.gamepad.press(PadKey.B)
            qa.battle.assertMovesShown(count = MOVE_COUNT)

            qa.battle.chooseMove(1)
            qa.server.awaitSent(MOVE_1)
            qa.battle.assertWaitingWithUndo()
            // Failing sends keep each reconnect attempt failing until the banner has been captured.
            qa.server.failSends = true
            qa.server.drop(NETWORK_LOST)
            qa.battle.assertReconnecting()
            qa.checkpoint(BattleTurnCheckpoint.Reconnecting)

            qa.server.failSends = false
            qa.server.awaitSent(JOIN_ROOM, timeout = RECONNECT_TIMEOUT)
            Fixture.Rejoin.pushTo(qa.server)
            qa.battle.assertReconnected()
            qa.battle.assertWaitingWithUndo()
            qa.checkpoint(BattleTurnCheckpoint.Rejoined)

            qa.server.drop(NETWORK_LOST)
            qa.battle.assertReconnecting()
            qa.server.awaitSent(JOIN_ROOM, timeout = RECONNECT_TIMEOUT)
            Fixture.Expired.pushTo(qa.server)
            qa.battle.assertReconnected()
            qa.battle.assertFinishedWith(TIMED_OUT)
            qa.checkpoint(BattleTurnCheckpoint.Expired)

            qa.battle.leave()
            qa.menu.assertShownFor(Canaries.USERNAME)
            assertTrue(qa.server.sent.none { it.contains(LEAVE_COMMAND) })
            qa.checkpoint(BattleTurnCheckpoint.LeftExpired)
        }

    private companion object {
        const val MOVE_COUNT = 4
        const val TEAM_SIZE = 6

        /** Gengar's moves, against Dragapult. */
        const val SHADOW_BALL = 1
        const val SLUDGE_WAVE = 2
        const val FOCUS_BLAST = 3
        const val NASTY_PLOT = 4

        /** Landorus-Therian's moves. */
        const val EARTHQUAKE = 1
        const val U_TURN = 2
        const val STEALTH_ROCK = 3
        const val STONE_EDGE = 4
        const val GENGAR = 1
        const val TEAM_GENGAR_LEADS = "/choose team 1"
        const val LUCARIO = 2

        /** The server lists the active Pokémon first, so after Lucario came in Landorus is third. */
        const val LANDORUS_AFTER_FAINT = 3
        const val MOVE_1 = "/choose move 1"
        const val MOVE_FOCUS_BLAST = "/choose move 3"
        const val MOVE_REFUSED_REASON = "Gengar's Focus Blast is disabled"
        const val UNDO = "/choose undo"
        const val SWITCH_TO_LUCARIO = "/choose switch 2"
        const val SWITCH_TO_LANDORUS = "/choose switch 3"
        const val NETWORK_LOST = "network lost"
        const val JOIN_ROOM = "/join ${Fixture.ROOM_ID}"
        const val LEAVE_COMMAND = "/leave"
        const val TIMED_OUT = "timed out and ended"

        /** Attempts come 1, 2, 4, 8, then every 10 s after the drop, and the checkpoint takes a few seconds. */
        val RECONNECT_TIMEOUT = 30.seconds
    }
}

/** Screenshot points; each has a heading in e2e/qa/scenarios/BattleTurn.md. */
enum class BattleTurnCheckpoint {
    PreviewShown,
    LeadPicked,
    PreviewSent,
    MovesShown,
    ChoiceSent,
    MoveRefused,
    PartyOpen,
    ForcedSwitch,
    TurnTwo,
    LogOpen,
    Reconnecting,
    Rejoined,
    Expired,
    LeftExpired,
}
