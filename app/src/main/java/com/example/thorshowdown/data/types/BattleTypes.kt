package com.example.thorshowdown.data.types

/** The type rules of one battle: lookups in [data] as they stood in [generation]. */
internal class BattleTypes private constructor(
    private val data: TypeData,
    private val rules: GenerationTypes,
    val generation: Int,
) {
    fun isType(name: String): Boolean = name in rules.chart

    /** The type of the move [id], which is [current] unless the generation says otherwise. */
    fun moveType(
        id: String,
        current: String,
    ): String = rules.moves[id] ?: current

    /** Null when neutral, or when [defender] isn't in the chart (such as `???`). */
    fun matchup(
        attacker: String,
        defender: String,
    ): Matchup? = rules.chart[defender]?.get(attacker)

    /** Everything [typing] counts as when defending, or null if that isn't known. A Stellar Tera keeps the types it had. */
    fun defending(typing: FieldTyping): List<String>? {
        if (typing.tera != null && typing.tera != TypeName.STELLAR) return listOf(typing.tera)
        return base(typing.base)?.let { (it + listOfNotNull(typing.added)).distinct() }
    }

    fun base(typing: BaseTyping): List<String>? =
        when (typing) {
            is BaseTyping.OfSpecies -> data.typesOf(typing.species, generation)
            is BaseTyping.Named -> typing.types
            BaseTyping.Unknown -> null
        }

    companion object {
        /** Null when [generation] isn't known or isn't in [data]. */
        fun of(
            data: TypeData,
            generation: Int?,
        ): BattleTypes? = data.generations[generation]?.let { BattleTypes(data, it, checkNotNull(generation)) }
    }
}
