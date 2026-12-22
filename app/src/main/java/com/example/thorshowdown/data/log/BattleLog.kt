package com.example.thorshowdown.data.log

import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ShowdownEvent

/** The entries of one turn; turn 0 holds what happened before the first turn (the lead Pokémon). */
data class LogTurn(
    val number: Int,
    val entries: List<BattleLogEntry>,
)

/** What has happened in one battle so far, grouped by turn. Immutable: [handle] returns the next log. */
data class BattleLog(
    val turns: List<LogTurn> = listOf(LogTurn(OPENING_TURN, emptyList())),
) {
    /** The log after [event]; unchanged for events that aren't part of the battle story. */
    fun handle(event: ShowdownEvent): BattleLog =
        when (event) {
            is ShowdownEvent.Turn -> copy(turns = turns + LogTurn(event.number, emptyList()))
            is ShowdownEvent.MegaEvolved ->
                withFormeChange(event.pokemon) { species -> BattleLogEntry.MegaEvolved(event.pokemon, species, event.stone) }
            is ShowdownEvent.UltraBurst ->
                withFormeChange(event.pokemon) { species -> BattleLogEntry.UltraBurst(event.pokemon, species, event.item) }
            else -> entryFor(event)?.let(::withEntry) ?: this
        }

    /**
     * The server sends the new form (`|detailschange|`) just before `|-mega|` or `|-burst|`. That line is
     * folded into the [entry] made from its species, so the log says it once.
     */
    private fun withFormeChange(
        pokemon: PokemonRef,
        entry: (species: String?) -> BattleLogEntry,
    ): BattleLog {
        val current = turns.last()
        val formeChange = (current.entries.lastOrNull() as? BattleLogEntry.FormeChanged)?.takeIf { it.pokemon == pokemon }
        val kept = if (formeChange == null) current.entries else current.entries.dropLast(1)
        return copy(turns = turns.dropLast(1) + current.copy(entries = kept + entry(formeChange?.species)))
    }

    private fun withEntry(entry: BattleLogEntry): BattleLog {
        val current = turns.last()
        return copy(turns = turns.dropLast(1) + current.copy(entries = current.entries + entry))
    }

    private fun entryFor(event: ShowdownEvent): BattleLogEntry? =
        when (event) {
            is ShowdownEvent.Switched -> BattleLogEntry.SwitchedIn(event.pokemon, event.details.species, event.dragged)
            is ShowdownEvent.MoveUsed -> BattleLogEntry.UsedMove(event.pokemon, event.move, event.target)
            is ShowdownEvent.Damaged ->
                BattleLogEntry.Damaged(event.pokemon, event.condition.hp, event.condition.maxHp, event.source)
            is ShowdownEvent.Healed ->
                BattleLogEntry.Healed(event.pokemon, event.condition.hp, event.condition.maxHp, event.source)
            is ShowdownEvent.Fainted -> BattleLogEntry.Fainted(event.pokemon)
            is ShowdownEvent.StatusInflicted -> BattleLogEntry.StatusInflicted(event.pokemon, event.status)
            is ShowdownEvent.StatusCured -> BattleLogEntry.StatusCured(event.pokemon, event.status)
            is ShowdownEvent.StatChanged -> BattleLogEntry.StatChanged(event.pokemon, event.stat, event.stages)
            is ShowdownEvent.WeatherChanged -> BattleLogEntry.WeatherChanged(event.weather).takeUnless { event.upkeep }
            is ShowdownEvent.CouldntMove -> BattleLogEntry.CouldntMove(event.pokemon, event.reason, event.move)
            is ShowdownEvent.Terastallized -> BattleLogEntry.Terastallized(event.pokemon, event.type)
            is ShowdownEvent.Swapped -> BattleLogEntry.SwappedPlaces(event.pokemon)
            is ShowdownEvent.FormeChanged -> BattleLogEntry.FormeChanged(event.pokemon, event.species)
            is ShowdownEvent.IllusionEnded -> BattleLogEntry.IllusionEnded(event.pokemon)
            is ShowdownEvent.Activated -> commanding(event)
            else -> null
        }

    /** Of the `-activate` lines only Commander is logged, and only when it names the Dondozo. */
    private fun commanding(event: ShowdownEvent.Activated): BattleLogEntry? =
        event.of?.takeIf { event.effect == COMMANDER }?.let { BattleLogEntry.Commanding(event.pokemon, it) }

    private companion object {
        const val OPENING_TURN = 0
        const val COMMANDER = "ability: Commander"
    }
}
