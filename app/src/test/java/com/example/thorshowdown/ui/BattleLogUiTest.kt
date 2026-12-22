package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.log.BattleLog
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.Side
import com.example.thorshowdown.showdown.Status
import org.junit.Assert.assertEquals
import org.junit.Test

class BattleLogUiTest {
    @Test
    fun BattleLogUi_OwnSidePokemon_IsAttributedToYou() {
        val log = ui(ShowdownEvent.Fainted(ROOM, MINE))

        assertEquals(listOf(LogLine.Fainted(LogActor(Owner.You, "Gengar"))), log.single().lines)
    }

    @Test
    fun BattleLogUi_OtherSide_IsAttributedToTheOpponent() {
        val log = ui(ShowdownEvent.Fainted(ROOM, THEIRS))

        assertEquals(listOf(LogLine.Fainted(LogActor(Owner.Opponent, "Garchomp"))), log.single().lines)
    }

    @Test
    fun BattleLogUi_YouAreSideTwo_AttributesSideTwoToYou() {
        val session = session(ShowdownEvent.Fainted(ROOM, THEIRS), ownSide = "p2")

        val lines = BattleLogUi.from(session).single().lines

        assertEquals(listOf(LogLine.Fainted(LogActor(Owner.You, "Garchomp"))), lines)
    }

    @Test
    fun BattleLogUi_NoRequestYet_AttributesEveryoneToTheOpponent() {
        val session = BattleSession(ROOM, log = BattleLog().handle(ShowdownEvent.Fainted(ROOM, MINE)))

        val lines = BattleLogUi.from(session).single().lines

        assertEquals(listOf(LogLine.Fainted(LogActor(Owner.Opponent, "Gengar"))), lines)
    }

    @Test
    fun BattleLogUi_OwnDamage_ShowsExactHp() {
        val log = ui(ShowdownEvent.Damaged(ROOM, MINE, PokemonCondition(263, 300, null, false), source = "Stealth Rock"))

        assertEquals(
            listOf(LogLine.Damaged(LogActor(Owner.You, "Gengar"), HpReading.Exact(263, 300), source = "Stealth Rock")),
            log.single().lines,
        )
    }

    @Test
    fun BattleLogUi_OpponentDamage_ShowsPercent() {
        val log = ui(ShowdownEvent.Damaged(ROOM, THEIRS, PokemonCondition(55, 100, null, false), source = null))

        assertEquals(
            listOf(LogLine.Damaged(LogActor(Owner.Opponent, "Garchomp"), HpReading.Percent(55), source = null)),
            log.single().lines,
        )
    }

    @Test
    fun BattleLogUi_OpponentHpNotOutOfAHundred_ConvertsToPercent() {
        val log = ui(ShowdownEvent.Healed(ROOM, THEIRS, PokemonCondition(150, 300, null, false), source = null))

        assertEquals(listOf(LogLine.Healed(LogActor(Owner.Opponent, "Garchomp"), HpReading.Percent(50), source = null)), log.single().lines)
    }

    @Test
    fun BattleLogUi_PrefixedSource_ShowsJustTheName() {
        val log = ui(ShowdownEvent.Healed(ROOM, THEIRS, PokemonCondition(55, 100, null, false), source = "item: Leftovers"))

        assertEquals(
            listOf(LogLine.Healed(LogActor(Owner.Opponent, "Garchomp"), HpReading.Percent(55), source = "Leftovers")),
            log.single().lines,
        )
    }

    @Test
    fun BattleLogUi_FaintedCondition_ShowsZeroHp() {
        val log = ui(ShowdownEvent.Damaged(ROOM, MINE, PokemonCondition(0, null, null, fainted = true), source = null))

        assertEquals(listOf(LogLine.Damaged(LogActor(Owner.You, "Gengar"), HpReading.Exact(0, null), source = null)), log.single().lines)
    }

