package com.example.thorshowdown.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TeamPreviewPicksTest {
    @Test
    fun TogglePick_UnpickedSlotWithRoomLeft_IsAddedLast() {
        val picks = listOf(3)

        val toggled = togglePick(picks, slot = 1, count = 3)

        assertEquals(listOf(3, 1), toggled)
    }

    @Test
    fun TogglePick_PickedSlot_IsRemovedAndLaterPicksMoveUp() {
        val picks = listOf(3, 1, 2)

        val toggled = togglePick(picks, slot = 1, count = 3)

        assertEquals(listOf(3, 2), toggled)
    }

    @Test
    fun TogglePick_UnpickedSlotWhenFull_LeavesPicksUnchanged() {
        val picks = listOf(3, 1, 2)

        val toggled = togglePick(picks, slot = 5, count = 3)

        assertEquals(listOf(3, 1, 2), toggled)
    }

    @Test
    fun TogglePick_LeadOnlyWithALeadPicked_ReplacesTheLead() {
        val picks = listOf(4)

        val toggled = togglePick(picks, slot = 2, count = 1)

        assertEquals(listOf(2), toggled)
    }
}
