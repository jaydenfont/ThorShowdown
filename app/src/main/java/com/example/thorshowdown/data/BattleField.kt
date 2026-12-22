package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.ShowdownEvent

/**
 * Who is in each active position, from the battle lines: `|switch|` and `|drag|` put a Pokémon in a
 * position, `|faint|` marks it fainted. The request only describes our own side, so this is how the
 * menu names the opponent's Pokémon when picking a target. Ally Switch (`|swap|`) isn't followed.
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
                put(FieldPosition.of(event.pokemon.side, event.pokemon.position), FieldPokemon(event.details.species, fainted = false))
            is ShowdownEvent.Fainted -> markFainted(FieldPosition.of(event.pokemon.side, event.pokemon.position))
            else -> this
        }

    private fun put(
        position: FieldPosition?,
        pokemon: FieldPokemon,
    ): BattleField = if (position == null) this else copy(active = active + (position to pokemon))

    private fun markFainted(position: FieldPosition?): BattleField {
        val pokemon = position?.let(active::get) ?: return this
        return copy(active = active + (position to pokemon.copy(fainted = true)))
    }
}

/** One active Pokémon as the battle lines show it. */
data class FieldPokemon(
    val species: String,
    val fainted: Boolean,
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
