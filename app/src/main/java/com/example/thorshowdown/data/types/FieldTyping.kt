package com.example.thorshowdown.data.types

/**
 * What the battle has shown about a Pokémon's types: its [base] types, a type [added] to them (Forest's
 * Curse, Trick-or-Treat), and its [tera] type, null until it Terastallizes.
 */
data class FieldTyping(
    val base: BaseTyping,
    val added: String? = null,
    val tera: String? = null,
) {
    /** This typing with new base types: they replace an added type but not a Tera type. */
    fun changedTo(base: BaseTyping): FieldTyping = copy(base = base, added = null)

    /** This typing after Terastallizing into [type]. */
    fun terastallizedInto(type: String): FieldTyping = copy(added = null, tera = type)

    /** This typing after its Illusion ended: it was [species] all along, unless its types were changed since. */
    fun revealedAs(species: String): FieldTyping = if (base is BaseTyping.OfSpecies) copy(base = BaseTyping.OfSpecies(species)) else this

    /** This typing after Reflect Type on [other]: the types it has now, or unknown if we can't see it. */
    fun reflecting(other: FieldTyping?): FieldTyping {
        val tera = other?.tera?.takeIf { it != TypeName.STELLAR }
        return copy(base = tera?.let { BaseTyping.Named(listOf(it)) } ?: other?.base ?: BaseTyping.Unknown, added = other?.added)
    }

    /** This typing after transforming into [other]: its types under any Tera, or unknown if we can't see it. */
    fun transformedInto(other: FieldTyping?): FieldTyping = copy(base = other?.base ?: BaseTyping.Unknown, added = other?.added)
}

/** A Pokémon's types before any added or Tera type. */
sealed interface BaseTyping {
    /** The types of [species] (a name, e.g. `Rotom-Wash`) in the battle's generation. */
    data class OfSpecies(
        val species: String,
    ) : BaseTyping

    /** Types the battle named, e.g. after Soak. */
    data class Named(
        val types: List<String>,
    ) : BaseTyping

    /** Changed to something the battle didn't let us see. */
    data object Unknown : BaseTyping
}
