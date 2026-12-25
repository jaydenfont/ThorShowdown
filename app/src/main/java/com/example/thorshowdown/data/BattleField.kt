package com.example.thorshowdown.data

import com.example.thorshowdown.data.types.BaseTyping
import com.example.thorshowdown.data.types.FieldTyping
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ShowdownEvent

/**
 * Who is in each active position, from the battle lines: `|switch|` and `|drag|` put a Pokémon in a
 * position, `|faint|` marks it fainted, `|swap|` (Ally Switch) trades two places, `|detailschange|`,
 * `|-formechange|` and `|replace|` (Illusion ending) rename it, and Commander (`|-activate|`) marks a
 * Tatsugiri commanding until its Dondozo faints. The request only describes our own side, so this is
 * how the menu names the opponent's Pokémon when picking a target. It also follows what the lines say about
 * types (`|-terastallize|`, `|-start|…|typechange|`, `|-transform|`), to show how effective our moves are.
 */
data class BattleField(
    private val active: Map<FieldPosition, FieldPokemon> = emptyMap(),
) {
    /** The Pokémon in [side]'s [slot] (1-based, left to right), or null if nothing has been there. */
    fun at(
        side: String,
        slot: Int,
    ): FieldPokemon? = active[FieldPosition(side, slot)]

    /** This field after [event]; the same instance for lines that don't move anyone. */
    fun handle(event: ShowdownEvent): BattleField =
        when (event) {
            is ShowdownEvent.Switched ->
                put(FieldPosition.of(event.pokemon.side, event.pokemon.position), pokemonFrom(event))
            is ShowdownEvent.Fainted -> markFainted(FieldPosition.of(event.pokemon.side, event.pokemon.position))
            is ShowdownEvent.Swapped -> swap(FieldPosition.of(event.pokemon.side, event.pokemon.position), event.position + 1)
            is ShowdownEvent.FormeChanged ->
                update(event.pokemon) {
                    it.copy(species = event.species, typing = it.typing.changedTo(BaseTyping.OfSpecies(event.species)))
                }
            is ShowdownEvent.IllusionEnded ->
                update(event.pokemon) {
                    it.copy(species = event.details.species, typing = it.typing.revealedAs(event.details.species))
                }
            is ShowdownEvent.Terastallized -> updateTyping(event.pokemon) { it.typing.terastallizedInto(event.type) }
            is ShowdownEvent.EffectStarted -> startEffect(event)
            is ShowdownEvent.EffectEnded ->
                if (event.effect == TYPE_CHANGE) {
                    updateTyping(event.pokemon) { it.typing.changedTo(BaseTyping.OfSpecies(it.species)) }
                } else {
                    this
                }
            is ShowdownEvent.Transformed ->
                updateTyping(event.pokemon) { it.typing.transformedInto(pokemonAt(event.into)?.typing) }
            is ShowdownEvent.Activated -> if (event.effect == COMMANDER) markCommanding(event.pokemon) else this
            else -> this
        }

    private fun swap(
        from: FieldPosition?,
        toSlot: Int,
    ): BattleField {
        if (from == null) return this
        val to = FieldPosition(from.side, toSlot)
        val moving = active[from]
        val displaced = active[to]
        val moved = active - from - to + listOfNotNull(moving?.let { to to it }, displaced?.let { from to it })
        return copy(active = moved)
    }

    private fun pokemonFrom(event: ShowdownEvent.Switched): FieldPokemon {
        val species = event.details.species
        return FieldPokemon(species, fainted = false, typing = FieldTyping(BaseTyping.OfSpecies(species), tera = event.teraType))
    }

    /** Only effects on types matter here: a type change (Reflect Type's names no types) or an added type. */
    private fun startEffect(event: ShowdownEvent.EffectStarted): BattleField {
        val detail = event.detail
        return when {
            event.effect == TYPE_CHANGE && detail == null ->
                updateTyping(event.pokemon) { it.typing.reflecting(event.of?.let(::pokemonAt)?.typing) }
            event.effect == TYPE_CHANGE && detail != null ->
                updateTyping(event.pokemon) { it.typing.changedTo(BaseTyping.Named(detail.split(TYPE_SEPARATOR))) }
            event.effect == TYPE_ADD && detail != null -> updateTyping(event.pokemon) { it.typing.copy(added = detail) }
            else -> this
        }
    }

    private fun pokemonAt(pokemon: PokemonRef): FieldPokemon? = FieldPosition.of(pokemon.side, pokemon.position)?.let(active::get)

    private fun updateTyping(
        pokemon: PokemonRef,
        change: (FieldPokemon) -> FieldTyping,
    ): BattleField = update(pokemon) { it.copy(typing = change(it)) }

    private fun markCommanding(pokemon: PokemonRef): BattleField = update(pokemon) { it.copy(commanding = true) }

    private fun update(
        pokemon: PokemonRef,
        change: (FieldPokemon) -> FieldPokemon,
    ): BattleField {
        val position = FieldPosition.of(pokemon.side, pokemon.position) ?: return this
        val current = active[position] ?: return this
        return copy(active = active + (position to change(current)))
    }

    private fun put(
        position: FieldPosition?,
        pokemon: FieldPokemon,
    ): BattleField = if (position == null) this else copy(active = active + (position to pokemon))

    /** A fainted Pokémon also ends any Commander on its side: a Tatsugiri commands only its Dondozo. */
    private fun markFainted(position: FieldPosition?): BattleField {
        val pokemon = position?.let(active::get) ?: return this
        val freed =
            active.mapValues { (at, other) ->
                if (at.side == position.side &&
                    other.commanding
                ) {
                    other.copy(commanding = false)
                } else {
                    other
                }
            }
        return copy(active = freed + (position to pokemon.copy(fainted = true)))
    }

    private companion object {
        const val COMMANDER = "ability: Commander"
        const val TYPE_CHANGE = "typechange"
        const val TYPE_ADD = "typeadd"

        /** Between the types in a type change, e.g. `Water/Dark`. */
        const val TYPE_SEPARATOR = "/"
    }
}

/**
 * One active Pokémon as the battle lines show it; [commanding] while a Tatsugiri is inside its Dondozo.
 * [typing] is what its types are known to be, which [species] alone doesn't say after e.g. Soak or Transform.
 */
data class FieldPokemon(
    val species: String,
    val fainted: Boolean,
    val commanding: Boolean = false,
    val typing: FieldTyping = FieldTyping(BaseTyping.OfSpecies(species)),
)

/** [side] (`p1`, `p2`) and [slot] (1-based; `a` is 1). */
data class FieldPosition(
    val side: String,
    val slot: Int,
) {
    companion object {
        private const val FIRST_POSITION = 'a'

        /** The position named by a battle line's side and letter, or null for a benched Pokémon. */
        fun of(
            side: String,
            position: String?,
        ): FieldPosition? {
            val letter = position?.singleOrNull() ?: return null
            return FieldPosition(side, letter - FIRST_POSITION + 1)
        }
    }
}
