package com.example.thorshowdown.ui

import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.SlotChoice
import com.example.thorshowdown.showdown.TargetLoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The turn being put together slot by slot before it is sent (#28). */
class TurnDraftTest {
    @Test
    fun TurnDraft_NewDoublesTurn_StartsAtTheFirstSlotWithNothingPicked() {
        val draft = TurnDraft.start(listOf(choose(1), choose(2)), BENCH)

        assertEquals(1, draft.current?.position)
        assertEquals(emptyList<SlotChoice>(), draft.picks)
        assertFalse(draft.isComplete)
        assertFalse(draft.canGoBack)
    }

    @Test
    fun TurnDraft_PickFirstSlot_MovesToTheSecond() {
        val draft = TurnDraft.start(listOf(choose(1), choose(2)), BENCH)

        val next = draft.pick(SlotChoice.Move(1, TargetLoc.foe(1)))

        assertEquals(2, next.current?.position)
        assertFalse(next.isComplete)
        assertTrue(next.canGoBack)
    }

    @Test
    fun TurnDraft_PickBothSlots_IsCompleteWithPicksInSlotOrder() {
        val draft = TurnDraft.start(listOf(choose(1), choose(2)), BENCH)

        val done = draft.pick(SlotChoice.Move(1, TargetLoc.foe(1))).pick(SlotChoice.Switch(3))

        assertTrue(done.isComplete)
        assertNull(done.current)
        assertEquals(listOf(SlotChoice.Move(1, TargetLoc.foe(1)), SlotChoice.Switch(3)), done.picks)
    }

    @Test
    fun TurnDraft_SinglesTurn_OnePickCompletesIt() {
        val draft = TurnDraft.start(listOf(choose(1)), BENCH)

        val done = draft.pick(SlotChoice.Move(2))

        assertTrue(done.isComplete)
        assertEquals(listOf(SlotChoice.Move(2)), done.picks)
    }

    @Test
    fun TurnDraft_FirstSlotPasses_StartsAtTheSecondWithThePassAlreadyPicked() {
        val draft = TurnDraft.start(listOf(pass(1), choose(2)), BENCH)

        assertEquals(2, draft.current?.position)
        assertEquals(listOf(SlotChoice.Pass), draft.picks)
        assertFalse(draft.canGoBack)
    }

    @Test
    fun TurnDraft_SecondSlotPasses_PickingTheFirstCompletesTheTurn() {
        val draft = TurnDraft.start(listOf(choose(1), pass(2)), BENCH)

        val done = draft.pick(SlotChoice.Move(1))

        assertTrue(done.isComplete)
        assertEquals(listOf(SlotChoice.Move(1), SlotChoice.Pass), done.picks)
    }

    @Test
    fun TurnDraft_BackAfterTheFirstPick_ReturnsToTheFirstSlot() {
        val draft = TurnDraft.start(listOf(choose(1), choose(2)), BENCH).pick(SlotChoice.Move(1))

        val back = draft.back()

        assertEquals(1, back.current?.position)
        assertEquals(emptyList<SlotChoice>(), back.picks)
    }

    @Test
    fun TurnDraft_BackPastAnAutomaticPass_ReturnsToTheLastSlotThePlayerPicked() {
        val draft = TurnDraft.start(listOf(pass(1), choose(2), pass(3)), BENCH).pick(SlotChoice.Move(1))

        val back = draft.back()

        assertEquals(2, back.current?.position)
        assertEquals(listOf(SlotChoice.Pass), back.picks)
    }

    @Test
    fun TurnDraft_TeraPickedForTheFirstSlot_TheSecondSlotCannotTerastallize() {
        val draft = TurnDraft.start(listOf(choose(1, TERA_STEEL), choose(2, TERA_WATER)), BENCH)

        val next = draft.pick(SlotChoice.Move(1, gimmick = Gimmick.Terastallize))

        assertEquals(listOf(TERA_STEEL), draft.gimmicks)
        assertEquals(emptyList<GimmickOption>(), next.gimmicks)
    }

    @Test
    fun TurnDraft_FirstSlotMovedWithoutTera_TheSecondSlotCanTerastallize() {
        val draft = TurnDraft.start(listOf(choose(1, TERA_STEEL), choose(2, TERA_WATER)), BENCH)

        val next = draft.pick(SlotChoice.Move(1))

        assertEquals(listOf(TERA_WATER), next.gimmicks)
    }

    @Test
    fun TurnDraft_MegaPickedForTheFirstSlot_TheSecondSlotCanStillTerastallize() {
        val draft = TurnDraft.start(listOf(choose(1, MEGA, TERA_STEEL), choose(2, MEGA, TERA_WATER)), BENCH)

        val next = draft.pick(SlotChoice.Move(1, gimmick = Gimmick.MegaEvolve))

        assertEquals(listOf(TERA_WATER), next.gimmicks)
    }

    @Test
    fun TurnDraft_BackAfterMega_OffersMegaAgain() {
        val draft = TurnDraft.start(listOf(choose(1, MEGA), choose(2, MEGA)), BENCH)

        val back = draft.pick(SlotChoice.Move(1, gimmick = Gimmick.MegaEvolve)).back()

        assertEquals(listOf(MEGA), back.gimmicks)
    }

    @Test
    fun TurnDraft_FirstSlotSwitchesInAPokemon_TheSecondSlotCannotSwitchInTheSameOne() {
        val draft = TurnDraft.start(listOf(choose(1), choose(2)), BENCH)

        val next = draft.pick(SlotChoice.Switch(3))

        assertTrue(draft.canSwitchIn(3))
        assertFalse(next.canSwitchIn(3))
        assertTrue(next.canSwitchIn(4))
    }

    @Test
    fun TurnDraft_TrappedSlot_CannotSwitchInAnyone() {
        val draft = TurnDraft.start(listOf(choose(1, canSwitch = false), choose(2)), BENCH)

        assertFalse(draft.canSwitchIn(3))
    }

    @Test
    fun TurnDraft_PokemonNotOnTheBench_CannotBeSwitchedIn() {
        val draft = TurnDraft.start(listOf(choose(1), choose(2)), BENCH)

        assertFalse(draft.canSwitchIn(1))
    }

    @Test
    fun TurnDraft_TwoMustSwitchWithTwoOnTheBench_NeitherCanPass() {
        val draft = TurnDraft.start(listOf(mustSwitch(1), mustSwitch(2)), BENCH)

        assertFalse(draft.canPass)
        assertFalse(draft.pick(SlotChoice.Switch(3)).canPass)
    }

    @Test
    fun TurnDraft_TwoMustSwitchWithOneOnTheBench_EitherCanPass() {
        val draft = TurnDraft.start(listOf(mustSwitch(1), mustSwitch(2)), setOf(3))

        assertTrue(draft.canPass)
        assertTrue(draft.pick(SlotChoice.Switch(3)).canPass)
        assertFalse(draft.pick(SlotChoice.Pass).canPass)
    }

    @Test
    fun TurnDraft_ChooseSlot_CannotPass() {
        val draft = TurnDraft.start(listOf(choose(1)), BENCH)

        assertFalse(draft.canPass)
    }

    private fun choose(
        position: Int,
        vararg gimmicks: GimmickOption,
        canSwitch: Boolean = true,
    ) = SlotUi(position, SPECIES, SlotMode.Choose, moves = emptyList(), gimmicks = gimmicks.toList(), canSwitch = canSwitch)

    private fun mustSwitch(position: Int) =
        SlotUi(position, SPECIES, SlotMode.Switch, moves = emptyList(), gimmicks = emptyList(), canSwitch = true)

    private fun pass(position: Int) =
        SlotUi(position, SPECIES, SlotMode.Pass, moves = emptyList(), gimmicks = emptyList(), canSwitch = false)

    private companion object {
        const val SPECIES = "Gholdengo"
        val TERA_STEEL = GimmickOption(Gimmick.Terastallize, teraType = "Steel")
        val TERA_WATER = GimmickOption(Gimmick.Terastallize, teraType = "Water")
        val MEGA = GimmickOption(Gimmick.MegaEvolve)

        /** Party slots 3 and 4: healthy and not on the field. */
        val BENCH = setOf(3, 4)
    }
}
