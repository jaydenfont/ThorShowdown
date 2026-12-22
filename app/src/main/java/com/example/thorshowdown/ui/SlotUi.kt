package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.showdown.ActivePokemon
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.MoveDisabled
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.SidePokemon
import com.example.thorshowdown.showdown.TargetLoc

/** What one active position decides this turn. */
enum class SlotMode {
    /** Use a move or switch out. */
    Choose,

    /** Its Pokémon fainted (or, in doubles, was forced out): pick who replaces it. */
    Switch,

    /**
     * Nothing to decide (fainted or commanding in a move request, or not forced out in a switch request);
     * sent as `pass`.
     */
    Pass,
}

/**
 * One active position (1-based, left to right as the player sees their side) and what it can do.
 * [canSwitch] is false while trapped, and true for a [SlotMode.Switch] slot. [commanding] is true while
 * our Tatsugiri is inside its Dondozo (Commander): the slot passes until the Dondozo faints.
 */
data class SlotUi(
    val position: Int,
    val species: String,
    val mode: SlotMode,
    val moves: List<MoveButton>,
    /**
     * The gimmicks (Mega Evolution, Terastallization…) this slot may use with its move this turn; empty
     * unless it is choosing. [TurnDraft] removes any another slot already uses this turn.
     */
    val gimmicks: List<GimmickOption>,
    val canSwitch: Boolean,
    val commanding: Boolean = false,
)

/** Which side of the field a target is on, from the player's point of view. */
enum class TargetSide { Foe, Ally, Self }

/**
 * One position a move can be aimed at. [column] is 1-based from the left as the player sees the field
 * (the opponent's first position is across from our last). [species] is null when nobody has been
 * there; [enabled] is false then and when the Pokémon there has fainted. [commanding] marks a Tatsugiri
 * inside its Dondozo: it can still be picked, but moves aimed at it fail.
 */
data class TargetOption(
    val target: TargetLoc,
    val species: String?,
    val side: TargetSide,
    val column: Int,
    val enabled: Boolean,
    val commanding: Boolean = false,
)

/** Builds [SlotUi]s from the session's request, naming targets from its field. */
internal class SlotsBuilder(
    private val session: BattleSession,
    private val phase: BattlePhase,
    private val moveData: Map<String, MoveInfo>,
) {
    private val request: BattleRequest? = session.request
    private val ourTeam: List<SidePokemon> = request?.side?.pokemon.orEmpty()
    private val slotCount: Int = request?.let { maxOf(it.active.size, it.forceSwitch.size) } ?: 0

    fun build(): List<SlotUi> = (1..slotCount).map(::slotAt)

    private fun slotAt(position: Int): SlotUi {
        val active = request?.active?.getOrNull(position - 1)
        val mode = modeOf(position)
        return SlotUi(
            position = position,
            species = ourSpecies(position).orEmpty(),
            mode = mode,
            moves = movesOf(active, position, choosing = phase == BattlePhase.Choose && mode == SlotMode.Choose),
            gimmicks =
                active
                    ?.gimmicks
                    .orEmpty()
                    .takeIf { phase == BattlePhase.Choose && mode == SlotMode.Choose }
                    .orEmpty(),
            canSwitch = mode == SlotMode.Switch || (mode == SlotMode.Choose && active?.trapped != true),
            commanding = ourCommanding(position),
        )
    }

    /** As the server decides it: a switch request passes unflagged slots; a move request passes fainted ones. */
    private fun modeOf(position: Int): SlotMode {
        val forceSwitch = request?.forceSwitch.orEmpty()
        return when {
            forceSwitch.isNotEmpty() -> if (forceSwitch.getOrElse(position - 1) { false }) SlotMode.Switch else SlotMode.Pass
            ourFainted(position) || ourCommanding(position) -> SlotMode.Pass
            else -> SlotMode.Choose
        }
    }

    private fun movesOf(
        active: ActivePokemon?,
        position: Int,
        choosing: Boolean,
    ): List<MoveButton> =
        active?.moves.orEmpty().mapIndexed { index, move ->
            MoveButton(
                slot = index + 1,
                name = move.move,
                pp = move.pp,
                maxPp = move.maxPp,
                enabled = choosing && move.disabled == MoveDisabled.Enabled,
                info = moveData[move.id],
                disabledReason = (move.disabled as? MoveDisabled.Disabled)?.reason,
                targets = move.target.validTargets(ourSlot = position, slotsPerSide = slotCount).map { targetOption(it, position) },
            )
        }

    private fun targetOption(
        target: TargetLoc,
        position: Int,
    ): TargetOption =
        if (target.isFoe) {
            val foe = opponentSideId()?.let { session.field.at(it, target.slot) }
            TargetOption(
                target = target,
                species = foe?.species,
                side = TargetSide.Foe,
                column = slotCount + 1 - target.slot,
                enabled = foe != null && !foe.fainted,
                commanding = foe?.commanding == true,
            )
        } else {
            TargetOption(
                target = target,
                species = ourSpecies(target.slot),
                side = if (target.slot == position) TargetSide.Self else TargetSide.Ally,
                column = target.slot,
                enabled = ourSpecies(target.slot) != null && !ourFainted(target.slot),
                commanding = ourCommanding(target.slot),
            )
        }

    /** Our Pokémon in [position]: the request lists the active ones first, in position order. */
    private fun ourSpecies(position: Int): String? = ourTeam.getOrNull(position - 1)?.let { PokemonDetails.parse(it.details).species }

    private fun ourFainted(position: Int): Boolean =
        ourTeam.getOrNull(position - 1)?.let { PokemonCondition.parse(it.condition).fainted } == true

    /** The request marks our commanding Tatsugiri on its team entry, not its active one. */
    private fun ourCommanding(position: Int): Boolean = ourTeam.getOrNull(position - 1)?.commanding == true

    private fun opponentSideId(): String? =
        when (request?.side?.id) {
            PLAYER_ONE -> PLAYER_TWO
            PLAYER_TWO -> PLAYER_ONE
            else -> null
        }

    private companion object {
        const val PLAYER_ONE = "p1"
        const val PLAYER_TWO = "p2"
    }
}
