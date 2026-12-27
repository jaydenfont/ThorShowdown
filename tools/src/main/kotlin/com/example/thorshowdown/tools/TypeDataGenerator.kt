package com.example.thorshowdown.tools

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One generation's Showdown source files; a file the generation doesn't have is an empty string. */
data class ShowdownTypeSources(
    val pokedexTs: String = "",
    val typeChartTs: String = "",
    val movesTs: String = "",
)

/** The app's bundled `assets/data/types.json`: current [species] types by Showdown ID, and what each generation changes. */
@Serializable
data class GeneratedTypeData(
    val species: Map<String, List<String>>,
    val generations: Map<Int, GeneratedGeneration>,
)

/**
 * One generation's types. [chart] is complete: defending type → attacking type → `weak`, `resists` or
 * `immune`, without neutral pairs. [species] and [moves] hold only what differs from generation 9.
 */
@Serializable
data class GeneratedGeneration(
    val chart: Map<String, Map<String, String>>,
    val species: Map<String, List<String>> = emptyMap(),
    val moves: Map<String, String> = emptyMap(),
)

/**
 * Builds the app's type data from the Showdown server repo (MIT): `pokedex.ts`, `typechart.ts` and the
 * `type` overrides in `moves.ts`. Each generation inherits from the one after it, as in Showdown; that is
 * resolved here so the app only does lookups.
 */
object TypeDataGenerator {
    private const val CURRENT_GENERATION = 9
    private const val FIRST_GENERATION = 1

    private const val INHERIT = "inherit"
    private const val TRUE = "true"
    private const val TYPE = "type"
    private const val TYPES = "types"
    private const val BASE_SPECIES = "baseSpecies"
    private const val COSMETIC_FORMES = "cosmeticFormes"
    private const val NONSTANDARD = "isNonstandard"
    private const val FUTURE = "Future"
    private val SPECIES_FIELDS = setOf(INHERIT, TYPES, BASE_SPECIES, COSMETIC_FORMES)
    private val MOVE_FIELDS = setOf(INHERIT, TYPE)
    private val CHART_FIELDS = setOf(INHERIT, NONSTANDARD)

