/*
 * Ported from Pokémon Showdown's `sim/teams.ts` (`Teams.pack` and `packName`),
 * MIT License, Copyright (c) 2011-2026 Guangcong Luo and other contributors. See THIRD_PARTY.md.
 */
package com.example.thorshowdown.teams

/**
 * Showdown's packed team format, what `/utm` takes: one line, Pokémon separated by `]`, fields by `|`.
 * Names lose everything but letters and digits; defaults are left blank.
 */
public object PackedTeam {
    private const val SET_SEPARATOR = "]"
    private const val FIELD_SEPARATOR = "|"
    private const val LIST_SEPARATOR = ","
    private const val SHINY = "S"
    private const val GIGANTAMAX = "G"
    private const val NO_DYNAMAX_LEVEL = ""
    private const val MAX_HAPPINESS = 255

    public fun pack(sets: List<PokemonSet>): String = sets.joinToString(SET_SEPARATOR, transform = ::packSet)

    private fun packSet(set: PokemonSet): String =
        listOf(
            set.name.ifEmpty { set.species },
            speciesField(set),
            ShowdownIds.packName(set.item),
            ShowdownIds.packName(set.ability),
            set.moves.joinToString(LIST_SEPARATOR, transform = ShowdownIds::packName),
            set.nature,
            statsField(set.evs) { it == 0 },
            set.gender?.code.orEmpty(),
            statsField(set.ivs) { it == Stats.MAX_IV },
            if (set.shiny) SHINY else "",
            if (set.level != PokemonSet.DEFAULT_LEVEL) set.level.toString() else "",
            set.happiness
                ?.takeIf { it != MAX_HAPPINESS }
                ?.toString()
                .orEmpty(),
        ).joinToString(FIELD_SEPARATOR) + miscTail(set)

    /** Blank when the nickname already names the species. */
    private fun speciesField(set: PokemonSet): String {
        val species = ShowdownIds.packName(set.species.ifEmpty { set.name })
        return if (ShowdownIds.packName(set.name.ifEmpty { set.species }) == species) "" else species
    }

    /** Six comma-separated values with defaults blank, or nothing at all when every value is the default. */
    private fun statsField(
        stats: Stats,
        isDefault: (Int) -> Boolean,
    ): String {
        val values = Stat.entries.map(stats::valueOf)
        if (values.all(isDefault)) return ""
        return values.joinToString(LIST_SEPARATOR) { if (isDefault(it)) "" else it.toString() }
    }

    /** Hidden Power type, Poké Ball, Gigantamax, Dynamax level and Tera type, only when one is set. */
    private fun miscTail(set: PokemonSet): String {
        val hasMisc = set.hpType.isNotEmpty() || set.pokeball.isNotEmpty() || set.gigantamax || set.teraType.isNotEmpty()
        if (!hasMisc) return ""
        val fields =
            listOf(set.hpType, ShowdownIds.packName(set.pokeball), if (set.gigantamax) GIGANTAMAX else "", NO_DYNAMAX_LEVEL, set.teraType)
        return LIST_SEPARATOR + fields.joinToString(LIST_SEPARATOR)
    }
}
