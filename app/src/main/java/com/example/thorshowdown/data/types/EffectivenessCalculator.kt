package com.example.thorshowdown.data.types

import com.example.thorshowdown.data.types.Effectiveness.Multiplier
import com.example.thorshowdown.data.types.Effectiveness.NoEffect
import com.example.thorshowdown.data.types.Effectiveness.OneHitKnockout

/**
 * How effective a move is against a target, by type only: the target's ability, item and other effects aren't
 * counted. The user's own type-changing abilities are. One per battle state; it holds no state of its own.
 */
class EffectivenessCalculator(
    types: TypeData,
    generation: Int?,
    inverse: Boolean,
) {
    private val battle: BattleTypes? = BattleTypes.of(types, generation).takeUnless { inverse }
    private val attackingType: AttackingType? = battle?.let(::AttackingType)

    /** Null when the app can't tell, or when the question doesn't apply (status moves). */
    fun of(
        move: UsedMove,
        user: MoveUser,
        target: FieldTyping,
    ): Effectiveness? {
        if (battle == null || attackingType == null || !isCovered(move, battle.generation)) return null
        val defenders = battle.defending(target) ?: return null
        val attackingUser = user.asItAttacks()
        val attacker = attackingType.of(move, attackingUser) ?: return null
        val stopped = isStopped(battle, move, attackingUser, attacker, defenders)
        return when {
            // The new forme may have Scrappy, whether or not the current one does.
            stopped && attacker == TypeName.FIGHTING && user.changesForme -> null
            stopped -> NoEffect
            move.info.oneHitKo -> OneHitKnockout
            move.info.fixedDamage -> null
            attacker == TypeName.STELLAR -> Multiplier(if (target.tera != null) 1 else 0)
            move.id == MoveId.THOUSAND_ARROWS && attacker == TypeName.GROUND && TypeName.FLYING in defenders -> Multiplier(0)
            else -> Multiplier(defenders.sumOf { exponent(battle, move, attacker, it) })
        }
    }

    /** A new forme's ability replaces the current one before the move is used, so the current one counts for nothing. */
    private fun MoveUser.asItAttacks(): MoveUser = if (changesForme) copy(ability = NO_ABILITY) else this

    private fun isCovered(
        move: UsedMove,
        generation: Int,
    ): Boolean =
        when {
            move.info.isStatus -> false
            move.id in UNCOVERED_MOVES -> false
            move.id == MoveId.BEAT_UP -> generation >= FIRST_WITH_DARK_BEAT_UP
            // In generation 1 several of these ignore immunity.
            move.info.fixedDamage -> generation > 1
            else -> true
        }

    private fun isStopped(
        battle: BattleTypes,
        move: UsedMove,
        user: MoveUser,
        attacker: String,
        defenders: List<String>,
    ): Boolean {
        val iceStopsSheerCold = move.id == MoveId.SHEER_COLD && battle.generation >= FIRST_WITH_ICE_STOPPING_SHEER_COLD
        if (iceStopsSheerCold && TypeName.ICE in defenders) return true
        return !ignoresImmunity(move, user, attacker) && defenders.any { battle.matchup(attacker, it) == Matchup.Immune }
    }

    private fun ignoresImmunity(
        move: UsedMove,
        user: MoveUser,
        attacker: String,
    ): Boolean =
        when (attacker) {
            TypeName.NORMAL, TypeName.FIGHTING -> user.ability in HITS_GHOSTS
            TypeName.DRAGON -> move.id == MoveId.NIHIL_LIGHT
            TypeName.GROUND -> move.id == MoveId.THOUSAND_ARROWS
            else -> false
        }

    /** What one of the target's types adds; an immunity that got this far is ignored and adds nothing. */
    private fun exponent(
        battle: BattleTypes,
        move: UsedMove,
        attacker: String,
        defender: String,
    ): Int =
        when (move.id) {
            MoveId.FREEZE_DRY -> if (defender == TypeName.WATER) 1 else battle.exponent(attacker, defender)
            MoveId.FLYING_PRESS -> battle.exponent(attacker, defender) + battle.exponent(TypeName.FLYING, defender)
            else -> battle.exponent(attacker, defender)
        }

    private fun BattleTypes.exponent(
        attacker: String,
        defender: String,
    ): Int =
        when (matchup(attacker, defender)) {
            Matchup.Weak -> 1
            Matchup.Resists -> -1
            Matchup.Immune, null -> 0
        }

    private companion object {
        const val NO_ABILITY = ""

        /** Before this, Beat Up is typeless. */
        const val FIRST_WITH_DARK_BEAT_UP = 5
        const val FIRST_WITH_ICE_STOPPING_SHEER_COLD = 7

        /** Moves whose type or target the app can't judge yet (#59). */
        val UNCOVERED_MOVES =
            setOf(MoveId.STRUGGLE, MoveId.BIDE, MoveId.FUTURE_SIGHT, MoveId.DOOM_DESIRE, MoveId.SYNCHRONOISE)
        val HITS_GHOSTS = setOf(AbilityId.SCRAPPY, AbilityId.MINDS_EYE)
    }
}
