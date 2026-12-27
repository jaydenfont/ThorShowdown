package com.example.thorshowdown.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.data.types.Effectiveness
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.ui.BattleMenuFixtures.AIMED_MOVE
import com.example.thorshowdown.ui.BattleMenuFixtures.LEFT_FOE
import com.example.thorshowdown.ui.BattleMenuFixtures.SmallBottomScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The battle menu's effectiveness labels follow the picked gimmick chip (#49). */
@RunWith(AndroidJUnit4::class)
class PickedGimmickTest {
    @get:Rule val compose = createComposeRule()

    private var screen by mutableStateOf(BottomUiState())

    @Test
    fun GimmickChip_PickedAndCleared_ChangesTheTilesLabelAndBack() {
        show(BattleMenuFixtures.singles())
        val tile = TestTags.move(AIMED_MOVE)
        assertLabel(tile, AS_IT_IS)

        press(CHIP)
        assertLabel(tile, TERASTALLIZED)

        press(CHIP)
        assertLabel(tile, AS_IT_IS)
    }

    @Test
    fun GimmickChip_PickedBeforeAiming_ChangesTheTargetsLabel() {
        show(BattleMenuFixtures.doubles())

        press(CHIP)
        press(TestTags.move(AIMED_MOVE))

        assertLabel(TestTags.target(LEFT_FOE), TERASTALLIZED)
    }

    /** Shows [battle] with every move super effective once Terastallize is picked. */
    private fun show(battle: BattleUiState) {
        screen = BottomUiState(battle = battle.copy(slots = battle.slots.map(::withTeraLabels)))
        compose.setContent { SmallBottomScreen(screen) }
    }

    private fun withTeraLabels(slot: SlotUi): SlotUi {
        val moves =
            slot.moves.map { move ->
                move.copy(
                    foes = move.foes.map { it.copy(effectiveness = SUPER_EFFECTIVE) },
                    targets = move.targets.map { it.copy(effectiveness = SUPER_EFFECTIVE) },
                )
            }
        return slot.copy(movesByGimmick = mapOf(Gimmick.Terastallize to moves))
    }

    private fun press(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun assertLabel(
        tag: String,
        label: String,
    ) {
        compose.onNodeWithTag(tag).assertTextContains(label)
    }

    private companion object {
        val CHIP = TestTags.gimmick(Gimmick.Terastallize)
        val SUPER_EFFECTIVE = Effectiveness.Multiplier(1)
        const val AS_IT_IS = "½× not very effective"
        const val TERASTALLIZED = "2× super effective"
    }
}
