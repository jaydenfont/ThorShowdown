package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.log.BattleLogEntry
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.Status

/** Whose Pokémon: ours or the opponent's. */
enum class Owner { You, Opponent }

/** A Pokémon in the log, by [owner] and nickname. */
data class LogActor(
    val owner: Owner,
    val name: String,
)

/** How much HP a Pokémon has left. The server shows exact HP for our side only; the opponent's is a percentage. */
sealed interface HpReading {
    data class Exact(
        val hp: Int,
        val maxHp: Int?,
    ) : HpReading

    data class Percent(
        val percent: Int,
    ) : HpReading
}

/** One line of the battle log, with who and what resolved. The words come from string resources. */
sealed interface LogLine {
    data class SwitchedIn(
        val actor: LogActor,
        val species: String,
        val dragged: Boolean,
    ) : LogLine

    data class UsedMove(
        val actor: LogActor,
        val move: String,
    ) : LogLine

    data class Damaged(
        val actor: LogActor,
        val hp: HpReading,
        val source: String?,
    ) : LogLine

    data class Healed(
        val actor: LogActor,
        val hp: HpReading,
        val source: String?,
    ) : LogLine

    data class Fainted(
        val actor: LogActor,
    ) : LogLine

    data class StatusInflicted(
        val actor: LogActor,
        val status: Status,
    ) : LogLine

    data class StatusCured(
        val actor: LogActor,
        val status: Status?,
    ) : LogLine

    data class StatChanged(
        val actor: LogActor,
        val stat: String,
        val stages: Int,
    ) : LogLine

    data class WeatherChanged(
        val weather: String?,
    ) : LogLine

    data class CouldntMove(
        val actor: LogActor,
        val reason: String,
        val move: String?,
    ) : LogLine

    data class Terastallized(
        val actor: LogActor,
        val type: String,
    ) : LogLine

    data class MegaEvolved(
        val actor: LogActor,
        val species: String?,
        val stone: String,
    ) : LogLine

    data class UltraBurst(
        val actor: LogActor,
        val species: String?,
        val item: String,
    ) : LogLine

    data class SwappedPlaces(
        val actor: LogActor,
    ) : LogLine

    data class FormeChanged(
        val actor: LogActor,
        val species: String,
    ) : LogLine

    data class IllusionEnded(
        val actor: LogActor,
    ) : LogLine

    /** A Tatsugiri ([actor]) commanding its [ally] Dondozo. */
    data class Commanding(
        val actor: LogActor,
        val ally: LogActor,
    ) : LogLine
}

/** The lines of one turn, under its heading. */
data class LogTurnUi(
    val number: Int,
    val lines: List<LogLine>,
)

/** Turns a session's [com.example.thorshowdown.data.log.BattleLog] into what the log panel shows. */
object BattleLogUi {
    private const val PERCENT = 100

    /** Sections with nothing in them are left out. Without a request we can't tell our side, so everyone counts as the opponent. */
    fun from(session: BattleSession): List<LogTurnUi> {
        val ownSide = session.request?.side?.id
        return session.log.turns
            .filter { it.entries.isNotEmpty() }
            .map { turn -> LogTurnUi(turn.number, turn.entries.map { lineOf(it, ownSide) }) }
    }

    private fun lineOf(
        entry: BattleLogEntry,
        ownSide: String?,
    ): LogLine {
        fun actor(pokemon: PokemonRef) = LogActor(if (pokemon.side == ownSide) Owner.You else Owner.Opponent, pokemon.name)

        fun hp(
            pokemon: PokemonRef,
            hp: Int,
            maxHp: Int?,
        ): HpReading = if (pokemon.side == ownSide || maxHp == null) HpReading.Exact(hp, maxHp) else HpReading.Percent(hp * PERCENT / maxHp)
        return when (entry) {
            is BattleLogEntry.SwitchedIn -> LogLine.SwitchedIn(actor(entry.pokemon), entry.species, entry.dragged)
            is BattleLogEntry.UsedMove -> LogLine.UsedMove(actor(entry.pokemon), entry.move)
            is BattleLogEntry.Damaged ->
                LogLine.Damaged(
                    actor(entry.pokemon),
                    hp(entry.pokemon, entry.hp, entry.maxHp),
                    entry.source?.let(LogWords::source),
                )
            is BattleLogEntry.Healed ->
                LogLine.Healed(
                    actor(entry.pokemon),
                    hp(entry.pokemon, entry.hp, entry.maxHp),
                    entry.source?.let(LogWords::source),
                )
            is BattleLogEntry.Fainted -> LogLine.Fainted(actor(entry.pokemon))
            is BattleLogEntry.StatusInflicted -> LogLine.StatusInflicted(actor(entry.pokemon), entry.status)
            is BattleLogEntry.StatusCured -> LogLine.StatusCured(actor(entry.pokemon), entry.status)
            is BattleLogEntry.StatChanged -> LogLine.StatChanged(actor(entry.pokemon), entry.stat, entry.stages)
            is BattleLogEntry.WeatherChanged -> LogLine.WeatherChanged(entry.weather)
            is BattleLogEntry.CouldntMove -> LogLine.CouldntMove(actor(entry.pokemon), entry.reason, entry.move)
            is BattleLogEntry.Terastallized -> LogLine.Terastallized(actor(entry.pokemon), entry.type)
            is BattleLogEntry.MegaEvolved -> LogLine.MegaEvolved(actor(entry.pokemon), entry.species, entry.stone)
            is BattleLogEntry.UltraBurst -> LogLine.UltraBurst(actor(entry.pokemon), entry.species, entry.item)
            is BattleLogEntry.SwappedPlaces -> LogLine.SwappedPlaces(actor(entry.pokemon))
            is BattleLogEntry.FormeChanged -> LogLine.FormeChanged(actor(entry.pokemon), entry.species)
            is BattleLogEntry.IllusionEnded -> LogLine.IllusionEnded(actor(entry.pokemon))
            is BattleLogEntry.Commanding -> LogLine.Commanding(actor(entry.pokemon), actor(entry.ally))
        }
    }
}
