package com.example.thorshowdown.ui

import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.SlotChoice

/**
 * The turn being put together, one pick per active slot left to right, before it is sent as one
 * choice. [SlotMode.Pass] slots are filled in automatically. It follows the server's rules: each
 * gimmick (Mega Evolution, Terastallization…) once per turn, a benched Pokémon switched in by one slot
 * only, and a forced switch may pass only when the bench can't fill every slot that must switch.
 */
data class TurnDraft private constructor(
    private val slots: List<SlotUi>,
    /** Party slots (1-based) that could switch in this turn: healthy and not on the field. */
    private val bench: Set<Int>,
    /** Picks so far, in slot order. */
    val picks: List<SlotChoice>,
) {
    /** The slot to decide next, or null once every slot has a pick. */
    val current: SlotUi? get() = slots.getOrNull(picks.size)

    /** True once every slot has a pick: the turn can be sent. */
    val isComplete: Boolean get() = slots.isNotEmpty() && picks.size == slots.size

    /** True when a pick the player made (not an automatic pass) can be taken back. */
    val canGoBack: Boolean get() = picks.indices.any { slots[it].mode != SlotMode.Pass }

    /** The current slot's gimmicks, without any an earlier slot already uses this turn. */
    val gimmicks: List<GimmickOption>
        get() {
            val used = picks.mapNotNull { (it as? SlotChoice.Move)?.gimmick }.toSet()
            return current?.gimmicks.orEmpty().filterNot { it.gimmick in used }
        }

    /** True when the current slot must switch but the bench is too short for every such slot. */
    val canPass: Boolean
        get() {
            val slot = current ?: return false
            if (slot.mode != SlotMode.Switch) return false
            val mustSwitchLeft = slots.drop(picks.size).count { it.mode == SlotMode.Switch }
            return mustSwitchLeft > availableBench().size
        }

    /** True when the current slot can switch to party slot [partySlot]. */
    fun canSwitchIn(partySlot: Int): Boolean = current?.canSwitch == true && partySlot in availableBench()

    /** This draft with [choice] for the current slot, then any passes that follow. */
    fun pick(choice: SlotChoice): TurnDraft = copy(picks = picks + choice).withAutomaticPasses()

    /** This draft without the player's last pick (and the automatic passes after it). */
    fun back(): TurnDraft {
        val lastPicked = picks.indices.lastOrNull { slots[it].mode != SlotMode.Pass } ?: return this
        return copy(picks = picks.take(lastPicked))
    }

    private fun availableBench(): Set<Int> = bench - picks.filterIsInstance<SlotChoice.Switch>().map { it.slot }.toSet()

    private fun withAutomaticPasses(): TurnDraft {
        var draft = this
        while (draft.current?.mode == SlotMode.Pass) draft = draft.copy(picks = draft.picks + SlotChoice.Pass)
        return draft
    }

    companion object {
        /** A new turn for [slots], switching in from party slots [bench]. */
        fun start(
            slots: List<SlotUi>,
            bench: Set<Int>,
        ): TurnDraft = TurnDraft(slots, bench, picks = emptyList()).withAutomaticPasses()
    }
}
