package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleResult
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.data.types.TypeData
import com.example.thorshowdown.showdown.Gender
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.SidePokemon
import com.example.thorshowdown.showdown.Stats
import com.example.thorshowdown.showdown.Status
import com.example.thorshowdown.showdown.TimeLeft
import java.util.logging.Logger

/** What the battle menu lets the player do right now. */
enum class BattlePhase { TeamPreview, Choose, MustSwitch, Waiting, Finished }

/** The bottom-screen battle menu for the current battle. */
data class BattleUiState(
    val roomId: String,
    val title: String?,
    val turn: Int,
    val phase: BattlePhase,
    /** One per active position, left to right: one in singles, two in doubles; empty with no request, or one for more than any battle has. */
    val slots: List<SlotUi>,
    val party: List<PartyMember>,
    val canUndo: Boolean,
    /** Whether the Timer button is shown: the timer is off and the battle isn't over. */
    val canStartTimer: Boolean,
    /** The battle timer while it runs and the battle isn't over; null otherwise. */
    val timer: BattleTimer?,
    val result: BattleResult?,
    val error: String?,
    /** What has happened so far, by turn; empty before anything has. */
    val log: List<LogTurnUi>,
    /** Non-null from the team preview request until the next request, including after our pick is sent. */
    val teamPreview: TeamPreviewUi? = null,
) {
    companion object {
        /** Builds the menu from the session's latest `|request|`; the server's request is the source of truth. */
        fun from(
            session: BattleSession,
            moveData: Map<String, MoveInfo> = emptyMap(),
            itemNames: Map<String, String> = emptyMap(),
            abilityNames: Map<String, String> = emptyMap(),
            typeData: TypeData = TypeData.EMPTY,
        ): BattleUiState {
            val phase = phaseOf(session)
            val slots = SlotsBuilder(session, phase, moveData, typeData).build()
            return BattleUiState(
                roomId = session.roomId,
                title = session.title,
                turn = session.turn,
                phase = phase,
                slots = slots,
                party = partyOf(session, phase, slots, moveData, itemNames, abilityNames),
                canUndo = session.canUndo,
                canStartTimer = !session.timerOn && phase != BattlePhase.Finished,
                timer =
                    BattleTimer(session.timeLeft, ticking = session.awaitingChoice).takeIf {
                        session.timerOn &&
                            phase != BattlePhase.Finished
                    },
                result = session.result,
                error = errorOf(session),
                log = BattleLogUi.from(session),
                teamPreview = teamPreviewOf(session),
            )
        }

        /** The server's warning and why the last choice failed, each on its own line; null when there's neither. */
        private fun errorOf(session: BattleSession): String? =
            listOfNotNull(session.serverWarning, session.lastError).joinToString(LINE_BREAK).ifEmpty { null }

        /**
         * The pick count is the request's `maxChosenTeamSize`, else the `|teampreview|N` count, else the
         * lead only (OU), and never more than the team has.
         */
        private fun teamPreviewOf(session: BattleSession): TeamPreviewUi? {
            val request = session.request
            if (request == null || !request.teamPreview || session.result != null) return null
            val ourSideId = request.side?.id
            val teamSize =
                request.side
                    ?.pokemon
                    .orEmpty()
                    .size
            val count = request.maxChosenTeamSize ?: session.preview.count ?: LEAD_ONLY_PICK_COUNT
            val opponent =
                session.preview.pokemon
                    .filterKeys { it != ourSideId }
                    .values
                    .flatten()
            return TeamPreviewUi(
                pickCount = count.coerceAtMost(teamSize).coerceAtLeast(LEAD_ONLY_PICK_COUNT),
                opponent = opponent.map { it.species },
            )
        }

        private fun phaseOf(session: BattleSession): BattlePhase {
            val request = session.request
            return when {
                session.result != null -> BattlePhase.Finished
                request == null || !session.awaitingChoice -> BattlePhase.Waiting
                request.teamPreview -> BattlePhase.TeamPreview
                request.forceSwitch.any { it } -> BattlePhase.MustSwitch
                else -> BattlePhase.Choose
            }
        }

        /** Whether any slot may switch: always when forced to, else while choosing if a slot isn't trapped. */
        private fun partyOf(
            session: BattleSession,
            phase: BattlePhase,
            slots: List<SlotUi>,
            moveData: Map<String, MoveInfo>,
            itemNames: Map<String, String>,
            abilityNames: Map<String, String>,
        ): List<PartyMember> {
            val switchingAllowed =
                phase == BattlePhase.MustSwitch ||
                    (phase == BattlePhase.Choose && slots.any { it.mode == SlotMode.Choose && it.canSwitch })
            return session.request?.side?.pokemon.orEmpty().mapIndexed { index, pokemon ->
                memberOf(index + 1, pokemon, switchingAllowed, moveData, itemNames, abilityNames)
            }
        }

        private fun memberOf(
            slot: Int,
            pokemon: SidePokemon,
            switchingAllowed: Boolean,
            moveData: Map<String, MoveInfo>,
            itemNames: Map<String, String>,
            abilityNames: Map<String, String>,
        ): PartyMember {
            val details = PokemonDetails.parse(pokemon.details)
            val condition = PokemonCondition.parse(pokemon.condition)
            return PartyMember(
                slot = slot,
                species = details.species,
                level = details.level,
                gender = details.gender,
                hp = condition.hp,
                maxHp = condition.maxHp,
                status = condition.status,
                fainted = condition.fainted,
                active = pokemon.active,
                item = displayName(itemNames, pokemon.item),
                ability = displayName(abilityNames, pokemon.ability),
                teraType = pokemon.teraType,
                stats = pokemon.stats,
                moves = pokemon.moves.map { id -> moveData[id]?.name ?: id },
                canSwitchIn = switchingAllowed && !condition.fainted && !pokemon.active,
            )
        }
    }
}

