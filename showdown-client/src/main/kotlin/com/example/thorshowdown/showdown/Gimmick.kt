package com.example.thorshowdown.showdown

/**
 * A once-a-battle transformation a Pokémon can use together with a move, sent as a word after the
 * move and its target (`move 1 +2 mega`). The server allows each kind once per side per turn, and the
 * request stops offering it once it's used. Dynamax and Z-Moves (#43) will join this list; they also
 * swap the move buttons.
 */
public enum class Gimmick(
    internal val keyword: String,
) {
    /** Mega Evolution, from a held Mega Stone (`canMegaEvo`). */
    MegaEvolve(Protocol.Choice.MEGA),

    /** Necrozma's Ultra Burst, from Ultranecrozium Z (`canUltraBurst`). */
    UltraBurst(Protocol.Choice.ULTRA),

    /** Terastallization into the Pokémon's Tera type (`canTerastallize`). */
    Terastallize(Protocol.Choice.TERASTALLIZE),
}

/** A [gimmick] one active Pokémon may use this turn; [teraType] is set for [Gimmick.Terastallize]. */
public data class GimmickOption(
    val gimmick: Gimmick,
    val teraType: String? = null,
)
