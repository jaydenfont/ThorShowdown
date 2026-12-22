/*
 * Ported from Pokémon Showdown's `sim/teams.ts` (`Teams.import` and `parseExportedTeamLine`),
 * MIT License, Copyright (c) 2011-2026 Guangcong Luo and other contributors. See THIRD_PARTY.md.
 */
package com.example.thorshowdown.teams

/**
 * Reads Showdown's export text (also what PokePaste stores). Follows Showdown's own import: each line
 * is trimmed, a blank line or `---` ends a Pokémon, `===` header lines are skipped and lines it doesn't
 * recognise are ignored. Unlike Showdown it has no Pokédex, so names stay as written and a
 * `Hidden Power [Type]` move doesn't set the IVs for that type (only Gens 2-6 need them).
 */
public class ExportTextParser : TeamParser {
    override fun parse(text: String): TeamParseResult {
        val sets = blocksOf(text).map(::setOf)
        return if (sets.isEmpty()) TeamParseResult.Failed(TeamImportError.NoPokemon) else TeamParseResult.Parsed(null, sets, text)
    }

    /** The trimmed lines of each Pokémon, in order. */
    private fun blocksOf(text: String): List<List<String>> {
        val blocks = mutableListOf<MutableList<String>>()
        var current: MutableList<String>? = null
        for (line in text.lines().map(String::trim)) {
            when {
                line.isEmpty() || line == SET_SEPARATOR -> current = null
                line.startsWith(HEADER_PREFIX) -> Unit
                else -> {
                    val block = current ?: mutableListOf<String>().also(blocks::add)
                    block += line
                    current = block
                }
            }
        }
        return blocks
    }

    private fun setOf(block: List<String>): PokemonSet = block.drop(1).fold(firstLineOf(block.first()), ::withLine)

    /** `Nickname (Species) (M) @ Item`, where all but the species is optional. */
    private fun firstLineOf(line: String): PokemonSet {
        val item = line.substringAfter(ITEM_SEPARATOR, "").substringBefore(ITEM_SEPARATOR)
        var rest = line.substringBefore(ITEM_SEPARATOR)
        var gender: Gender? = null
        for (candidate in Gender.entries) {
            val suffix = GENDER_SUFFIX.format(candidate.code)
            if (rest.endsWith(suffix)) {
                gender = candidate
                rest = rest.removeSuffix(suffix)
            }
        }
        val (name, species) = nameAndSpecies(rest)
        return PokemonSet(name = name, species = species, gender = gender, item = item.takeUnless(::isNoItem).orEmpty())
    }

    /** `Nickname (Species)` or just `Species`; split the way Showdown splits it, at the first `(`. */
    private fun nameAndSpecies(text: String): Pair<String, String> {
        if (!(text.endsWith(CLOSE_PAREN) && text.contains(OPEN_PAREN))) return "" to text.trim()
        val parts = text.dropLast(1).split(OPEN_PAREN)
        return parts[0].trim() to parts[1].trim()
    }

    private fun isNoItem(item: String): Boolean = ShowdownIds.toId(item) == NO_ITEM_ID