    @Test
    fun BattleLogUi_MoveStatusStatAndWeather_KeepTheirFacts() {
        val log =
            ui(
                ShowdownEvent.MoveUsed(ROOM, MINE, "Shadow Ball", THEIRS),
                ShowdownEvent.StatusInflicted(ROOM, THEIRS, Status.Burn),
                ShowdownEvent.StatChanged(ROOM, MINE, "spa", 2),
                ShowdownEvent.WeatherChanged(ROOM, "Sandstorm", upkeep = false),
            )

        assertEquals(
            listOf(
                LogLine.UsedMove(LogActor(Owner.You, "Gengar"), "Shadow Ball"),
                LogLine.StatusInflicted(LogActor(Owner.Opponent, "Garchomp"), Status.Burn),
                LogLine.StatChanged(LogActor(Owner.You, "Gengar"), "spa", 2),
                LogLine.WeatherChanged("Sandstorm"),
            ),
            log.single().lines,
        )
    }

    @Test
    fun BattleLogUi_SwapFormeIllusionAndCommander_KeepTheirFacts() {
        val log =
            ui(
                ShowdownEvent.Swapped(ROOM, MINE, position = 1),
                ShowdownEvent.FormeChanged(ROOM, THEIRS, "Garchomp-Mega", permanent = true),
                ShowdownEvent.IllusionEnded(ROOM, THEIRS, PokemonDetails("Garchomp", 50, null)),
                ShowdownEvent.Activated(ROOM, THEIRS, "ability: Commander", of = THEIR_ALLY),
            )

        assertEquals(
            listOf(
                LogLine.SwappedPlaces(LogActor(Owner.You, "Gengar")),
                LogLine.FormeChanged(LogActor(Owner.Opponent, "Garchomp"), "Garchomp-Mega"),
                LogLine.IllusionEnded(LogActor(Owner.Opponent, "Garchomp")),
                LogLine.Commanding(LogActor(Owner.Opponent, "Garchomp"), LogActor(Owner.Opponent, "Dondozo")),
            ),
            log.single().lines,
        )
    }

    @Test
    fun BattleLogUi_MegaAndUltraBurst_KeepSpeciesAndItem() {
        val log =
            ui(
                ShowdownEvent.FormeChanged(ROOM, MINE, "Gengar-Mega", permanent = true),
                ShowdownEvent.MegaEvolved(ROOM, MINE, "Gengarite"),
                ShowdownEvent.UltraBurst(ROOM, THEIRS, "Ultranecrozium Z"),
            )

        assertEquals(
            listOf(
                LogLine.MegaEvolved(LogActor(Owner.You, "Gengar"), "Gengar-Mega", "Gengarite"),
                LogLine.UltraBurst(LogActor(Owner.Opponent, "Garchomp"), species = null, item = "Ultranecrozium Z"),
            ),
            log.single().lines,
        )
    }

    @Test
    fun BattleLogUi_Turns_KeepTheirNumbersAndSkipEmptySections() {
        val log = ui(ShowdownEvent.Turn(ROOM, 1), ShowdownEvent.Fainted(ROOM, THEIRS), ShowdownEvent.Turn(ROOM, 2))

        assertEquals(listOf(1), log.map { it.number })
    }

    private fun ui(vararg events: ShowdownEvent): List<LogTurnUi> = BattleLogUi.from(session(*events))

    private fun session(
        vararg events: ShowdownEvent,
        ownSide: String = "p1",
    ): BattleSession =
        BattleSession(
            ROOM,
            request = BattleRequest(side = Side("me", ownSide)),
            log = events.fold(BattleLog()) { log, event -> log.handle(event) },
        )

    private companion object {
        const val ROOM = "battle-gen9randombattle-1"
        val MINE = PokemonRef("p1", "a", "Gengar")
        val THEIRS = PokemonRef("p2", "a", "Garchomp")
        val THEIR_ALLY = PokemonRef("p2", "b", "Dondozo")
    }
}
