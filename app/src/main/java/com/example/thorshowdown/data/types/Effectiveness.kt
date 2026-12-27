package com.example.thorshowdown.data.types

import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.GimmickOption

/** How a move fares against a target, by type only. */
sealed interface Effectiveness {
    data object NoEffect : Effectiveness

    /** 2^[exponent]: 1 is 2×, 0 is 1×, -2 is ¼×. */
    data class Multiplier(
        val exponent: Int,
    ) : Effectiveness

    /** A one-hit KO move that the target's types don't stop. */
    data object OneHitKnockout : Effectiveness
}

/** A move about to be used. [name] is as the request gives it, which may say more than [info]'s ("Hidden Power Fire 60"). */
data class UsedMove(
    val id: String,
    val name: String,
    val info: MoveInfo,
)

/**
 * The Pokémon using a move: its [species] name, its [typing] if it is known from the field, its [ability] ID
 * and the [gimmick] picked for this move.
 */
data class MoveUser(
    val species: String?,
    val typing: FieldTyping?,
    val ability: String,
    val gimmick: GimmickOption? = null,
) {
    /** Whether Terastallize is picked for this move. */
    internal val terastallizesNow: Boolean
        get() = gimmick?.gimmick == Gimmick.Terastallize

    /** Its Tera type if it has Terastallized or will with this move, else null. */
    internal val teraType: String?
        get() = gimmick?.takeIf { terastallizesNow }?.teraType ?: typing?.tera

    /** Whether it becomes a forme, with an ability we don't know, before the move is used. */
    internal val changesForme: Boolean
        get() = gimmick?.gimmick == Gimmick.MegaEvolve || gimmick?.gimmick == Gimmick.UltraBurst
}