    private fun withLine(
        set: PokemonSet,
        line: String,
    ): PokemonSet =
        when {
            line.startsWith(TRAIT) -> set.copy(ability = line.removePrefix(TRAIT))
            line.startsWith(ABILITY) -> set.copy(ability = line.removePrefix(ABILITY))
            line == SHINY_YES -> set.copy(shiny = true)
            line.startsWith(LEVEL) -> line.removePrefix(LEVEL).toIntOrNull()?.let { set.copy(level = it) } ?: set
            line.startsWith(HAPPINESS) -> line.removePrefix(HAPPINESS).toIntOrNull()?.let { set.copy(happiness = it) } ?: set
            line.startsWith(POKEBALL) -> set.copy(pokeball = line.removePrefix(POKEBALL))
            line.startsWith(HIDDEN_POWER) -> set.copy(hpType = line.removePrefix(HIDDEN_POWER))
            line.startsWith(TERA_TYPE) -> set.copy(teraType = line.removePrefix(TERA_TYPE))
            line == GIGANTAMAX_YES -> set.copy(gigantamax = true)
            line.startsWith(EVS) -> set.copy(evs = statsOf(line.removePrefix(EVS), Stats.NO_EVS, unreadable = 0))
            line.startsWith(IVS) -> set.copy(ivs = statsOf(line.removePrefix(IVS), Stats.MAX_IVS, unreadable = Stats.MAX_IV))
            NATURE_LINE.containsMatchIn(line) -> set.copy(nature = line.substringBefore(NATURE_SUFFIX).substringBefore(NATURE_SUFFIX_LOWER))
            line.startsWith(MOVE_MARKER) || line.startsWith(MOVE_MARKER_ALT) -> withMove(set, moveOf(line))
            else -> set
        }

    /** `252 HP / 4 Def / 252 Spe`: every stat not named keeps its value from [defaults]. */
    private fun statsOf(
        text: String,
        defaults: Stats,
        unreadable: Int,
    ): Stats =
        text.split(STAT_SEPARATOR).fold(defaults) { stats, part ->
            val words = part.trim().split(WORD_SEPARATOR)
            val stat = words.getOrNull(1)?.let(Stat::fromName) ?: return@fold stats
            stats.with(stat, leadingInt(words[0]) ?: unreadable)
        }

    /** The number a stat value starts with, as JavaScript's `parseInt` reads it (`252+` is 252). */
    private fun leadingInt(text: String): Int? = LEADING_INT.find(text)?.value?.toIntOrNull()

    private fun moveOf(line: String): String {
        val move = line.drop(if (line.getOrNull(1) == WORD_SEPARATOR.single()) 2 else 1)
        if (!move.startsWith(HIDDEN_POWER_MOVE_PREFIX)) return move
        return HIDDEN_POWER_MOVE + move.removePrefix(HIDDEN_POWER_MOVE_PREFIX).dropLast(1)
    }

    /** Frustration implies the lowest happiness unless the set says otherwise. A lone `-` names no move. */
    private fun withMove(
        set: PokemonSet,
        move: String,
    ): PokemonSet {
        if (move.isEmpty()) return set
        val happiness = if (move == FRUSTRATION && set.happiness == null) 0 else set.happiness
        return set.copy(moves = set.moves + move, happiness = happiness)
    }

    private companion object {
        const val SET_SEPARATOR = "---"
        const val HEADER_PREFIX = "==="
        const val ITEM_SEPARATOR = " @ "
        const val GENDER_SUFFIX = " (%s)"
        const val OPEN_PAREN = "("
        const val CLOSE_PAREN = ")"
        const val NO_ITEM_ID = "noitem"
        const val TRAIT = "Trait: "
        const val ABILITY = "Ability: "
        const val SHINY_YES = "Shiny: Yes"
        const val LEVEL = "Level: "
        const val HAPPINESS = "Happiness: "
        const val POKEBALL = "Pokeball: "
        const val HIDDEN_POWER = "Hidden Power: "
        const val TERA_TYPE = "Tera Type: "
        const val GIGANTAMAX_YES = "Gigantamax: Yes"
        const val EVS = "EVs: "
        const val IVS = "IVs: "
        const val STAT_SEPARATOR = "/"
        const val WORD_SEPARATOR = " "
        val NATURE_LINE = Regex("^[A-Za-z]+ [Nn]ature")
        const val NATURE_SUFFIX = " Nature"
        const val NATURE_SUFFIX_LOWER = " nature"
        val LEADING_INT = Regex("^[+-]?\\d+")
        const val MOVE_MARKER = "-"
        const val MOVE_MARKER_ALT = "~"
        const val HIDDEN_POWER_MOVE_PREFIX = "Hidden Power ["
        const val HIDDEN_POWER_MOVE = "Hidden Power "
        const val FRUSTRATION = "Frustration"
    }
}
