/*
 * Partly ported from Pokémon Showdown (`Dex.stats.getID`'s stat names, from `sim/dex-data.ts`),
 * MIT License, Copyright (c) 2011-2026 Guangcong Luo and other contributors. See THIRD_PARTY.md.
 */
package com.example.thorshowdown.teams

/**
 * One Pokémon of a team, as Showdown's export text describes it. Names are kept as written (not IDs);
 * the server looks them up and checks legality when the team is used.
 */
public data class PokemonSet(
    /** The nickname; empty when the Pokémon has none. */
    val name: String = "",
    val species: String,
    val item: String = "",
    val ability: String = "",
    val moves: List<String> = emptyList(),
    /** Empty means the format's default (Serious, or none in Gen 1-2). */
    val nature: String = "",
    /** Null when the export text doesn't say, which leaves it to the server. */
    val gender: Gender? = null,
    val evs: Stats = Stats.NO_EVS,
    val ivs: Stats = Stats.MAX_IVS,
    val level: Int = DEFAULT_LEVEL,
    val shiny: Boolean = false,
    /** Null when not given; the server then uses 255. */
    val happiness: Int? = null,
    val pokeball: String = "",
    val hpType: String = "",
    val gigantamax: Boolean = false,
    val teraType: String = "",
) {
    public companion object {
        public const val DEFAULT_LEVEL: Int = 100
    }
}

/** A gender the export text can state; [code] is how Showdown writes it. */
public enum class Gender(
    internal val code: String,
) {
    Male("M"),
    Female("F"),
}

/** One value per stat, in Showdown's order (HP, Atk, Def, SpA, SpD, Spe). */
public data class Stats(
    val hp: Int,
    val atk: Int,
    val def: Int,
    val spa: Int,
    val spd: Int,
    val spe: Int,
) {
    internal fun valueOf(stat: Stat): Int =
        when (stat) {
            Stat.Hp -> hp
            Stat.Atk -> atk
            Stat.Def -> def
            Stat.Spa -> spa
            Stat.Spd -> spd
            Stat.Spe -> spe
        }

    internal fun with(
        stat: Stat,
        value: Int,
    ): Stats =
        when (stat) {
            Stat.Hp -> copy(hp = value)
            Stat.Atk -> copy(atk = value)
            Stat.Def -> copy(def = value)
            Stat.Spa -> copy(spa = value)
            Stat.Spd -> copy(spd = value)
            Stat.Spe -> copy(spe = value)
        }

    public companion object {
        public const val MAX_IV: Int = 31

        /** EVs a set has when the export text gives none. */
        public val NO_EVS: Stats = Stats(0, 0, 0, 0, 0, 0)

        /** IVs a set has when the export text gives none. */
        public val MAX_IVS: Stats = Stats(MAX_IV, MAX_IV, MAX_IV, MAX_IV, MAX_IV, MAX_IV)
    }
}

/** The six stats, in Showdown's order. */
internal enum class Stat(
    val id: String,
) {
    Hp("hp"),
    Atk("atk"),
    Def("def"),
    Spa("spa"),
    Spd("spd"),
    Spe("spe"),
    ;

    companion object {
        /** Gen 1's short name for Speed, matched before IDs so it isn't read as Special Defense. */
        private const val GEN1_SPEED = "Spd"

        /** Long and alternative names, by ID, as Showdown's `Dex.stats.getID` accepts them. */
        private val ALIASES =
            mapOf(
                "hitpoints" to Hp,
                "attack" to Atk,
                "defense" to Def,
                "specialattack" to Spa,
                "spatk" to Spa,
                "spattack" to Spa,
                "specialatk" to Spa,
                "special" to Spa,
                "spc" to Spa,
                "specialdefense" to Spd,
                "spdef" to Spd,
                "spdefense" to Spd,
                "specialdef" to Spd,
                "speed" to Spe,
            )

        /** The stat [name] refers to, or null if none. */
        fun fromName(name: String): Stat? {
            if (name == GEN1_SPEED) return Spe
            val id = ShowdownIds.toId(name)
            return ALIASES[id] ?: entries.firstOrNull { it.id == id }
        }
    }
}
