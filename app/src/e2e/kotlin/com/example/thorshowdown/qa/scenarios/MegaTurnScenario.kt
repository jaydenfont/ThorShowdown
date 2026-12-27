package com.example.thorshowdown.qa.scenarios

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.qa.Fixture
import com.example.thorshowdown.qa.QaRule
import com.example.thorshowdown.showdown.Gimmick
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Mega Evolution in a National Dex Doubles battle (#29): Charizard is offered Mega Evolution and
 * Terastallization and picks Mega; Metagross could also Mega Evolve, but only one Mega a turn is
 * allowed, so it is offered Tera only and takes it. The next turn the log shows one merged Mega line
 * and no gimmick is offered any more. Spec: e2e/qa/scenarios/MegaTurn.md.
 */
@RunWith(AndroidJUnit4::class)
class MegaTurnScenario {
    @get:Rule val qa = QaRule()

    @Test
    fun MegaTurn_MegaInOneSlotTeraInTheOther_SendsBothAndLogsTheMega() =
        runBlocking<Unit> {
            qa.logInToMenu()
            Fixture.MegaStart.pushTo(qa.server)
            qa.battle.assertSlotPrompt(CHARIZARD)
            qa.battle.assertGimmickOffered(Gimmick.MegaEvolve)
            qa.battle.assertGimmickOffered(Gimmick.Terastallize)
            qa.battle.pickGimmick(Gimmick.MegaEvolve)
            qa.battle.assertMoveShows(HEAT_WAVE, "Left 2× · Right ½×")
            qa.battle.assertMoveShows(SOLAR_BEAM, HALF_AND_NEUTRAL)
            qa.battle.assertMoveShows(AIR_SLASH, HALF_AND_NEUTRAL)
            qa.battle.assertMoveHasNoEffectiveness(PROTECT)
            qa.checkpoint(MegaTurnCheckpoint.MegaPicked)

            qa.battle.chooseMove(HEAT_WAVE)
            qa.battle.assertSlotPrompt(METAGROSS)
            qa.battle.assertGimmickOffered(Gimmick.Terastallize)
            qa.battle.assertNoGimmick(Gimmick.MegaEvolve)
            qa.battle.assertMoveShows(IRON_HEAD, HALF_AND_NEUTRAL)
            qa.battle.assertMoveShows(ZEN_HEADBUTT, "Left 0× · Right 1×")
            qa.battle.assertMoveShows(BULLET_PUNCH, HALF_AND_NEUTRAL)
            qa.battle.assertMoveHasNoEffectiveness(PROTECT)
            qa.checkpoint(MegaTurnCheckpoint.PartnerTeraOnly)
            qa.battle.pickGimmick(Gimmick.Terastallize)
            qa.battle.chooseMove(PROTECT)
            qa.server.awaitSent(MEGA_AND_TERA)

            Fixture.MegaEvolved.pushTo(qa.server)
            qa.battle.assertSlotPrompt(CHARIZARD_MEGA_Y)
            qa.battle.assertNoGimmick(Gimmick.MegaEvolve)
            qa.battle.assertNoGimmick(Gimmick.Terastallize)
            qa.battle.openLog()
            qa.battle.assertLogShows(MEGA_LINE)
            qa.battle.assertLogShows(TERA_LINE)
            qa.checkpoint(MegaTurnCheckpoint.MegaLogged)
        }

    private companion object {
        const val CHARIZARD = "Charizard"
        const val CHARIZARD_MEGA_Y = "Charizard-Mega-Y"
        const val METAGROSS = "Metagross"
        const val HEAT_WAVE = 1
        const val SOLAR_BEAM = 2
        const val AIR_SLASH = 3
        const val IRON_HEAD = 1
        const val ZEN_HEADBUTT = 2
        const val BULLET_PUNCH = 3
        const val PROTECT = 4

        /** Heat Wave hits both foes and Protect targets itself, so neither needs a target. */
        const val MEGA_AND_TERA = "/choose move 1 mega, move 4 terastallize"
        const val HALF_AND_NEUTRAL = "Left ½× · Right 1×"
        const val MEGA_LINE = "Charizard Mega Evolved into Charizard-Mega-Y with its Charizardite Y!"
        const val TERA_LINE = "Metagross Terastallized into the Steel type!"
    }
}

/** Screenshot points; each has a heading in e2e/qa/scenarios/MegaTurn.md. */
enum class MegaTurnCheckpoint { MegaPicked, PartnerTeraOnly, MegaLogged }
