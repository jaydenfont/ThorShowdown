package com.example.thorshowdown.data.log

import com.example.thorshowdown.showdown.Gender
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.Status
import org.junit.Assert.assertEquals
import org.junit.Test

class BattleLogTest {
    @Test
    fun BattleLog_New_HasOnlyAnEmptyOpeningSection() {
        val log = BattleLog()

        assertEquals(listOf(LogTurn(number = 0, entries = emptyList())), log.turns)
    }

    @Test
    fun BattleLog_SwitchIn_IsRecordedUnderTheOpeningSection() {
        val event = ShowdownEvent.Switched(ROOM, GENGAR, DETAILS, CONDITION, dragged = false)

        val log = BattleLog().handle(event)

        assertEquals(listOf(BattleLogEntry.SwitchedIn(GENGAR, "Gengar", dragged = false)), log.turns.single().entries)
    }

    @Test
    fun BattleLog_TurnEvent_StartsANewSectionForLaterEntries() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.Fainted(ROOM, GENGAR))
                .handle(ShowdownEvent.Turn(ROOM, 1))
                .handle(ShowdownEvent.Fainted(ROOM, GARCHOMP))

        assertEquals(
            listOf(
                LogTurn(0, listOf(BattleLogEntry.Fainted(GENGAR))),
                LogTurn(1, listOf(BattleLogEntry.Fainted(GARCHOMP))),
            ),
            log.turns,
        )
    }

    @Test
    fun BattleLog_MoveUsed_RecordsUserMoveAndTarget() {
        val log = BattleLog().handle(ShowdownEvent.MoveUsed(ROOM, GENGAR, "Shadow Ball", GARCHOMP))

        assertEquals(listOf(BattleLogEntry.UsedMove(GENGAR, "Shadow Ball", GARCHOMP)), log.turns.single().entries)
    }

    @Test
    fun BattleLog_DamageAndHeal_RecordHpAndSource() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.Damaged(ROOM, GARCHOMP, PokemonCondition(55, 100, null, false), source = "Stealth Rock"))
                .handle(ShowdownEvent.Healed(ROOM, GARCHOMP, PokemonCondition(61, 100, null, false), source = null))

        assertEquals(
            listOf(
                BattleLogEntry.Damaged(GARCHOMP, hp = 55, maxHp = 100, source = "Stealth Rock"),
                BattleLogEntry.Healed(GARCHOMP, hp = 61, maxHp = 100, source = null),
            ),
            log.turns.single().entries,
        )
    }

    @Test
    fun BattleLog_Damage_FaintedConditionRecordsZeroHp() {
        val log = BattleLog().handle(ShowdownEvent.Damaged(ROOM, GARCHOMP, PokemonCondition(0, null, null, fainted = true), source = null))

        assertEquals(listOf(BattleLogEntry.Damaged(GARCHOMP, hp = 0, maxHp = null, source = null)), log.turns.single().entries)
    }

    @Test
    fun BattleLog_StatusStatsTeraAndCant_AreRecorded() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.StatusInflicted(ROOM, GENGAR, Status.Toxic))
                .handle(ShowdownEvent.StatusCured(ROOM, GENGAR, Status.Toxic))
                .handle(ShowdownEvent.StatChanged(ROOM, GENGAR, "spa", 2))
                .handle(ShowdownEvent.Terastallized(ROOM, GENGAR, "Ghost"))
                .handle(ShowdownEvent.CouldntMove(ROOM, GENGAR, "par", move = null))

        assertEquals(
            listOf(
                BattleLogEntry.StatusInflicted(GENGAR, Status.Toxic),
                BattleLogEntry.StatusCured(GENGAR, Status.Toxic),
                BattleLogEntry.StatChanged(GENGAR, "spa", 2),
                BattleLogEntry.Terastallized(GENGAR, "Ghost"),
                BattleLogEntry.CouldntMove(GENGAR, "par", move = null),
            ),
            log.turns.single().entries,
        )
    }

    @Test
    fun BattleLog_WeatherStartAndEnd_AreRecorded() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.WeatherChanged(ROOM, "Sandstorm", upkeep = false))
                .handle(ShowdownEvent.WeatherChanged(ROOM, weather = null, upkeep = false))

        assertEquals(
            listOf(BattleLogEntry.WeatherChanged("Sandstorm"), BattleLogEntry.WeatherChanged(null)),
            log.turns.single().entries,
        )
    }

    @Test
    fun BattleLog_WeatherUpkeepReminder_IsNotRecorded() {
        val log = BattleLog().handle(ShowdownEvent.WeatherChanged(ROOM, "Sandstorm", upkeep = true))

        assertEquals(emptyList<BattleLogEntry>(), log.turns.single().entries)
    }

    @Test
    fun BattleLog_SwapFormeIllusionAndCommander_AreRecorded() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.Swapped(ROOM, GENGAR, position = 1))
                .handle(ShowdownEvent.FormeChanged(ROOM, GARCHOMP, "Garchomp-Mega", permanent = true))
                .handle(ShowdownEvent.IllusionEnded(ROOM, ZOROARK, ZOROARK_DETAILS))
                .handle(ShowdownEvent.Activated(ROOM, TATSUGIRI, COMMANDER, of = DONDOZO))

        assertEquals(
            listOf(
                BattleLogEntry.SwappedPlaces(GENGAR),
                BattleLogEntry.FormeChanged(GARCHOMP, "Garchomp-Mega"),
                BattleLogEntry.IllusionEnded(ZOROARK),
                BattleLogEntry.Commanding(TATSUGIRI, DONDOZO),
            ),
            log.turns.single().entries,
        )
    }

    @Test
    fun BattleLog_FormeChangeThenMega_RecordsOneMegaEntryWithTheNewSpecies() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.FormeChanged(ROOM, CHARIZARD, CHARIZARD_MEGA_Y, permanent = true))
                .handle(ShowdownEvent.MegaEvolved(ROOM, CHARIZARD, CHARIZARDITE_Y))

        assertEquals(listOf(BattleLogEntry.MegaEvolved(CHARIZARD, CHARIZARD_MEGA_Y, CHARIZARDITE_Y)), log.turns.single().entries)
    }

    @Test
    fun BattleLog_MegaAfterAnotherPokemonsFormeChange_KeepsBothWithoutASpecies() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.FormeChanged(ROOM, GARCHOMP, "Garchomp-Mega", permanent = true))
                .handle(ShowdownEvent.MegaEvolved(ROOM, CHARIZARD, CHARIZARDITE_Y))

        assertEquals(
            listOf(
                BattleLogEntry.FormeChanged(GARCHOMP, "Garchomp-Mega"),
                BattleLogEntry.MegaEvolved(CHARIZARD, species = null, stone = CHARIZARDITE_Y),
            ),
            log.turns.single().entries,
        )
    }

    @Test
    fun BattleLog_FormeChangeThenUltraBurst_RecordsOneUltraBurstEntry() {
        val log =
            BattleLog()
                .handle(ShowdownEvent.FormeChanged(ROOM, NECROZMA, NECROZMA_ULTRA, permanent = true))
                .handle(ShowdownEvent.UltraBurst(ROOM, NECROZMA, ULTRANECROZIUM_Z))

        assertEquals(listOf(BattleLogEntry.UltraBurst(NECROZMA, NECROZMA_ULTRA, ULTRANECROZIUM_Z)), log.turns.single().entries)
    }

    @Test
    fun BattleLog_OtherActivation_IsNotRecorded() {
        val log = BattleLog().handle(ShowdownEvent.Activated(ROOM, GENGAR, "move: Protect", of = null))

        assertEquals(BattleLog(), log)
    }

    @Test
    fun BattleLog_CommanderWithoutAlly_IsNotRecorded() {
        val log = BattleLog().handle(ShowdownEvent.Activated(ROOM, TATSUGIRI, COMMANDER, of = null))

        assertEquals(BattleLog(), log)
    }

    @Test
    fun BattleLog_EventsWithNothingToLog_LeaveItUnchanged() {
        val log = BattleLog().handle(ShowdownEvent.Unparsed(ROOM, "upkeep", emptyList(), emptyMap())).handle(ShowdownEvent.Win(ROOM, "me"))

        assertEquals(BattleLog(), log)
    }

    private companion object {
        const val ROOM = "battle-gen9randombattle-1"
        val GENGAR = PokemonRef("p1", "a", "Gengar")
        val GARCHOMP = PokemonRef("p2", "a", "Garchomp")
        val DETAILS = PokemonDetails("Gengar", 82, Gender.Male)
        val CONDITION = PokemonCondition(241, 241, null, fainted = false)
        val ZOROARK = PokemonRef("p2", "b", "Zoroark")
        val ZOROARK_DETAILS = PokemonDetails("Zoroark", 50, Gender.Male)
        val TATSUGIRI = PokemonRef("p2", "a", "Tatsugiri")
        val DONDOZO = PokemonRef("p2", "b", "Dondozo")
        const val COMMANDER = "ability: Commander"
        val CHARIZARD = PokemonRef("p1", "a", "Charizard")
        const val CHARIZARD_MEGA_Y = "Charizard-Mega-Y"
        const val CHARIZARDITE_Y = "Charizardite Y"
        val NECROZMA = PokemonRef("p1", "b", "Necrozma")
        const val NECROZMA_ULTRA = "Necrozma-Ultra"
        const val ULTRANECROZIUM_Z = "Ultranecrozium Z"
    }
}
