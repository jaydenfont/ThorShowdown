package com.example.thorshowdown.showdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveTargetTest {
    @Test
    fun MoveTarget_NormalFromLeftSlotInDoubles_HitsEitherFoeOrTheAlly() {
        val targets = MoveTarget.Normal.validTargets(ourSlot = LEFT, slotsPerSide = DOUBLES)

        assertEquals(listOf(TargetLoc.foe(1), TargetLoc.foe(2), TargetLoc.ally(2)), targets)
    }

    @Test
    fun MoveTarget_NormalFromRightSlotInDoubles_HitsEitherFoeOrTheAlly() {
        val targets = MoveTarget.Normal.validTargets(ourSlot = RIGHT, slotsPerSide = DOUBLES)

        assertEquals(listOf(TargetLoc.foe(1), TargetLoc.foe(2), TargetLoc.ally(1)), targets)
    }

    @Test
    fun MoveTarget_AdjacentFoeInDoubles_HitsOnlyFoes() {
        val targets = MoveTarget.AdjacentFoe.validTargets(ourSlot = LEFT, slotsPerSide = DOUBLES)

        assertEquals(listOf(TargetLoc.foe(1), TargetLoc.foe(2)), targets)
    }

    @Test
    fun MoveTarget_AdjacentAllyInDoubles_HitsOnlyTheAlly() {
        val targets = MoveTarget.AdjacentAlly.validTargets(ourSlot = LEFT, slotsPerSide = DOUBLES)

        assertEquals(listOf(TargetLoc.ally(2)), targets)
    }

    @Test
    fun MoveTarget_AdjacentAllyOrSelfInDoubles_HitsTheAllyOrItself() {
        val targets = MoveTarget.AdjacentAllyOrSelf.validTargets(ourSlot = LEFT, slotsPerSide = DOUBLES)

        assertEquals(listOf(TargetLoc.ally(1), TargetLoc.ally(2)), targets)
    }

    @Test
    fun MoveTarget_AnyInDoubles_HitsAnyoneButItself() {
        val targets = MoveTarget.Any.validTargets(ourSlot = RIGHT, slotsPerSide = DOUBLES)

        assertEquals(listOf(TargetLoc.foe(1), TargetLoc.foe(2), TargetLoc.ally(1)), targets)
    }

    @Test
    fun MoveTarget_SpreadAndSelfMoves_NeedNoTarget() {
        val noChoice = listOf(MoveTarget.AllAdjacentFoes, MoveTarget.AllAdjacent, MoveTarget.Self, MoveTarget.RandomNormal)

        val targets = noChoice.map { it.validTargets(ourSlot = LEFT, slotsPerSide = DOUBLES) }

        assertTrue(targets.all { it.isEmpty() })
        assertTrue(noChoice.none { it.needsChoice })
    }

    @Test
    fun MoveTarget_NormalInSingles_NeedsNoTarget() {
        val targets = MoveTarget.Normal.validTargets(ourSlot = LEFT, slotsPerSide = SINGLES)

        assertEquals(emptyList<TargetLoc>(), targets)
    }

    @Test
    fun MoveTarget_UnknownWireName_IsUnknownAndNeedsNoChoice() {
        val target = MoveTarget.fromWireName("somethingNew")

        assertEquals(MoveTarget.Unknown, target)
        assertFalse(target.needsChoice)
    }

    @Test
    fun TargetLoc_FoeAndAlly_ReadAsSignedProtocolLocations() {
        val foe = TargetLoc.foe(2)
        val ally = TargetLoc.ally(1)

        assertEquals(listOf("+2", "-1"), listOf(foe.toProtocol(), ally.toProtocol()))
        assertEquals(listOf(true, false), listOf(foe.isFoe, ally.isFoe))
        assertEquals(listOf(2, 1), listOf(foe.slot, ally.slot))
    }

    private companion object {
        const val LEFT = 1
        const val RIGHT = 2
        const val SINGLES = 1
        const val DOUBLES = 2
    }
}
