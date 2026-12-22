package com.example.thorshowdown.data.log

import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.Status

/** One thing that happened in a battle. Holds facts only; the words shown to the player are made elsewhere. */
sealed interface BattleLogEntry {
    data class SwitchedIn(
        val pokemon: PokemonRef,
        val species: String,
        val dragged: Boolean,
    ) : BattleLogEntry

    data class UsedMove(
        val pokemon: PokemonRef,
        val move: String,
        val target: PokemonRef?,
    ) : BattleLogEntry

    /** [hp] is what [pokemon] has left; [maxHp] is null when the server didn't say (fainted). */
    data class Damaged(
        val pokemon: PokemonRef,
        val hp: Int,
        val maxHp: Int?,
        val source: String?,
    ) : BattleLogEntry

    data class Healed(
        val pokemon: PokemonRef,
        val hp: Int,
        val maxHp: Int?,
        val source: String?,
    ) : BattleLogEntry

    data class Fainted(
        val pokemon: PokemonRef,
    ) : BattleLogEntry

    data class StatusInflicted(
        val pokemon: PokemonRef,
        val status: Status,
    ) : BattleLogEntry

    data class StatusCured(
        val pokemon: PokemonRef,
        val status: Status?,
    ) : BattleLogEntry

    /** [stages] is negative when the stat fell. */
    data class StatChanged(
        val pokemon: PokemonRef,
        val stat: String,
        val stages: Int,
    ) : BattleLogEntry

    /** [weather] is null when it ended. */
    data class WeatherChanged(
        val weather: String?,
    ) : BattleLogEntry

    data class CouldntMove(
        val pokemon: PokemonRef,
        val reason: String,
        val move: String?,
    ) : BattleLogEntry

    data class Terastallized(
        val pokemon: PokemonRef,
        val type: String,
    ) : BattleLogEntry

    /** [pokemon] Mega Evolved into [species] (null when the server didn't say just before) with [stone]. */
    data class MegaEvolved(
        val pokemon: PokemonRef,
        val species: String?,
        val stone: String,
    ) : BattleLogEntry

    /** [pokemon] Ultra Burst into [species] (null when the server didn't say just before) with [item]. */
    data class UltraBurst(
        val pokemon: PokemonRef,
        val species: String?,
        val item: String,
    ) : BattleLogEntry

    /** Ally Switch: [pokemon] traded places with the Pokémon beside it. */
    data class SwappedPlaces(
        val pokemon: PokemonRef,
    ) : BattleLogEntry

    /** [pokemon] changed form, for the rest of the battle or for now. */
    data class FormeChanged(
        val pokemon: PokemonRef,
        val species: String,
    ) : BattleLogEntry

    /** Illusion ended: [pokemon] names the real Pokémon. */
    data class IllusionEnded(
        val pokemon: PokemonRef,
    ) : BattleLogEntry

    /** Commander: a Tatsugiri ([pokemon]) went inside its [ally] Dondozo. */
    data class Commanding(
        val pokemon: PokemonRef,
        val ally: PokemonRef,
    ) : BattleLogEntry
}
