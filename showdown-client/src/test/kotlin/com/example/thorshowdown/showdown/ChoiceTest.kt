package com.example.thorshowdown.showdown

import org.junit.Assert.assertEquals
import org.junit.Test

class ChoiceTest {
    @Test
    fun Choice_SinglesMoveWithTera_IsOneMoveAction() {
        val choice = Choice.Actions(listOf(SlotChoice.Move(slot = 1, terastallize = true)))

        assertEquals("move 1 terastallize", choice.toProtocol())
    }

    @Test
    fun Choice_DoublesMovesWithTargetsAndTera_JoinsSlotsWithTargetBeforeTera() {
        val choice =
            Choice.Actions(
                listOf(
                    SlotChoice.Move(slot = 2, target = TargetLoc.foe(1)),
                    SlotChoice.Move(slot = 1, target = TargetLoc.ally(1), terastallize = true),
                ),
            )

        assertEquals("move 2 +1, move 1 -1 terastallize", choice.toProtocol())
    }

    @Test
    fun Choice_PassAndSwitch_JoinsSlots() {
        val choice = Choice.Actions(listOf(SlotChoice.Pass, SlotChoice.Switch(slot = 3)))

        assertEquals("pass, switch 3", choice.toProtocol())
    }
}