/** The display name for a Showdown [id], or the id itself (logged) when the bundled data doesn't know it. */
private fun displayName(
    names: Map<String, String>,
    id: String,
): String =
    names[id] ?: id.also {
        if (names.isNotEmpty() && it.isNotEmpty()) logger.warning { "No display name for $it" }
    }

private val logger: Logger = Logger.getLogger("BattleUiState")

private const val LINE_BREAK = "\n"

/**
 * The running battle timer. [timeLeft] is the server's latest reading (null until one arrives);
 * it counts down only while [ticking], i.e. while it's our turn to choose.
 */
data class BattleTimer(
    val timeLeft: TimeLeft?,
    val ticking: Boolean,
)

/** [timeLeft] after [elapsedSeconds] of our clock running, never below zero. */
fun countdown(
    timeLeft: TimeLeft,
    elapsedSeconds: Int,
): TimeLeft =
    TimeLeft(
        turnSeconds = (timeLeft.turnSeconds - elapsedSeconds).coerceAtLeast(0),
        totalSeconds = (timeLeft.totalSeconds - elapsedSeconds).coerceAtLeast(0),
    )

/** One move button; [slot] is 1-based, as sent in the choice. */
data class MoveButton(
    val slot: Int,
    val name: String,
    val pp: Int,
    val maxPp: Int,
    val enabled: Boolean,
    /** From the bundled move data; null if the move isn't in it. */
    val info: MoveInfo? = null,
    /** Why the server disabled the move, if it said. */
    val disabledReason: String? = null,
    /** Who the player picks between when using it; empty when the move needs no target (singles, spread moves). */
    val targets: List<TargetOption> = emptyList(),
    /** How it fares against each foe the app can judge, left to right; empty for status moves. */
    val foes: List<FoeEffectiveness> = emptyList(),
)

/** One of the player's Pokémon; [slot] is 1-based in the request's team order, as sent in a switch. */
data class PartyMember(
    val slot: Int,
    val species: String,
    val level: Int,
    val gender: Gender?,
    val hp: Int,
    val maxHp: Int?,
    val status: Status?,
    val fainted: Boolean,
    val active: Boolean,
    val item: String,
    val ability: String,
    val teraType: String?,
    val stats: Stats?,
    val moves: List<String>,
    val canSwitchIn: Boolean,
)
