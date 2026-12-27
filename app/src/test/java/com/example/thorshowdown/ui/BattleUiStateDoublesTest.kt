package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleField
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.types.BundledData
import com.example.thorshowdown.data.types.Effectiveness.Multiplier
import com.example.thorshowdown.data.types.Effectiveness.NoEffect
import com.example.thorshowdown.showdown.ActivePokemon
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.Gender
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.MoveSlot
import com.example.thorshowdown.showdown.MoveTarget
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ServerText
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.Side
import com.example.thorshowdown.showdown.SidePokemon
import com.example.thorshowdown.showdown.TargetLoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The per-slot menu in doubles (#28): one slot per active Pokémon, targets named from the field. */
class BattleUiStateDoublesTest {
    @Test
    fun BattleUiState_DoublesMoveRequest_HasOneChooseSlotPerActivePokemon() {
        val state = BattleUiState.from(session(moveRequest()))

        assertEquals(BattlePhase.Choose, state.phase)
        assertEquals(listOf(1, 2), state.slots.map { it.position })
        assertEquals(listOf(GHOLDENGO, AMOONGUSS), state.slots.map { it.species })
        assertEquals(listOf(SlotMode.Choose, SlotMode.Choose), state.slots.map { it.mode })
        assertEquals(listOf(MAKE_IT_RAIN, SHADOW_BALL), state.slots[0].moves.map { it.name })
    }

    @Test
    fun BattleUiState_SingleTargetMoveInDoubles_TargetsBothFoesThenTheAlly() {
        val state = BattleUiState.from(session(moveRequest()))

        val shadowBall = state.slots[0].moves[1]

        assertEquals(
            listOf(
                TargetOption(TargetLoc.foe(1), GARCHOMP, TargetSide.Foe, column = 2, enabled = true),
                TargetOption(TargetLoc.foe(2), INCINEROAR, TargetSide.Foe, column = 1, enabled = true),
                TargetOption(TargetLoc.ally(2), AMOONGUSS, TargetSide.Ally, column = 2, enabled = true),
            ),
            shadowBall.targets,
        )
    }

    @Test
    fun BattleUiState_SpreadMoveInDoubles_HasNoTargetToPick() {
        val state = BattleUiState.from(session(moveRequest()))

        val makeItRain = state.slots[0].moves[0]

        assertEquals(emptyList<TargetOption>(), makeItRain.targets)
    }

    @Test
    fun BattleUiState_FaintedFoe_IsADisabledTarget() {
        val field = field().handle(ShowdownEvent.Fainted(ROOM, PokemonRef(FOE, "b", INCINEROAR)))

        val state = BattleUiState.from(session(moveRequest()).copy(field = field))

        val incineroar =
            state.slots[0]
                .moves[1]
                .targets
                .single { it.target == TargetLoc.foe(2) }
        assertFalse(incineroar.enabled)
    }

    @Test
    fun BattleUiState_FoePositionNobodyHasEntered_IsADisabledTargetWithoutAName() {
        val state = BattleUiState.from(session(moveRequest()).copy(field = BattleField()))

        val foe =
            state.slots[0]
                .moves[1]
                .targets
                .first()
        assertEquals(TargetOption(TargetLoc.foe(1), species = null, TargetSide.Foe, column = 2, enabled = false), foe)
    }

    @Test
    fun BattleUiState_SinglesMove_HasNoTargetToPick() {
        val request = moveRequest().copy(active = listOf(gholdengo()), side = side(activeCount = 1))

        val state = BattleUiState.from(session(request))

        assertTrue(
            state.slots
                .single()
                .moves
                .all { it.targets.isEmpty() },
        )
    }

    @Test
    fun BattleUiState_FaintedActiveInMoveRequest_ThatSlotPasses() {
        val request = moveRequest().copy(side = side(faintedSlot = 2))

        val state = BattleUiState.from(session(request))

        assertEquals(listOf(SlotMode.Choose, SlotMode.Pass), state.slots.map { it.mode })
    }

    @Test
    fun BattleUiState_DoublesForceSwitchForOneSlot_MustSwitchThereAndPassesTheOther() {
        val request = BattleRequest(forceSwitch = listOf(false, true), side = side(faintedSlot = 2), rqid = RQID)

        val state = BattleUiState.from(session(request))

        assertEquals(BattlePhase.MustSwitch, state.phase)
        assertEquals(listOf(SlotMode.Pass, SlotMode.Switch), state.slots.map { it.mode })
        assertEquals(listOf(GHOLDENGO, AMOONGUSS), state.slots.map { it.species })
    }

    @Test
    fun BattleUiState_OneSlotTrapped_OnlyThePartnerCanSwitch() {
        val request = moveRequest().copy(active = listOf(gholdengo(trapped = true), amoonguss()))

        val state = BattleUiState.from(session(request))

        assertEquals(listOf(false, true), state.slots.map { it.canSwitch })
        assertEquals(listOf(false, false, true, true), state.party.map { it.canSwitchIn })
    }

    @Test
    fun BattleUiState_TeraAllowedForBothSlots_EachSlotShowsItsTeraType() {
        val state = BattleUiState.from(session(moveRequest()))

        assertEquals(listOf(STEEL, WATER), state.slots.map { slot -> slot.gimmicks.single().teraType })
    }

    @Test
    fun BattleUiState_ChoiceSentInDoubles_MovesAreDisabled() {
        val state = BattleUiState.from(session(moveRequest()).copy(waitingForOpponent = true))

        assertEquals(BattlePhase.Waiting, state.phase)
        assertTrue(state.slots.flatMap { it.moves }.none { it.enabled })
    }

    @Test
    fun BattleUiState_OurPokemonCommanding_ThatSlotPassesAndIsMarked() {
        val request = moveRequest().copy(side = side(commandingSlot = 2))

        val state = BattleUiState.from(session(request))

        assertEquals(listOf(SlotMode.Choose, SlotMode.Pass), state.slots.map { it.mode })
        assertEquals(listOf(false, true), state.slots.map { it.commanding })
        assertEquals(emptyList<GimmickOption>(), state.slots[1].gimmicks)
        assertFalse(state.slots[1].canSwitch)
    }

    @Test
    fun BattleUiState_FoeCommanding_IsAnEnabledTargetMarkedCommanding() {
        val field =
            field().handle(
                ShowdownEvent.Activated(ROOM, PokemonRef(FOE, "b", INCINEROAR), COMMANDER, PokemonRef(FOE, "a", GARCHOMP)),
            )

        val state = BattleUiState.from(session(moveRequest()).copy(field = field))

        val target =
            state.slots[0]
                .moves[1]
                .targets
                .single { it.target == TargetLoc.foe(2) }
        assertTrue(target.enabled)
        assertTrue(target.commanding)
    }

    @Test
    fun BattleUiState_AllyCommanding_IsAnEnabledTargetMarkedCommanding() {
        val request = moveRequest().copy(side = side(commandingSlot = 2))

        val state = BattleUiState.from(session(request))

        val target =
            state.slots[0]
                .moves[1]
                .targets
                .single { it.target == TargetLoc.ally(2) }
        assertTrue(target.enabled)
        assertTrue(target.commanding)
    }

    @Test
    fun BattleUiState_DoublesMoves_ShowBothFoesLeftToRight() {
        val makeItRain = labelled().slots[0].moves[0]

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(-1)), FoeEffectiveness(column = 2, Multiplier(0))), makeItRain.foes)
    }

    @Test
    fun BattleUiState_DoublesTargets_ShowTheEffectivenessOnEachIncludingTheAlly() {
        val shadowBall = labelled().slots[0].moves[1]

        assertEquals(
            mapOf(TargetLoc.foe(1) to Multiplier(0), TargetLoc.foe(2) to Multiplier(-1), TargetLoc.ally(2) to Multiplier(0)),
            shadowBall.targets.associate { it.target to it.effectiveness },
        )
    }

    @Test
    fun BattleUiState_FaintedFoe_HasNoLabel() {
        val shadowBall = labelled(field().handle(ShowdownEvent.Fainted(ROOM, PokemonRef(FOE, "b", INCINEROAR)))).slots[0].moves[1]

        assertEquals(listOf(FoeEffectiveness(column = 2, Multiplier(0))), shadowBall.foes)
        assertNull(shadowBall.targets.single { it.target == TargetLoc.foe(2) }.effectiveness)
    }

    @Test
    fun BattleUiState_EmptyFoePosition_HasNoLabel() {
        val shadowBall = labelled(BattleField().handle(switched(FOE, "a", GARCHOMP))).slots[0].moves[1]

        assertEquals(listOf(FoeEffectiveness(column = 2, Multiplier(0))), shadowBall.foes)
    }

    @Test
    fun BattleUiState_CommandingFoe_HasNoLabel() {
        val field =
            field().handle(ShowdownEvent.Activated(ROOM, PokemonRef(FOE, "b", INCINEROAR), COMMANDER, PokemonRef(FOE, "a", GARCHOMP)))

        val shadowBall = labelled(field).slots[0].moves[1]

        assertEquals(listOf(FoeEffectiveness(column = 2, Multiplier(0))), shadowBall.foes)
        assertNull(shadowBall.targets.single { it.target == TargetLoc.foe(2) }.effectiveness)
    }

    @Test
    fun BattleUiState_CommandingOrFaintedAlly_HasNoLabel() {
        listOf(side(commandingSlot = 2), side(faintedSlot = 2)).forEach { side ->
            val shadowBall = labelled(side = side).slots[0].moves[1]

            assertNull(shadowBall.targets.single { it.target == TargetLoc.ally(2) }.effectiveness)
        }
    }

    @Test
    fun BattleUiState_PollenPuff_IsLabelledOnFoesButNotOnTheAllyItHeals() {
        val pollenPuff = labelled(secondMove = "pollenpuff").slots[1].moves.single()

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(0)), FoeEffectiveness(column = 2, Multiplier(0))), pollenPuff.foes)
        assertNull(pollenPuff.targets.single { it.target == TargetLoc.ally(1) }.effectiveness)
    }

    @Test
    fun BattleUiState_DisguisedAllyZoroark_IsJudgedByItsRealSpecies() {
        val pokemon = side().pokemon.toMutableList()
        pokemon[1] = pokemon[1].copy(details = "Zoroark, L$LEVEL", ability = "illusion")

        val shadowBall = labelled(side = side().copy(pokemon = pokemon)).slots[0].moves[1]

        assertEquals(Multiplier(-1), shadowBall.targets.single { it.target == TargetLoc.ally(2) }.effectiveness)
    }

    @Test
    fun BattleUiState_DisguisedAllyWhoseTypesWereChanged_IsJudgedByTheChange() {
        val pokemon = side().pokemon.toMutableList()
        pokemon[1] = pokemon[1].copy(details = "Zoroark, L$LEVEL", ability = "illusion")
        val soaked = field().handle(ShowdownEvent.EffectStarted(ROOM, PokemonRef(US, "b", AMOONGUSS), "typechange", "Normal", of = null))

        val shadowBall = labelled(soaked, side().copy(pokemon = pokemon)).slots[0].moves[1]

        assertEquals(NoEffect, shadowBall.targets.single { it.target == TargetLoc.ally(2) }.effectiveness)
    }

    @Test
    fun BattleUiState_MoveAimedAtOurOwnSide_ShowsNoFoes() {
        val request =
            moveRequest().copy(
                active =
                    listOf(
                        ActivePokemon(listOf(MoveSlot(SHADOW_BALL, "shadowball", target = MoveTarget.AdjacentAlly))),
                        ActivePokemon(listOf(MoveSlot(SHADOW_BALL, "shadowball"))),
                    ),
            )

        val slots = BattleUiState.from(session(request).copy(generation = 9), BundledData.moves, typeData = BundledData.types).slots

        assertEquals(emptyList<FoeEffectiveness>(), slots[0].moves.single().foes)
        // A locked move arrives without a target.
        assertEquals(
            2,
            slots[1]
                .moves
                .single()
                .foes.size,
        )
    }

    private fun labelled(
        field: BattleField = field(),
        side: Side = side(),
        secondMove: String = "spore",
    ): BattleUiState {
        val second = ActivePokemon(listOf(MoveSlot(secondMove, secondMove, target = MoveTarget.Normal)))
        val request = moveRequest().copy(active = listOf(gholdengo(), second), side = side)
        return BattleUiState.from(
            session(request).copy(field = field, generation = 9),
            BundledData.moves,
            typeData = BundledData.types,
        )
    }

    @Test
    fun BattleUiState_OversizedNames_AreCutButEveryChoiceKeepsItsNumbers() {
        val state = BattleUiState.from(oversized("A" + "\n".repeat(THOUSANDS) + "B".repeat(THOUSANDS)))

        val cut = "A " + "B".repeat(MAX_NAME_LENGTH - 3) + "…"
        val slot = state.slots[0]
        assertEquals(cut, slot.species)
        assertEquals(cut, slot.gimmicks.single().teraType)
        assertEquals(listOf(1 to cut, 2 to cut), slot.moves.map { it.slot to it.name })
        val targets = slot.moves[0].targets
        assertEquals(listOf(cut, cut, cut), targets.map { it.species })
        assertEquals(listOf(TargetLoc.foe(1), TargetLoc.foe(2), TargetLoc.ally(2)), targets.map { it.target })
    }

    @Test
    fun BattleUiState_MoreMovesThanTheServerAllows_KeepsTheFirstOnesAndTheirNumbers() {
        val active = gholdengo().copy(moves = List(THOUSANDS) { MoveSlot("Move ${it + 1}", "move$it", target = MoveTarget.Normal) })

        val state = BattleUiState.from(session(moveRequest().copy(active = listOf(active, active))))

        val expected = (1..MAX_MOVES).map { it to "Move $it" }
        state.slots.forEach { slot -> assertEquals(expected, slot.moves.map { it.slot to it.name }) }
    }

    @Test
    fun BattleUiState_MorePositionsThanAnyBattleHas_OffersNoSlots() {
        fun slots(request: BattleRequest) = BattleUiState.from(session(request)).slots.size

        assertEquals(MAX_POSITIONS, slots(moveRequest().copy(active = List(MAX_POSITIONS) { gholdengo() })))
        assertEquals(0, slots(moveRequest().copy(active = List(MAX_POSITIONS + 1) { gholdengo() })))
        assertEquals(0, slots(moveRequest().copy(active = emptyList(), forceSwitch = List(THOUSANDS) { true })))
    }

    @Test
    fun BattleUiState_EveryRealMoveName_IsShownWhole() {
        val names = BundledData.moves.values.map { it.name }

        assertEquals(names, names.map(ServerText::limitedName))
    }

    /** A doubles request, and a field, where every name is [name]. */
    private fun oversized(name: String): BattleSession {
        val request = moveRequest()
        val moves = List(2) { MoveSlot(name, "unknown", target = MoveTarget.Normal) }
        return session(
            request.copy(
                active = request.active.map { it.copy(moves = moves, canTerastallize = name) },
                side = side().let { side -> side.copy(pokemon = side.pokemon.map { it.copy(details = "$name, L$LEVEL") }) },
            ),
        ).copy(field = BattleField().handle(switched(FOE, "a", name)).handle(switched(FOE, "b", name)))
    }

    private fun session(request: BattleRequest) = BattleSession(ROOM, title = TITLE, request = request, turn = 1, field = field())

    private fun field() =
        BattleField()
            .handle(switched(US, "a", GHOLDENGO))
            .handle(switched(US, "b", AMOONGUSS))
            .handle(switched(FOE, "a", GARCHOMP))
            .handle(switched(FOE, "b", INCINEROAR))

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

    private fun moveRequest() = BattleRequest(active = listOf(gholdengo(), amoonguss()), side = side(), rqid = RQID)

    private fun gholdengo(trapped: Boolean = false) =
        ActivePokemon(
            moves =
                listOf(
                    MoveSlot(MAKE_IT_RAIN, "makeitrain", pp = 8, maxPp = 8, target = MoveTarget.AllAdjacentFoes),
                    MoveSlot(SHADOW_BALL, "shadowball", pp = 24, maxPp = 24, target = MoveTarget.Normal),
                ),
            trapped = trapped,
            canTerastallize = STEEL,
        )

    private fun amoonguss() =
        ActivePokemon(
            moves = listOf(MoveSlot(SPORE, "spore", pp = 16, maxPp = 16, target = MoveTarget.Normal)),
            canTerastallize = WATER,
        )

    /**
     * Our four: the first [activeCount] are on the field; [faintedSlot] (1-based), if any, has fainted;
     * [commandingSlot], if any, is a Tatsugiri inside its ally.
     */
    private fun side(
        activeCount: Int = 2,
        faintedSlot: Int? = null,
        commandingSlot: Int? = null,
    ) = Side(
        name = PLAYER,
        id = US,
        pokemon =
            listOf(GHOLDENGO, AMOONGUSS, RILLABOOM, URSHIFU).mapIndexed { index, species ->
                val condition = if (index + 1 == faintedSlot) FAINTED else FULL_HP
                SidePokemon(
                    "$US: $species",
                    "$species, L$LEVEL",
                    condition,
                    active = index < activeCount,
                    commanding =
                        index + 1 == commandingSlot,
                )
            },
    )

    private companion object {
        const val ROOM = "battle-gen9vgc2026regi-1"
        const val TITLE = "Alice vs. Bob"
        const val PLAYER = "Alice"
        const val US = "p1"
        const val FOE = "p2"
        const val RQID = 4
        const val LEVEL = 50
        const val THOUSANDS = 5_000
        const val MAX_NAME_LENGTH = 64

        /** The server's own maximums: its "Max Move Count" rule, and triples. */
        const val MAX_MOVES = 24
        const val MAX_POSITIONS = 3
        const val FULL_HP = "100/100"
        const val FAINTED = "0 fnt"
        const val GHOLDENGO = "Gholdengo"
        const val AMOONGUSS = "Amoonguss"
        const val RILLABOOM = "Rillaboom"
        const val URSHIFU = "Urshifu"
        const val GARCHOMP = "Garchomp"
        const val INCINEROAR = "Incineroar"
        const val MAKE_IT_RAIN = "Make It Rain"
        const val SHADOW_BALL = "Shadow Ball"
        const val SPORE = "Spore"
        const val STEEL = "Steel"
        const val WATER = "Water"
        const val COMMANDER = "ability: Commander"
    }
}
