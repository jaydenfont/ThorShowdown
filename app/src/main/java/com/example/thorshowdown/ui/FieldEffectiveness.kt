package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.FieldPokemon
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.data.types.AbilityId
import com.example.thorshowdown.data.types.BaseTyping
import com.example.thorshowdown.data.types.Effectiveness
import com.example.thorshowdown.data.types.EffectivenessCalculator
import com.example.thorshowdown.data.types.FieldTyping
import com.example.thorshowdown.data.types.MoveId
import com.example.thorshowdown.data.types.MoveUser
import com.example.thorshowdown.data.types.TypeData
import com.example.thorshowdown.data.types.UsedMove
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.MoveSlot
import com.example.thorshowdown.showdown.MoveTarget
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.SidePokemon
import com.example.thorshowdown.showdown.TargetLoc

/** How a move fares against the foe in [column] (1-based from the left as the player sees the field). */
data class FoeEffectiveness(
    val column: Int,
    val effectiveness: Effectiveness,
)

/** How our moves fare against the Pokémon in each position of [session]'s field; [slotCount] is per side. */
internal class FieldEffectiveness(
    private val session: BattleSession,
    typeData: TypeData,
    private val slotCount: Int,
) {
    private val calculator = EffectivenessCalculator(typeData, session.generation, session.inverse)
    private val ourSide = session.request?.side

    /** The foes [move] could be judged against, left to right; none for moves that only reach our own side. */
    fun onFoes(
        move: MoveSlot,
        info: MoveInfo?,
        position: Int,
        gimmick: GimmickOption?,
    ): List<FoeEffectiveness> {
        if (move.target in OUR_SIDE_ONLY) return emptyList()
        return (slotCount downTo 1).mapNotNull { slot ->
            onTarget(move, info, position, gimmick, TargetLoc.foe(slot))?.let { FoeEffectiveness(foeColumn(slot, slotCount), it) }
        }
    }

    /** How [move], used from our [position] with [gimmick] picked, fares against [target]; null when there's no telling. */
    fun onTarget(
        move: MoveSlot,
        info: MoveInfo?,
        position: Int,
        gimmick: GimmickOption?,
        target: TargetLoc,
    ): Effectiveness? {
        if (info == null) return null
        val typing = (if (target.isFoe) foeTyping(target.slot) else allyTyping(move, target.slot)) ?: return null
        return calculator.of(UsedMove(move.id, move.move, info), userAt(position, gimmick), typing)
    }

    /** The field shows temporary forms the request doesn't, such as Morpeko-Hangry. */
    private fun userAt(
        position: Int,
        gimmick: GimmickOption?,
    ): MoveUser {
        val shown = ourSide?.id?.let { session.field.at(it, position) }
        val ours = ourPokemon(position)
        return MoveUser(shown?.species ?: ours?.species, shown?.typing, ours?.knownAbility.orEmpty(), gimmick)
    }

    private fun foeTyping(slot: Int): FieldTyping? = opponentOf(ourSide?.id)?.let { session.field.at(it, slot) }?.reachableTyping

    private fun allyTyping(
        move: MoveSlot,
        slot: Int,
    ): FieldTyping? {
        val ally = ourPokemon(slot) ?: return null
        // Pollen Puff heals an ally.
        if (move.id == MoveId.POLLEN_PUFF || ally.commanding || PokemonCondition.parse(ally.condition).fainted) return null
        val typing = ourSide?.id?.let { session.field.at(it, slot) }?.reachableTyping ?: return null
        val disguised = ally.knownAbility == AbilityId.ILLUSION && typing.base is BaseTyping.OfSpecies
        return if (disguised) typing.copy(base = BaseTyping.OfSpecies(ally.species)) else typing
    }

    /** Null when a move aimed at it would fail: it fainted or is commanding. */
    private val FieldPokemon.reachableTyping: FieldTyping? get() = typing.takeUnless { fainted || commanding }

    private fun ourPokemon(position: Int): SidePokemon? = ourSide?.pokemon?.getOrNull(position - 1)

    private val SidePokemon.species: String get() = PokemonDetails.parse(details).species

    private val SidePokemon.knownAbility: String get() = ability.ifEmpty { baseAbility }

    private companion object {
        val OUR_SIDE_ONLY =
            setOf(
                MoveTarget.AdjacentAlly,
                MoveTarget.AdjacentAllyOrSelf,
                MoveTarget.Allies,
                MoveTarget.AllySide,
                MoveTarget.AllyTeam,
            )
    }
}
