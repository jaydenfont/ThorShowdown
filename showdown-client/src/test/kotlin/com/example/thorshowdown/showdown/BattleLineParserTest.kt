package com.example.thorshowdown.showdown

import com.example.thorshowdown.showdown.fakes.LogCapture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BattleLineParserTest {
    @Test
    fun PokemonRef_ActiveSlot_SplitsSidePositionAndName() {
        val ref = PokemonRef.parse("p1a: Gengar")

        assertEquals(PokemonRef(side = "p1", position = "a", name = "Gengar"), ref)
    }

    @Test
    fun PokemonRef_BenchedPokemon_HasNoPosition() {
        val ref = PokemonRef.parse("p2: Garchomp")

        assertEquals(PokemonRef(side = "p2", position = null, name = "Garchomp"), ref)
    }

    @Test
    fun PokemonRef_NameContainingColon_KeepsWholeName() {
        val ref = PokemonRef.parse("p2a: Type: Null")

        assertEquals("Type: Null", ref.name)
    }

    @Test
    fun ProtocolParser_SwitchLine_BecomesSwitched() {
        val events = parse("|switch|p1a: Landorus-Therian|Landorus-Therian, L78, M|300/300")

        assertEquals(
            listOf(
                ShowdownEvent.Switched(
                    ROOM,
                    PokemonRef("p1", "a", "Landorus-Therian"),
                    PokemonDetails("Landorus-Therian", 78, Gender.Male),
                    PokemonCondition(300, 300, null, fainted = false),
                    dragged = false,
                ),
            ),
            events,
        )
    }

    @Test
    fun ProtocolParser_DragLine_BecomesDraggedSwitch() {
        val events = parse("|drag|p2a: Garchomp|Garchomp, L80, M|100/100")

        assertEquals(true, (events.single() as ShowdownEvent.Switched).dragged)
    }

    @Test
    fun ProtocolParser_MoveLine_BecomesMoveUsedWithTarget() {
        val events = parse("|move|p1a: Gengar|Shadow Ball|p2a: Dragapult")

        assertEquals(
            listOf(ShowdownEvent.MoveUsed(ROOM, PokemonRef("p1", "a", "Gengar"), "Shadow Ball", PokemonRef("p2", "a", "Dragapult"))),
            events,
        )
    }

    @Test
    fun ProtocolParser_MoveLineWithoutTarget_HasNoTarget() {
        val events = parse("|move|p1a: Gengar|Haze|")

        assertEquals(null, (events.single() as ShowdownEvent.MoveUsed).target)
    }

    @Test
    fun ProtocolParser_MoveLineWithTrailingTags_IgnoresTags() {
        val events = parse("|move|p1a: Gengar|Shadow Ball|p2a: Dragapult|[miss]")

        assertEquals("Shadow Ball", (events.single() as ShowdownEvent.MoveUsed).move)
    }

    @Test
    fun ProtocolParser_DamageLine_BecomesDamagedWithoutSource() {
        val events = parse("|-damage|p2a: Garchomp|55/100")

        assertEquals(
            listOf(ShowdownEvent.Damaged(ROOM, PokemonRef("p2", "a", "Garchomp"), PokemonCondition(55, 100, null, false), source = null)),
            events,
        )
    }

    @Test
    fun ProtocolParser_DamageFromStealthRock_KeepsSource() {
        val events = parse("|-damage|p1a: Landorus-Therian|263/300|[from] Stealth Rock")

        assertEquals("Stealth Rock", (events.single() as ShowdownEvent.Damaged).source)
    }

    @Test
    fun ProtocolParser_DamageToZero_IsFainted() {
        val events = parse("|-damage|p2a: Garchomp|0 fnt")

        assertEquals(true, (events.single() as ShowdownEvent.Damaged).condition.fainted)
    }

    @Test
    fun ProtocolParser_HealLine_BecomesHealed() {
        val events = parse("|-heal|p1a: Landorus-Therian|280/300|[from] item: Leftovers")

        assertEquals(
            listOf(
                ShowdownEvent.Healed(
                    ROOM,
                    PokemonRef("p1", "a", "Landorus-Therian"),
                    PokemonCondition(280, 300, null, false),
                    source = "item: Leftovers",
                ),
            ),
            events,
        )
    }

    @Test
    fun ProtocolParser_FaintLine_BecomesFainted() {
        val events = parse("|faint|p2a: Kingambit")

        assertEquals(listOf(ShowdownEvent.Fainted(ROOM, PokemonRef("p2", "a", "Kingambit"))), events)
    }

    @Test
    fun ProtocolParser_StatusLine_BecomesStatusInflicted() {
        val events = parse("|-status|p1a: Landorus-Therian|tox")

        assertEquals(listOf(ShowdownEvent.StatusInflicted(ROOM, PokemonRef("p1", "a", "Landorus-Therian"), Status.Toxic)), events)
    }

    @Test
    fun ProtocolParser_StatusLineWithUnknownCode_StaysUnparsed() {
        val events = parse("|-status|p1a: Gengar|zzz")

        assertEquals(listOf(ShowdownEvent.Unparsed(ROOM, "-status", listOf("p1a: Gengar", "zzz"), emptyMap())), events)
    }

    @Test
    fun ProtocolParser_CureStatusLine_BecomesStatusCured() {
        val events = parse("|-curestatus|p1a: Gengar|par|[msg]")

        assertEquals(listOf(ShowdownEvent.StatusCured(ROOM, PokemonRef("p1", "a", "Gengar"), Status.Paralysis)), events)
    }

    @Test
    fun ProtocolParser_BoostLine_BecomesPositiveStatChange() {
        val events = parse("|-boost|p1a: Gengar|spa|2")

        assertEquals(listOf(ShowdownEvent.StatChanged(ROOM, PokemonRef("p1", "a", "Gengar"), "spa", 2)), events)
    }

    @Test
    fun ProtocolParser_UnboostLine_BecomesNegativeStatChange() {
        val events = parse("|-unboost|p2a: Garchomp|atk|1")

        assertEquals(listOf(ShowdownEvent.StatChanged(ROOM, PokemonRef("p2", "a", "Garchomp"), "atk", -1)), events)
    }

    @Test
    fun ProtocolParser_WeatherLine_BecomesWeatherChanged() {
        val events = parse("|-weather|Sandstorm")

        assertEquals(listOf(ShowdownEvent.WeatherChanged(ROOM, "Sandstorm", upkeep = false)), events)
    }

    @Test
    fun ProtocolParser_WeatherNone_EndsTheWeather() {
        val events = parse("|-weather|none")

        assertEquals(listOf(ShowdownEvent.WeatherChanged(ROOM, weather = null, upkeep = false)), events)
    }

    @Test
    fun ProtocolParser_WeatherUpkeep_IsMarkedAsUpkeep() {
        val events = parse("|-weather|Sandstorm|[upkeep]")

        assertEquals(listOf(ShowdownEvent.WeatherChanged(ROOM, "Sandstorm", upkeep = true)), events)
    }

    @Test
    fun ProtocolParser_CantLine_BecomesCouldntMove() {
        val events = parse("|cant|p1a: Gengar|par")

        assertEquals(listOf(ShowdownEvent.CouldntMove(ROOM, PokemonRef("p1", "a", "Gengar"), "par", move = null)), events)
    }

    @Test
    fun ProtocolParser_CantLineWithMove_KeepsTheMove() {
        val events = parse("|cant|p1a: Gengar|Disable|Shadow Ball")

        assertEquals("Shadow Ball", (events.single() as ShowdownEvent.CouldntMove).move)
    }

    @Test
    fun ProtocolParser_TerastallizeLine_BecomesTerastallized() {
        val events = parse("|-terastallize|p1a: Landorus-Therian|Ground")

        assertEquals(listOf(ShowdownEvent.Terastallized(ROOM, PokemonRef("p1", "a", "Landorus-Therian"), "Ground")), events)
    }

    @Test
    fun ProtocolParser_MalformedSwitchLine_StaysUnparsed() {
        val events = parse("|switch|p1a: Gengar")

        assertEquals(listOf(ShowdownEvent.Unparsed(ROOM, "switch", listOf("p1a: Gengar"), emptyMap())), events)
    }

    @Test
    fun ProtocolParser_AllySwitchSwapLine_BecomesSwappedToTheNewPosition() {
        val events = parse("|swap|p1a: Pikachu|1|[from] move: Ally Switch")

        assertEquals(listOf(ShowdownEvent.Swapped(ROOM, PokemonRef("p1", "a", "Pikachu"), position = 1)), events)
    }

    @Test
    fun ProtocolParser_DetailsChangeLine_BecomesPermanentFormeChange() {
        val events = parse("|detailschange|p1a: Mimikyu|Mimikyu-Busted, L82, M")

        assertEquals(
            listOf(ShowdownEvent.FormeChanged(ROOM, PokemonRef("p1", "a", "Mimikyu"), "Mimikyu-Busted", permanent = true)),
            events,
        )
    }

    @Test
    fun ProtocolParser_FormeChangeLine_BecomesTemporaryFormeChange() {
        val events = parse("|-formechange|p2b: Aegislash|Aegislash-Blade||[from] ability: Stance Change")

        assertEquals(
            listOf(ShowdownEvent.FormeChanged(ROOM, PokemonRef("p2", "b", "Aegislash"), "Aegislash-Blade", permanent = false)),
            events,
        )
    }

    @Test
    fun ProtocolParser_ReplaceLine_BecomesIllusionEndedWithTheRealPokemon() {
        val events = parse("|replace|p2a: Zoroark|Zoroark-Hisui, L50, F")

        assertEquals(
            listOf(
                ShowdownEvent.IllusionEnded(
                    ROOM,
                    PokemonRef("p2", "a", "Zoroark"),
                    PokemonDetails("Zoroark-Hisui", 50, Gender.Female),
                ),
            ),
            events,
        )
    }

    @Test
    fun ProtocolParser_CommanderActivateLine_BecomesActivatedWithTheOtherPokemon() {
        val events = parse("|-activate|p2a: Tatsugiri|ability: Commander|[of] p2b: Dondozo")

        assertEquals(
            listOf(
                ShowdownEvent.Activated(
                    ROOM,
                    PokemonRef("p2", "a", "Tatsugiri"),
                    "ability: Commander",
                    of = PokemonRef("p2", "b", "Dondozo"),
                ),
            ),
            events,
        )
    }

    @Test
    fun ProtocolParser_ActivateLineWithoutOther_HasNoOther() {
        val events = parse("|-activate|p1a: Amoonguss|move: Protect")

        assertEquals(listOf(ShowdownEvent.Activated(ROOM, PokemonRef("p1", "a", "Amoonguss"), "move: Protect", of = null)), events)
    }

    @Test
    fun ProtocolParser_SwapLineWithoutAPosition_StaysUnparsed() {
        val events = parse("|swap|p1a: Pikachu|left")

        assertEquals(ShowdownEvent.Unparsed::class, events.single()::class)
    }

    @Test
    fun ProtocolParser_MegaLine_BecomesMegaEvolvedWithStone() {
        val events = parse("|-mega|p1a: Charizard|Charizard|Charizardite Y")

        assertEquals(listOf(ShowdownEvent.MegaEvolved(ROOM, PokemonRef("p1", "a", "Charizard"), "Charizardite Y")), events)
    }

    @Test
    fun ProtocolParser_BurstLine_BecomesUltraBurstWithItem() {
        val events = parse("|-burst|p2b: Necrozma|Necrozma|Ultranecrozium Z")

        assertEquals(listOf(ShowdownEvent.UltraBurst(ROOM, PokemonRef("p2", "b", "Necrozma"), "Ultranecrozium Z")), events)
    }

    @Test
    fun ProtocolParser_MegaLineWithoutStone_StaysUnparsed() {
        val events = parse("|-mega|p1a: Charizard|Charizard")

        assertEquals(listOf(ShowdownEvent.Unparsed(ROOM, "-mega", listOf("p1a: Charizard", "Charizard"), emptyMap())), events)
    }

    @Test
    fun ProtocolParser_SwitchOfATerastallizedPokemon_KeepsItsTeraType() {
        val switched = parse("|switch|p2a: Garchomp|Garchomp, L80, M, tera:Steel|100/100").single() as ShowdownEvent.Switched

        assertEquals("Steel", switched.teraType)
        assertEquals(PokemonDetails("Garchomp", 80, Gender.Male), switched.details)
    }

    @Test
    fun ProtocolParser_SwitchWithoutTera_HasNoTeraType() {
        val switched = parse("|switch|p2a: Garchomp|Garchomp, L80, M, shiny|100/100").single() as ShowdownEvent.Switched

        assertNull(switched.teraType)
    }

    @Test
    fun ProtocolParser_TypeChangeLine_BecomesEffectStartedWithTheTypes() {
        val events = parse("|-start|p2a: Greninja|typechange|Water/Dark|[from] ability: Protean")

        assertEquals(
            listOf(ShowdownEvent.EffectStarted(ROOM, PokemonRef("p2", "a", "Greninja"), "typechange", "Water/Dark", of = null)),
            events,
        )
    }

    @Test
    fun ProtocolParser_ReflectTypeLine_HasNoDetailButNamesTheOtherPokemon() {
        val events = parse("|-start|p2a: Starmie|typechange|[from] move: Reflect Type|[of] p1a: Gengar")

        assertEquals(
            listOf(
                ShowdownEvent.EffectStarted(
                    ROOM,
                    PokemonRef("p2", "a", "Starmie"),
                    "typechange",
                    detail = null,
                    of = PokemonRef("p1", "a", "Gengar"),
                ),
            ),
            events,
        )
    }

    @Test
    fun ProtocolParser_StartLineWithBlankDetail_HasNoDetail() {
        val started = parse("|-start|p2a: Starmie|typechange|").single() as ShowdownEvent.EffectStarted

        assertNull(started.detail)
    }

    @Test
    fun ProtocolParser_UnrelatedStartLine_IsTypedWithoutAWarning() {
        val log = LogCapture(ProtocolParser::class.java.name)

        val events = log.use { parse("|-start|p2a: Gengar|Substitute") }

        assertEquals(
            listOf(ShowdownEvent.EffectStarted(ROOM, PokemonRef("p2", "a", "Gengar"), "Substitute", detail = null, of = null)),
            events,
        )
        assertEquals(emptyList<String>(), log.messages)
    }

    @Test
    fun ProtocolParser_StartLineWithoutAnEffect_StaysUnparsed() {
        assertEquals(
            listOf(ShowdownEvent.Unparsed(ROOM, "-start", listOf("p2a: Gengar"), emptyMap())),
            parse("|-start|p2a: Gengar"),
        )
    }

    @Test
    fun ProtocolParser_EndLine_BecomesEffectEnded() {
        val events = parse("|-end|p2a: Stunfisk|typechange|[silent]")

        assertEquals(listOf(ShowdownEvent.EffectEnded(ROOM, PokemonRef("p2", "a", "Stunfisk"), "typechange")), events)
    }

    @Test
    fun ProtocolParser_EndLineWithoutAnEffect_StaysUnparsed() {
        assertEquals(ShowdownEvent.Unparsed::class, parse("|-end|p2a: Stunfisk").single()::class)
    }

    @Test
    fun ProtocolParser_TransformLine_BecomesTransformed() {
        val events = parse("|-transform|p2a: Ditto|p1a: Gengar|[from] ability: Imposter")

        assertEquals(
            listOf(ShowdownEvent.Transformed(ROOM, PokemonRef("p2", "a", "Ditto"), into = PokemonRef("p1", "a", "Gengar"))),
            events,
        )
    }

    @Test
    fun ProtocolParser_TransformLineWithoutTarget_StaysUnparsed() {
        assertEquals(ShowdownEvent.Unparsed::class, parse("|-transform|p2a: Ditto").single()::class)
    }

    private fun parse(line: String): List<ShowdownEvent> = ProtocolParser.parse(">$ROOM\n$line")

    private companion object {
        const val ROOM = "battle-gen9randombattle-1"
    }
}
