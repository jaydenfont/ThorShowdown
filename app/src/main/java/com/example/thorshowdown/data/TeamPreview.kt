package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.PokemonDetails

/**
 * What team preview showed in one battle: each side's Pokémon (from `|poke|`) and how many
 * each player brings (from `|teampreview|N`). Whether the player is choosing comes from the
 * request, so this stays as a record of the opponent's team after preview ends.
 */
data class TeamPreview(
    /** Previewed Pokémon by side ID (`p1`, `p2`), in the order the server listed them. */
    val pokemon: Map<String, List<PokemonDetails>> = emptyMap(),
    /** How many Pokémon each player brings; null when only the lead is picked (OU). */
    val count: Int? = null,
) {
    /** The Pokémon previewed for [sideId], or an empty list. */
    fun pokemonOf(sideId: String): List<PokemonDetails> = pokemon[sideId].orEmpty()

    /** This preview with [details] added to the end of [sideId]'s list. */
    fun with(
        sideId: String,
        details: PokemonDetails,
    ): TeamPreview = copy(pokemon = pokemon + (sideId to pokemonOf(sideId) + details))
}
