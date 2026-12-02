package com.example.thorshowdown.showdown

/**
 * A Pokémon as battle lines name it: `p1a: Gengar` is side `p1`, slot `a`, nickname `Gengar`.
 * Benched Pokémon (`p2: Garchomp`) have no [position].
 */
public data class PokemonRef(
    val side: String,
    val position: String?,
    val name: String,
) {
    public companion object {
        private const val NAME_SEPARATOR = ": "
        private val SIDE = Regex("""^(p\d)([a-z])?$""")

        /** A reference that doesn't look like `p1a: Name` keeps the whole text as the name, with an empty side. */
        public fun parse(text: String): PokemonRef {
            val owner = text.substringBefore(NAME_SEPARATOR)
            val side = SIDE.matchEntire(owner) ?: return PokemonRef(side = "", position = null, name = text)
            return PokemonRef(
                side = side.groupValues[1],
                position = side.groupValues[2].ifEmpty { null },
                name = text.substringAfter(NAME_SEPARATOR),
            )
        }
    }
}
