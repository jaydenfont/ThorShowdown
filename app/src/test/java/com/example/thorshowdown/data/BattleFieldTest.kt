package com.example.thorshowdown.data

import com.example.thorshowdown.data.types.BaseTyping
import com.example.thorshowdown.data.types.FieldTyping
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

    @Test
    fun BattleField_SwitchIn_HasItsSpeciesTypesAndNothingAdded() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP)).handle(typeAdded("a", GRASS))

        val switchedAgain = field.handle(switched(FOE, "a", AMOONGUSS))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(AMOONGUSS)), switchedAgain.typing("a"))
    }

    @Test
    fun BattleField_SwitchInOfATerastallizedPokemon_KnowsItsTeraType() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP, teraType = STEEL))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(GARCHOMP), tera = STEEL), field.typing("a"))
    }

    @Test
    fun BattleField_FormeChange_TakesTheNewSpeciesTypesAndKeepsTera() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", MIMIKYU, teraType = STEEL))
                .handle(typeAdded("a", GRASS))

        val changed = field.handle(ShowdownEvent.FormeChanged(ROOM, PokemonRef(FOE, "a", MIMIKYU), MIMIKYU_BUSTED, permanent = true))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(MIMIKYU_BUSTED), tera = STEEL), changed.typing("a"))
    }

    @Test
    fun BattleField_IllusionEnds_TakesTheRealSpeciesTypesAndKeepsAddedAndTera() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP, teraType = STEEL))
                .handle(typeAdded("a", GRASS))

        val revealed = field.handle(illusionEnded("a"))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(ZOROARK), added = GRASS, tera = STEEL), revealed.typing("a"))
    }

    @Test
    fun BattleField_IllusionEndsAfterATypeChange_KeepsTheChangedTypes() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP)).handle(typeChanged("a", WATER))

        val revealed = field.handle(illusionEnded("a"))

        assertEquals(FieldTyping(BaseTyping.Named(listOf(WATER))), revealed.typing("a"))
    }

    @Test
    fun BattleField_Terastallization_SetsTeraAndClearsTheAddedType() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP)).handle(typeAdded("a", GRASS))

        val terastallized = field.handle(ShowdownEvent.Terastallized(ROOM, PokemonRef(FOE, "a", GARCHOMP), STEEL))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(GARCHOMP), tera = STEEL), terastallized.typing("a"))
    }

    @Test
    fun BattleField_TypeChange_NamesTheNewTypesAndClearsTheAddedOne() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP)).handle(typeAdded("a", GRASS))

        val changed = field.handle(typeChanged("a", "Water/Dark"))

        assertEquals(FieldTyping(BaseTyping.Named(listOf(WATER, DARK))), changed.typing("a"))
    }

    @Test
    fun BattleField_ReflectType_CopiesTheOtherPokemonsBaseAndAddedType() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP))
                .handle(switched(FOE, "b", AMOONGUSS))
                .handle(typeAdded("b", DARK))

        val reflected = field.handle(typeChanged("a", types = null, of = PokemonRef(FOE, "b", AMOONGUSS)))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(AMOONGUSS), added = DARK), reflected.typing("a"))
    }

    @Test
    fun BattleField_ReflectTypeOnATerastallizedPokemon_CopiesItsTeraType() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP))
                .handle(switched(FOE, "b", AMOONGUSS, teraType = STEEL))

        val reflected = field.handle(typeChanged("a", types = null, of = PokemonRef(FOE, "b", AMOONGUSS)))

        assertEquals(FieldTyping(BaseTyping.Named(listOf(STEEL))), reflected.typing("a"))
    }

    @Test
    fun BattleField_ReflectTypeOnAStellarPokemon_CopiesItsBaseTypes() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP))
                .handle(switched(FOE, "b", AMOONGUSS, teraType = "Stellar"))

        val reflected = field.handle(typeChanged("a", types = null, of = PokemonRef(FOE, "b", AMOONGUSS)))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(AMOONGUSS)), reflected.typing("a"))
    }

    @Test
    fun BattleField_ReflectTypeOfNobodyKnown_MakesTheTypesUnknown() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP)).handle(typeAdded("a", GRASS))

        val withoutOther = field.handle(typeChanged("a", types = null, of = null))
        val emptyPosition = field.handle(typeChanged("a", types = null, of = PokemonRef(FOE, "b", AMOONGUSS)))

        assertEquals(FieldTyping(BaseTyping.Unknown), withoutOther.typing("a"))
        assertEquals(FieldTyping(BaseTyping.Unknown), emptyPosition.typing("a"))
    }

    @Test
    fun BattleField_TypeAdded_ReplacesAnEarlierAddedType() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP)).handle(typeAdded("a", GRASS))

        val added = field.handle(typeAdded("a", "Ghost"))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(GARCHOMP), added = "Ghost"), added.typing("a"))
    }

    @Test
    fun BattleField_TypeAddedWithoutAType_LeavesTheFieldUnchanged() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP))

        assertSame(field, field.handle(typeAdded("a", type = null)))
    }

    @Test
    fun BattleField_TypeChangeEnds_ReturnsToTheSpeciesTypes() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP))
                .handle(typeChanged("a", WATER))
                .handle(typeAdded("a", GRASS))

        val ended = field.handle(ShowdownEvent.EffectEnded(ROOM, PokemonRef(FOE, "a", GARCHOMP), TYPE_CHANGE))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(GARCHOMP)), ended.typing("a"))
    }

    @Test
    fun BattleField_Transform_CopiesTypesButKeepsItsOwnTeraAndSpecies() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", DITTO, teraType = STEEL))
                .handle(switched(US, "a", GHOLDENGO, teraType = WATER))
                .handle(ShowdownEvent.EffectStarted(ROOM, PokemonRef(US, "a", GHOLDENGO), TYPE_ADD, GRASS, of = null))

        val transformed = field.handle(transformed(into = PokemonRef(US, "a", GHOLDENGO)))

        assertEquals(FieldTyping(BaseTyping.OfSpecies(GHOLDENGO), added = GRASS, tera = STEEL), transformed.typing("a"))
        assertEquals(DITTO, transformed.at(FOE, 1)?.species)
    }

    @Test
    fun BattleField_TransformIntoNobodyKnown_MakesTheTypesUnknown() {
        val field = BattleField().handle(switched(FOE, "a", DITTO, teraType = STEEL))

        val transformed = field.handle(transformed(into = PokemonRef(US, "a", GHOLDENGO)))

        assertEquals(FieldTyping(BaseTyping.Unknown, tera = STEEL), transformed.typing("a"))
    }

    @Test
    fun BattleField_AllySwitchAndFaint_CarryTheTypesAlong() {
        val field =
            BattleField()
                .handle(switched(FOE, "a", GARCHOMP))
                .handle(switched(FOE, "b", AMOONGUSS))
                .handle(typeChanged("a", WATER))

        val moved =
            field
                .handle(ShowdownEvent.Swapped(ROOM, PokemonRef(FOE, "a", GARCHOMP), position = 1))
                .handle(ShowdownEvent.Fainted(ROOM, PokemonRef(FOE, "b", GARCHOMP)))

        assertEquals(FieldTyping(BaseTyping.Named(listOf(WATER))), moved.typing("b"))
        assertEquals(FieldTyping(BaseTyping.OfSpecies(AMOONGUSS)), moved.typing("a"))
    }

    @Test
    fun BattleField_UnrelatedEffect_LeavesTheFieldUnchanged() {
        val field = BattleField().handle(switched(FOE, "a", GARCHOMP))
        val garchomp = PokemonRef(FOE, "a", GARCHOMP)

        assertSame(field, field.handle(ShowdownEvent.EffectStarted(ROOM, garchomp, SUBSTITUTE, detail = null, of = null)))
        assertSame(field, field.handle(ShowdownEvent.EffectEnded(ROOM, garchomp, SUBSTITUTE)))
    }

    private fun BattleField.typing(foePosition: String): FieldTyping? = at(FOE, if (foePosition == "a") 1 else 2)?.typing

    private fun typeChanged(
        foePosition: String,
        types: String?,
        of: PokemonRef? = null,
    ) = ShowdownEvent.EffectStarted(ROOM, PokemonRef(FOE, foePosition, GARCHOMP), TYPE_CHANGE, types, of)

    private fun typeAdded(
        foePosition: String,
        type: String?,
    ) = ShowdownEvent.EffectStarted(ROOM, PokemonRef(FOE, foePosition, GARCHOMP), TYPE_ADD, type, of = null)

    private fun illusionEnded(foePosition: String) =
        ShowdownEvent.IllusionEnded(ROOM, PokemonRef(FOE, foePosition, ZOROARK), PokemonDetails(ZOROARK, LEVEL, Gender.Male))

    private fun transformed(into: PokemonRef) = ShowdownEvent.Transformed(ROOM, PokemonRef(FOE, "a", DITTO), into)

    private fun commanding() =
        BattleField()
            .handle(switched(FOE, "a", TATSUGIRI))
            .handle(switched(FOE, "b", DONDOZO))
            .handle(ShowdownEvent.Activated(ROOM, PokemonRef(FOE, "a", TATSUGIRI), COMMANDER, of = PokemonRef(FOE, "b", DONDOZO)))

    private fun switched(
        side: String,
        position: String,
        species: String,
        teraType: String? = null,
    ) = ShowdownEvent.Switched(
        ROOM,
        PokemonRef(side, position, species),
        PokemonDetails(species, LEVEL, Gender.Male),
        PokemonCondition.parse(FULL_HP),
        dragged = false,
        teraType = teraType,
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
        const val DITTO = "Ditto"
        const val TYPE_CHANGE = "typechange"
        const val TYPE_ADD = "typeadd"
        const val SUBSTITUTE = "Substitute"
        const val STEEL = "Steel"
        const val WATER = "Water"
        const val DARK = "Dark"
        const val GRASS = "Grass"
        const val LEVEL = 50
        const val FULL_HP = "100/100"
    }
}
