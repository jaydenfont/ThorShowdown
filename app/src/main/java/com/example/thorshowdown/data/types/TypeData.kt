package com.example.thorshowdown.data.types

import com.example.thorshowdown.showdown.toId
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The bundled type data (`assets/data/types.json`, written by `:tools:generateMoveData`): the current types
 * of every species by Showdown ID, and per generation its type chart and what was different then.
 */
@Serializable
data class TypeData(
    val species: Map<String, List<String>>,
    val generations: Map<Int, GenerationTypes>,
) {
    /** The types of [species] (a name or ID) in [generation], or null if either is unknown. */
    fun typesOf(
        species: String,
        generation: Int,
    ): List<String>? {
        val id = toId(species)
        val then = generations[generation] ?: return null
        return then.species[id] ?: this.species[id]
    }

    companion object {
        /** Knows nothing; used until the file has loaded. */
        val EMPTY = TypeData(emptyMap(), emptyMap())

        fun parse(json: String): TypeData = Json.decodeFromString(json)
    }
}

/**
 * One generation's types. [chart] maps defending type → attacking type → how it fares, without neutral
 * pairs; every type of the generation has an entry. [species] and [moves] (move ID → type) hold only what
 * differs from generation 9.
 */
@Serializable
data class GenerationTypes(
    val chart: Map<String, Map<String, Matchup>>,
    val species: Map<String, List<String>> = emptyMap(),
    val moves: Map<String, String> = emptyMap(),
)

/** How a defending type takes an attacking type; neutral pairs aren't listed. */
@Serializable
enum class Matchup {
    @SerialName("weak")
    Weak,

    @SerialName("resists")
    Resists,

    @SerialName("immune")
    Immune,
}

/** The bundled type data; [TypeData.EMPTY] until it has loaded. */
interface TypeDex {
    val types: StateFlow<TypeData>
}