    private val QUOTED = Regex(""""([^"]*)"""")
    private val DAMAGE_TAKEN_START = Regex("""^\t\tdamageTaken: \{$""")

    /** Types are capitalized; the lowercase keys beside them (`par`, `sandstorm`) are statuses and effects. */
    private val DAMAGE_TAKEN = Regex("""^\t\t\t([A-Z]\w*): (\d),$""")

    /** Showdown's `damageTaken` codes; 0 is neutral. */
    private val RELATIONS = mapOf("1" to "weak", "2" to "resists", "3" to "immune")

    private val output = Json { prettyPrint = false }

    /** [older] holds the files of generations 8 to 1 that have any. */
    fun generate(
        current: ShowdownTypeSources,
        older: Map<Int, ShowdownTypeSources>,
    ): String {
        val resolved = resolveGenerations(current, older)
        val latest = resolved.getValue(CURRENT_GENERATION)
        val generations =
            resolved.mapValues { (_, generation) ->
                GeneratedGeneration(
                    chart = generation.usableChart(),
                    species = generation.speciesTypes().filter { (id, types) -> latest.speciesTypes()[id] != types },
                    moves = generation.moveTypes().filter { (id, type) -> latest.moveTypes()[id] != type },
                )
            }
        return output.encodeToString(GeneratedTypeData(latest.speciesTypes(), generations))
    }

    private fun resolveGenerations(
        current: ShowdownTypeSources,
        older: Map<Int, ShowdownTypeSources>,
    ): Map<Int, Tables> {
        val resolved = linkedMapOf(CURRENT_GENERATION to Tables.of(current))
        for (number in CURRENT_GENERATION - 1 downTo FIRST_GENERATION) {
            val next = resolved.getValue(number + 1)
            resolved[number] = older[number]?.let { next.overriddenBy(Tables.of(it)) } ?: next
        }
        return resolved
    }

    /** One generation's raw fields by ID. */
    private class Tables(
        private val species: Map<String, Map<String, String>>,
        private val moves: Map<String, Map<String, String>>,
        private val chart: Map<String, ChartEntry>,
    ) {
        private val types: Map<String, List<String>> by lazy {
            val own = species.keys.associateWith(::typesOf)
            val cosmetic =
                species.flatMap { (id, fields) ->
                    fields[COSMETIC_FORMES]?.let(::strings).orEmpty().map { idOf(it) to own.getValue(id) }
                }
            cosmetic.toMap() + own
        }

        private val typesOfMoves: Map<String, String> by lazy {
            moves.filterValues { TYPE in it }.mapValues { tsString(it.value.getValue(TYPE)) }
        }

        fun speciesTypes(): Map<String, List<String>> = types

        fun moveTypes(): Map<String, String> = typesOfMoves

        fun usableChart(): Map<String, Map<String, String>> {
            val usable = chart.values.filterNot { it.future }
            val names = usable.map { it.type }.toSet()
            return usable.associate { entry -> entry.type to entry.damageTaken.orEmpty().filterKeys { it in names } }
        }

        fun overriddenBy(own: Tables): Tables =
            Tables(
                species = species.withOverrides(own.species),
                moves = moves.withOverrides(own.moves),
                chart = chart + own.chart.mapValues { (id, entry) -> entry.over(chart[id]) },
            )

        private fun typesOf(id: String): List<String> {
            val fields = species[id].orEmpty()
            fields[TYPES]?.let { return strings(it) }
            val base = fields[BASE_SPECIES]?.let { idOf(tsString(it)) }
            check(base != null && base != id) { "$id has neither types nor a base species" }
            return typesOf(base)
        }

        companion object {
            fun of(sources: ShowdownTypeSources): Tables =
                Tables(
                    species = tsBlockFields(sources.pokedexTs, SPECIES_FIELDS),
                    moves = tsBlockFields(sources.movesTs, MOVE_FIELDS),
                    chart = chartOf(sources.typeChartTs),
                )
        }
    }

    /** A type as a defender. [damageTaken] is null when an override doesn't give one. */
    private data class ChartEntry(
        val type: String,
        val damageTaken: Map<String, String>?,
        val future: Boolean,
        val inherits: Boolean,
    ) {
        fun over(inherited: ChartEntry?): ChartEntry =
            if (inherits && inherited != null) {
                copy(damageTaken = damageTaken ?: inherited.damageTaken, future = future || inherited.future)
            } else {
                this
            }
    }

    private fun chartOf(typeChartTs: String): Map<String, ChartEntry> {
        val fields = tsBlockFields(typeChartTs, CHART_FIELDS)
        return tsBlocks(typeChartTs).mapValues { (id, lines) ->
            val own = fields.getValue(id)
            ChartEntry(
                type = id.replaceFirstChar(Char::uppercase),
                damageTaken = damageTakenIn(lines).takeIf { lines.any(DAMAGE_TAKEN_START::matches) },
                future = own[NONSTANDARD]?.let(::tsString) == FUTURE,
                inherits = own.inherits(),
            )
        }
    }

    private fun damageTakenIn(lines: List<String>): Map<String, String> =
        lines
            .mapNotNull { line ->
                val (attacker, code) = DAMAGE_TAKEN.find(line)?.destructured ?: return@mapNotNull null
                RELATIONS[code]?.let { attacker to it }
            }.toMap()

    private fun Map<String, Map<String, String>>.withOverrides(
        overrides: Map<String, Map<String, String>>,
    ): Map<String, Map<String, String>> = this + overrides.mapValues { (id, own) -> if (own.inherits()) this[id].orEmpty() + own else own }

    private fun Map<String, String>.inherits(): Boolean = this[INHERIT] == TRUE

    /** The strings of a one-line array literal. */
    private fun strings(literal: String): List<String> = QUOTED.findAll(literal).map { it.groupValues[1] }.toList()

    /** Showdown's ID for a name. */
    private fun idOf(name: String): String = name.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
}
