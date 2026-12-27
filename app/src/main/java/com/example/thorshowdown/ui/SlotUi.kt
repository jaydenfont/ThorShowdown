package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.data.types.Effectiveness
import com.example.thorshowdown.data.types.TypeData
import com.example.thorshowdown.showdown.ActivePokemon
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.MoveDisabled
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.ServerText
import com.example.thorshowdown.showdown.SidePokemon
import com.example.thorshowdown.showdown.TargetLoc
import java.util.logging.Logger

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
    /** The moves as they are once a gimmick is picked, for the gimmicks that change how any of them fares. */
    val movesByGimmick: Map<Gimmick, List<MoveButton>> = emptyMap(),
) {
    /** [moves] as they are with [gimmick] picked. */
    fun movesWith(gimmick: Gimmick?): List<MoveButton> = movesByGimmick[gimmick] ?: moves
}

/** Which side of the field a target is on, from the player's point of view. */
enum class TargetSide { Foe, Ally, Self }

/**
 * One position a move can be aimed at. [column] is 1-based from the left as the player sees the field
 * (the opponent's first position is across from our last). [species] is null when nobody has been
 * there; [enabled] is false then and when the Pokémon there has fainted. [commanding] marks a Tatsugiri
 * inside its Dondozo: it can still be picked, but moves aimed at it fail. [effectiveness] is null when
 * the app can't tell how the move fares there, or it doesn't apply.
 */
data class TargetOption(
    val target: TargetLoc,
    val species: String?,
    val side: TargetSide,
    val column: Int,
    val enabled: Boolean,
    val commanding: Boolean = false,
    val effectiveness: Effectiveness? = null,
)

/** The column, as the player sees it, of the opponent's position [slot]: their first is across from our last. */
internal fun foeColumn(
    slot: Int,
    slotsPerSide: Int,
): Int = slotsPerSide + 1 - slot

/** The side facing [sideId] (`p1`, `p2`), or null if that isn't one of the two. */
internal fun opponentOf(sideId: String?): String? =
    when (sideId) {
        PLAYER_ONE -> PLAYER_TWO
        PLAYER_TWO -> PLAYER_ONE
        else -> null
    }

private const val PLAYER_ONE = "p1"
private const val PLAYER_TWO = "p2"

/** The most positions a side has in any battle (triples). */
private const val MAX_POSITIONS = 3

/** The most moves the server lets a Pokémon have (its "Max Move Count" rule); without that rule it's 4. */
private const val MAX_MOVES = 24

/**
 * Builds [SlotUi]s from the session's request, naming targets and judging moves from its field. The menu lays
 * out everything in them, so names and lists are limited here (#49); what is sent goes by position and move
 * number, and effectiveness by the names as sent, so neither depends on what was cut.
 */
internal class SlotsBuilder(
    private val session: BattleSession,
    private val phase: BattlePhase,
    private val moveData: Map<String, MoveInfo>,
    typeData: TypeData,
) {
    private val request: BattleRequest? = session.request
    private val ourTeam: List<SidePokemon> = request?.side?.pokemon.orEmpty()
    private val slotCount: Int = request?.let(::positionsOf) ?: 0
    private val effectiveness = FieldEffectiveness(session, typeData, slotCount)

    fun build(): List<SlotUi> = (1..slotCount).map(::slotAt)

    /** None when there are more than any battle has: a turn needs a choice for every one, so none could be sent. */
    private fun positionsOf(request: BattleRequest): Int {
        val positions = maxOf(request.active.size, request.forceSwitch.size)
        if (positions <= MAX_POSITIONS) return positions
        logger.warning { "Ignoring a request for $positions positions in ${session.roomId}" }
        return 0
    }

    private fun slotAt(position: Int): SlotUi {
        val active = request?.active?.getOrNull(position - 1)
        val mode = modeOf(position)
        val choosing = phase == BattlePhase.Choose && mode == SlotMode.Choose
        val moves = movesOf(active, position, choosing, gimmick = null)
        val gimmicks =
            active
                ?.gimmicks
                .orEmpty()
                .takeIf { choosing }
                .orEmpty()
        return SlotUi(
            position = position,
            species = ourSpecies(position).orEmpty(),
            mode = mode,
            moves = moves,
            gimmicks = gimmicks.map { it.copy(teraType = it.teraType?.let(ServerText::limitedName)) },
            canSwitch = mode == SlotMode.Switch || (mode == SlotMode.Choose && active?.trapped != true),
            commanding = ourCommanding(position),
            movesByGimmick =
                gimmicks
                    .associate { it.gimmick to movesOf(active, position, choosing, it) }
                    .filterValues { it != moves },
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
        gimmick: GimmickOption?,
    ): List<MoveButton> =
        active?.moves.orEmpty().take(MAX_MOVES).mapIndexed { index, move ->
            val info = moveData[move.id]
            MoveButton(
                slot = index + 1,
                name = ServerText.limitedName(move.move),
                pp = move.pp,
                maxPp = move.maxPp,
                enabled = choosing && move.disabled == MoveDisabled.Enabled,
                info = info,
                disabledReason = (move.disabled as? MoveDisabled.Disabled)?.reason,
                targets =
                    move.target.validTargets(ourSlot = position, slotsPerSide = slotCount).map {
                        targetOption(it, position).copy(effectiveness = effectiveness.onTarget(move, info, position, gimmick, it))
                    },
                foes = effectiveness.onFoes(move, info, position, gimmick),
            )
        }

    private fun targetOption(
        target: TargetLoc,
        position: Int,
    ): TargetOption =
        if (target.isFoe) {
            val foe = opponentOf(request?.side?.id)?.let { session.field.at(it, target.slot) }
            TargetOption(
                target = target,
                species = foe?.species?.let(ServerText::limitedName),
                side = TargetSide.Foe,
                column = foeColumn(target.slot, slotCount),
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
    private fun ourSpecies(position: Int): String? =
        ourTeam.getOrNull(position - 1)?.let { ServerText.limitedName(PokemonDetails.parse(it.details).species) }

    private fun ourFainted(position: Int): Boolean =
        ourTeam.getOrNull(position - 1)?.let { PokemonCondition.parse(it.condition).fainted } == true

    /** The request marks our commanding Tatsugiri on its team entry, not its active one. */
    private fun ourCommanding(position: Int): Boolean = ourTeam.getOrNull(position - 1)?.commanding == true

    private companion object {
        val logger: Logger = Logger.getLogger(SlotsBuilder::class.java.name)
    }
}
