package com.example.thorshowdown.data

import com.example.thorshowdown.showdown.Gender
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ShowdownEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class BattleFieldTest {
    @Test
    fun BattleField_SwitchesIntoBothFoePositions_KeepsEachSpeciesByPosition() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP))
                .handle(switched(FOE, "b", AMOONGUSS))

        assertEquals(FieldPokemon(GARCHOMP, fainted = false), field.at(FOE, 1))
        assertEquals(FieldPokemon(AMOONGUSS, fainted = false), field.at(FOE, 2))
    }

    @Test
    fun BattleField_Faint_MarksThatPositionFainted() {
        val field = BattleField().handle(switched(FOE, "b", AMOONGUSS))

        val fainted = field.handle(ShowdownEvent.Fainted(ROOM, PokemonRef(FOE, "b", AMOONGUSS)))

        assertEquals(FieldPokemon(AMOONGUSS, fainted = true), fainted.at(FOE, 2))
    }

    @Test
    fun BattleField_SwitchAfterFaint_ReplacesThePokemon() {
        val field =
            BattleField()
                .handle(switched(US, "a", GHOLDENGO))
                .handle(ShowdownEvent.Fainted(ROOM, PokemonRef(US, "a", GHOLDENGO)))

        val replaced = field.handle(switched(US, "a", GARCHOMP))

        assertEquals(FieldPokemon(GARCHOMP, fainted = false), replaced.at(US, 1))
    }

    @Test
    fun BattleField_EmptyPosition_IsNull() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP))

        assertNull(field.at(FOE, 2))
    }

    @Test
    fun BattleField_LineAboutNoPosition_LeavesTheFieldUnchanged() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP))

        val unchanged = field.handle(ShowdownEvent.Turn(ROOM, 2))

        assertSame(field, unchanged)
    }

    @Test
    fun BattleField_AllySwitch_TheTwoPokemonTradePlaces() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP))
                .handle(switched(FOE, "b", AMOONGUSS))

        val swapped = field.handle(ShowdownEvent.Swapped(ROOM, PokemonRef(FOE, "a", GARCHOMP), position = 1))

        assertEquals(FieldPokemon(AMOONGUSS, fainted = false), swapped.at(FOE, 1))
        assertEquals(FieldPokemon(GARCHOMP, fainted = false), swapped.at(FOE, 2))
    }

    @Test
    fun BattleField_SwapIntoAnEmptyPosition_LeavesTheOldOneEmpty() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP))

        val swapped = field.handle(ShowdownEvent.Swapped(ROOM, PokemonRef(FOE, "a", GARCHOMP), position = 1))

        assertNull(swapped.at(FOE, 1))
        assertEquals(FieldPokemon(GARCHOMP, fainted = false), swapped.at(FOE, 2))
    }

    @Test
    fun BattleField_FormeChange_RenamesThePokemonInPlace() {
        val field = BattleField().handle(switched(FOE, "b", MIMIKYU))

        val changed = field.handle(ShowdownEvent.FormeChanged(ROOM, PokemonRef(FOE, "b", MIMIKYU), MIMIKYU_BUSTED, permanent = true))

        assertEquals(FieldPokemon(MIMIKYU_BUSTED, fainted = false), changed.at(FOE, 2))
    }

    @Test
    fun BattleField_IllusionEnds_ShowsTheRealPokemon() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP))

        val revealed =
            field.handle(
                ShowdownEvent.IllusionEnded(ROOM, PokemonRef(FOE, "a", ZOROARK), PokemonDetails(ZOROARK, LEVEL, Gender.Male)),
            )

        assertEquals(FieldPokemon(ZOROARK, fainted = false), revealed.at(FOE, 1))
    }

    @Test
    fun BattleField_CommanderActivates_MarksTatsugiriCommanding() {
        val field = commanding()

        assertEquals(FieldPokemon(TATSUGIRI, fainted = false, commanding = true), field.at(FOE, 1))
        assertEquals(FieldPokemon(DONDOZO, fainted = false), field.at(FOE, 2))
    }

    @Test
    fun BattleField_DondozoFaints_TatsugiriStopsCommanding() {
        val field = commanding().handle(ShowdownEvent.Fainted(ROOM, PokemonRef(FOE, "b", DONDOZO)))

        assertEquals(FieldPokemon(TATSUGIRI, fainted = false, commanding = false), field.at(FOE, 1))
    }

    @Test
    fun BattleField_OtherActivation_LeavesTheFieldUnchanged() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP))

        val unchanged = field.handle(ShowdownEvent.Activated(ROOM, PokemonRef(FOE, "a", GARCHOMP), PROTECT, of = null))

        assertSame(field, unchanged)
    }

    private fun commanding() =
        BattleField()
            .handle(switched(FOE, "a", TATSUGIRI))
            .handle(switched(FOE, "b", DONDOZO))
            .handle(ShowdownEvent.Activated(ROOM, PokemonRef(FOE, "a", TATSUGIRI), COMMANDER, of = PokemonRef(FOE, "b", DONDOZO)))

    private fun switched(
        side: String,
        position: String,
        species: String,
    ) = ShowdownEvent.Switched(
        ROOM,
        PokemonRef(side, position, species),
        PokemonDetails(species, LEVEL, Gender.Male),
        PokemonCondition.parse(FULL_HP),
        dragged = false,
    )

    private companion object {
        const val ROOM = "battle-gen9vgc2026regi-1"
        const val US = "p1"
        const val FOE = "p2"
        const val GARCHOMP = "Garchomp"
        const val AMOONGUSS = "Amoonguss"
        const val GHOLDENGO = "Gholdengo"
        const val MIMIKYU = "Mimikyu"
        const val MIMIKYU_BUSTED = "Mimikyu-Busted"
        const val ZOROARK = "Zoroark"
        const val TATSUGIRI = "Tatsugiri"
        const val DONDOZO = "Dondozo"
        const val COMMANDER = "ability: Commander"
        const val PROTECT = "move: Protect"
        const val LEVEL = 50
        const val FULL_HP = "100/100"
    }
}
