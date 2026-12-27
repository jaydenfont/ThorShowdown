package com.example.thorshowdown.data.types

import com.example.thorshowdown.data.BattleField
import com.example.thorshowdown.data.types.Effectiveness.Multiplier
import com.example.thorshowdown.data.types.Effectiveness.NoEffect
import com.example.thorshowdown.data.types.Effectiveness.OneHitKnockout
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ShowdownEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Runs against the bundled data, so expected values come from the games' type charts. */
class EffectivenessCalculatorTest {
    // Basic matchups

    @Test
    fun EffectivenessCalculator_BasicMatchups_MultiplyOverTheTargetsTypes() {
        assertEquals(Multiplier(2), of("icebeam", "Garchomp"))
        assertEquals(Multiplier(1), of("shadowball", "Dragapult"))
        assertEquals(Multiplier(-1), of("sludgewave", "Dragapult"))
        assertEquals(NoEffect, of("focusblast", "Dragapult"))
        assertEquals(Multiplier(0), of("earthquake", "Dragapult"))
        assertEquals(Multiplier(-2), of("energyball", "Charizard"))
    }

    @Test
    fun EffectivenessCalculator_AddedType_CountsAsAThirdType() {
        assertEquals(Multiplier(3), of("icebeam", FieldTyping(BaseTyping.OfSpecies("Garchomp"), added = "Grass")))
    }

    @Test
    fun EffectivenessCalculator_DefendingTypeOutsideTheChart_CountsAsNeutral() {
        assertEquals(Multiplier(1), of("icebeam", FieldTyping(BaseTyping.Named(listOf("???", "Grass")))))
    }

    @Test
    fun EffectivenessCalculator_TeraTarget_HasOnlyItsTeraType() {
        assertEquals(Multiplier(-1), of("icebeam", FieldTyping(BaseTyping.OfSpecies("Garchomp"), tera = "Steel")))
    }

    @Test
    fun EffectivenessCalculator_StellarTarget_KeepsItsBaseTypes() {
        assertEquals(Multiplier(2), of("icebeam", FieldTyping(BaseTyping.OfSpecies("Garchomp"), tera = "Stellar")))
    }

    // What the battle lines change

    @Test
    fun EffectivenessCalculator_OpponentTerastallizes_UsesTheTeraType() {
        val field = foe("Garchomp").handle(ShowdownEvent.Terastallized(ROOM, FOE_A, "Steel"))

        assertEquals(Multiplier(-1), of("icebeam", field.foeTyping()))
    }

    @Test
    fun EffectivenessCalculator_OpponentMegaEvolves_UsesTheNewFormesTypes() {
        val field = foe("Charizard").handle(ShowdownEvent.FormeChanged(ROOM, FOE_A, "Charizard-Mega-X", permanent = true))

        assertEquals(Multiplier(0), of("dragonclaw", foe("Charizard").foeTyping()))
        assertEquals(Multiplier(1), of("dragonclaw", field.foeTyping()))
    }

    @Test
    fun EffectivenessCalculator_OpponentsTypeChanges_UsesTheNewTypes() {
        val field = foe("Garchomp").handle(ShowdownEvent.EffectStarted(ROOM, FOE_A, "typechange", "Water", of = null))

        assertEquals(Multiplier(-1), of("icebeam", field.foeTyping()))
    }

    @Test
    fun EffectivenessCalculator_OpponentGetsAnAddedType_CountsIt() {
        val field = foe("Garchomp").handle(ShowdownEvent.EffectStarted(ROOM, FOE_A, "typeadd", "Grass", of = null))

        assertEquals(Multiplier(3), of("icebeam", field.foeTyping()))
    }

    @Test
    fun EffectivenessCalculator_OpponentTransforms_UsesTheCopiedTypes() {
        val ours = PokemonRef("p1", "a", "Gengar")
        val field = foe("Ditto").handle(switched(ours, "Gengar")).handle(ShowdownEvent.Transformed(ROOM, FOE_A, into = ours))

        assertEquals(NoEffect, of("bodyslam", field.foeTyping()))
    }

    @Test
    fun EffectivenessCalculator_UnrevealedIllusion_IsJudgedByTheDisguise() {
        val disguised = foe("Garchomp")
        val revealed = disguised.handle(ShowdownEvent.IllusionEnded(ROOM, FOE_A, PokemonDetails.parse("Zoroark, L80, M")))

        assertEquals(Multiplier(0), of("focusblast", disguised.foeTyping()))
        assertEquals(Multiplier(1), of("focusblast", revealed.foeTyping()))
    }

    // Generations

    @Test
    fun EffectivenessCalculator_OlderGenerations_UseTheirOwnCharts() {
        assertEquals(NoEffect, of("lick", "Alakazam", generation = 1))
        assertEquals(Multiplier(1), of("lick", "Alakazam", generation = 2))
        assertEquals(Multiplier(-1), of("darkpulse", "Registeel", generation = 5))
        assertEquals(Multiplier(0), of("darkpulse", "Registeel", generation = 9))
    }

    @Test
    fun EffectivenessCalculator_OlderGenerations_UseTheirOwnSpeciesTypes() {
        assertEquals(Multiplier(0), of("dragonclaw", "Clefable", generation = 5))
        assertEquals(NoEffect, of("dragonclaw", "Clefable", generation = 9))
    }

    @Test
    fun EffectivenessCalculator_OlderGenerations_UseTheirOwnMoveTypes() {
        assertEquals(NoEffect, of("bite", "Gengar", generation = 1))
        assertEquals(Multiplier(1), of("bite", "Gengar", generation = 9))
    }

    // Moves that decide their own type

    @Test
    fun EffectivenessCalculator_TeraBlast_IsNormalUntilTheUserTerastallizes() {
        assertEquals(NoEffect, of("terablast", "Gengar"))
        assertEquals(Multiplier(1), of("terablast", "Gengar", user("Garchomp", tera = "Ground")))
        assertEquals(Multiplier(1), of("terablast", "Gengar", user("Garchomp", gimmick = tera("Ground"))))
    }

    @Test
    fun EffectivenessCalculator_StellarAttack_IsSuperEffectiveOnlyOnTerastallizedTargets() {
        val stellar = user("Garchomp", tera = "Stellar")

        assertEquals(Multiplier(0), of("terablast", "Gengar", stellar))
        assertEquals(Multiplier(1), of("terablast", FieldTyping(BaseTyping.OfSpecies("Gengar"), tera = "Ghost"), stellar))
        assertEquals(Multiplier(1), of("terablast", FieldTyping(BaseTyping.OfSpecies("Gengar"), tera = "Stellar"), stellar))
    }

    @Test
    fun EffectivenessCalculator_TeraStarstorm_IsStellarForTerapagossStellarForm() {
        assertEquals(Multiplier(0), of("terastarstorm", "Gengar", user("Terapagos-Stellar", tera = "Stellar")))
        assertEquals(Multiplier(0), of("terastarstorm", "Gengar", user("Terapagos-Terastal", gimmick = tera("Stellar"))))
        assertEquals(NoEffect, of("terastarstorm", "Gengar", user("Terapagos-Terastal")))
        assertEquals(NoEffect, of("terastarstorm", "Gengar", user("Garchomp", gimmick = tera("Stellar"))))
    }

    @Test
    fun EffectivenessCalculator_IvyCudgel_FollowsOgerponsMask() {
        val superEffectiveOn =
            mapOf(
                "Ogerpon" to "Squirtle",
                "Ogerpon-Wellspring" to "Vulpix",
                "Ogerpon-Hearthflame" to "Tangela",
                "Ogerpon-Cornerstone" to "Vulpix",
            )

        superEffectiveOn.forEach { (mask, target) ->
            assertEquals(mask, Multiplier(1), of("ivycudgel", target, user(mask)))
            val terastallized = if (mask == "Ogerpon") "Ogerpon-Teal-Tera" else "$mask-Tera"
            assertEquals(terastallized, Multiplier(1), of("ivycudgel", target, user(terastallized)))
        }
        assertEquals(Multiplier(-1), of("ivycudgel", "Squirtle", user("Ogerpon-Wellspring")))
        assertNull(of("ivycudgel", "Squirtle", user("Smeargle")))
    }

    @Test
    fun EffectivenessCalculator_RagingBull_FollowsTheTaurosBreed() {
        assertEquals(NoEffect, of("ragingbull", "Gengar", user("Tauros-Paldea-Combat")))
        assertEquals(Multiplier(1), of("ragingbull", "Tangela", user("Tauros-Paldea-Blaze")))
        assertEquals(Multiplier(1), of("ragingbull", "Vulpix", user("Tauros-Paldea-Aqua")))
        assertNull(of("ragingbull", "Vulpix", user("Tauros")))
    }

    @Test
    fun EffectivenessCalculator_AuraWheel_FollowsMorpekosMood() {
        assertEquals(Multiplier(1), of("aurawheel", "Squirtle", user("Morpeko")))
        assertEquals(Multiplier(0), of("aurawheel", "Squirtle", user("Morpeko-Hangry")))
        assertNull(of("aurawheel", "Squirtle", user("Smeargle")))
    }

    @Test
    fun EffectivenessCalculator_RevelationDance_TakesTheUsersFirstType() {
        assertEquals(Multiplier(1), of("revelationdance", "Tangela", user("Oricorio")))
        assertEquals(Multiplier(1), of("revelationdance", "Squirtle", user("Oricorio", tera = "Electric")))
        assertEquals(Multiplier(1), of("revelationdance", "Tangela", user("Oricorio", tera = "Stellar")))
        assertEquals(Multiplier(1), of("revelationdance", "Tangela", user(typing = named("???", "Flying"))))
        assertNull(of("revelationdance", "Tangela", user(typing = named("???"))))
    }

    @Test
    fun EffectivenessCalculator_HiddenPower_TakesItsTypeFromTheRequestsName() {
        val fire = move("hiddenpower", name = "Hidden Power Fire 60")

        assertEquals(Multiplier(1), calculator(generation = 7).of(fire, user(), species("Tangela")))
        assertNull(calculator(generation = 7).of(move("hiddenpower", name = "Hidden Power"), user(), species("Tangela")))
        assertNull(calculator(generation = 7).of(move("hiddenpower", name = "Hidden Power 60"), user(), species("Tangela")))
    }

    @Test
    fun EffectivenessCalculator_OtherTypeVaryingMoves_HaveNoLabel() {
        listOf("weatherball", "terrainpulse", "judgment", "multiattack", "technoblast", "naturalgift").forEach { id ->
            assertNull(id, of(id, "Garchomp"))
        }
    }

    // Our own abilities

    @Test
    fun EffectivenessCalculator_AbilitiesThatRetypeNormalMoves_ChangeThem() {
        assertEquals(Multiplier(1), of("bodyslam", "Tangela", user(ability = "aerilate")))
        assertEquals(Multiplier(1), of("bodyslam", "Dratini", user(ability = "pixilate")))
        assertEquals(Multiplier(1), of("bodyslam", "Tangela", user(ability = "refrigerate")))
        assertEquals(Multiplier(1), of("bodyslam", "Squirtle", user(ability = "galvanize")))
        assertEquals(Multiplier(1), of("bodyslam", "Dratini", user(ability = "dragonize")))
        assertEquals(Multiplier(-1), of("energyball", "Dratini", user(ability = "pixilate")))
    }

    @Test
    fun EffectivenessCalculator_Normalize_MakesEveryMoveNormal() {
        val normalize = user(ability = "normalize")

        assertEquals(NoEffect, of("shadowball", "Gengar", normalize))
        val fire = move("hiddenpower", name = "Hidden Power Fire 60")
        assertEquals(Multiplier(1), calculator(generation = 7).of(fire, normalize, species("Tangela")))
    }

    @Test
    fun EffectivenessCalculator_LiquidVoice_MakesSoundMovesWater() {
        val liquidVoice = user(ability = "liquidvoice")

        assertEquals(Multiplier(1), of("hypervoice", "Vulpix", liquidVoice))
        assertEquals(Multiplier(0), of("bodyslam", "Vulpix", liquidVoice))
    }

    @Test
    fun EffectivenessCalculator_MovesWithTheirOwnRule_AreNotRetypedByAbilities() {
        val normalTera = user("Garchomp", ability = "pixilate", tera = "Normal")

        assertEquals(NoEffect, of("terablast", "Gengar", normalTera))
        assertEquals(Multiplier(-1), of("terablast", "Gengar", user("Garchomp", ability = "pixilate")))
        assertEquals(NoEffect, of("terablast", "Pidgey", user("Garchomp", ability = "normalize", tera = "Ground")))
        assertEquals(NoEffect, of("revelationdance", "Gengar", user(typing = named("Normal"), ability = "pixilate")))
        assertEquals(Multiplier(1), of("revelationdance", "Squirtle", user(typing = named("Electric"), ability = "normalize")))
        assertNull(of("weatherball", "Gengar", user(ability = "normalize")))
    }

    @Test
    fun EffectivenessCalculator_ScrappyAndMindsEye_HitGhostsWithNormalAndFighting() {
        listOf("scrappy", "mindseye").forEach { ability ->
            assertEquals(ability, Multiplier(0), of("bodyslam", "Gengar", user(ability = ability)))
            assertEquals(
                ability,
                Multiplier(1),
                of("focusblast", FieldTyping(BaseTyping.Named(listOf("Ghost", "Dark"))), user(ability = ability)),
            )
            assertEquals(ability, NoEffect, of("earthquake", "Charizard", user(ability = ability)))
        }
    }

    // Moves with their own effectiveness rules

    @Test
    fun EffectivenessCalculator_NihilLight_HitsFairyTypes() {
        assertEquals(Multiplier(0), of("nihillight", "Clefable"))
        assertEquals(Multiplier(-1), of("nihillight", "Tinkaton"))
    }

    @Test
    fun EffectivenessCalculator_FreezeDry_IsSuperEffectiveOnWater() {
        assertEquals(Multiplier(1), of("freezedry", "Squirtle"))
        assertEquals(Multiplier(2), of("freezedry", "Gyarados"))
    }

    @Test
    fun EffectivenessCalculator_FlyingPress_AlsoCountsFlying() {
        assertEquals(Multiplier(2), of("flyingpress", "Shiftry"))
        assertEquals(NoEffect, of("flyingpress", "Gengar"))
    }

    @Test
    fun EffectivenessCalculator_ThousandArrows_HitsFlyingTypesNeutrally() {
        assertEquals(Multiplier(0), of("thousandarrows", "Charizard"))
        assertEquals(Multiplier(1), of("thousandarrows", "Vulpix"))
    }

    @Test
    fun EffectivenessCalculator_ThousandArrowsMadeNormal_IsJudgedLikeAnyNormalMove() {
        assertEquals(Multiplier(-1), of("thousandarrows", "Skarmory", user(ability = "normalize")))
    }

    @Test
    fun EffectivenessCalculator_FixedDamageMoves_OnlyEverSayNoEffect() {
        assertEquals(NoEffect, of("nightshade", "Snorlax"))
        assertNull(of("nightshade", "Alakazam"))
        assertNull(of("nightshade", "Snorlax", generation = 1))
    }

    // One-hit KO moves

    @Test
    fun EffectivenessCalculator_OneHitKoMoveThatTheTypesAllow_IsAOneHitKnockout() {
        assertEquals(OneHitKnockout, of("fissure", "Garchomp"))
        assertEquals(OneHitKnockout, of("guillotine", "Kingambit"))
        assertEquals(OneHitKnockout, of("sheercold", "Garchomp"))
        assertEquals(OneHitKnockout, of("horndrill", "Snorlax", generation = 1))
        assertEquals(OneHitKnockout, of("sheercold", "Regice", generation = 6))
        assertEquals(OneHitKnockout, of("guillotine", "Gengar", user(ability = "scrappy")))
    }

    @Test
    fun EffectivenessCalculator_OneHitKoMoveThatTheTypesStop_HasNoEffect() {
        assertEquals(NoEffect, of("fissure", "Charizard"))
        assertEquals(NoEffect, of("guillotine", "Gengar", generation = 1))
        assertEquals(NoEffect, of("guillotine", "Gengar", generation = 9))
        assertEquals(NoEffect, of("sheercold", "Regice", generation = 7))
        assertEquals(NoEffect, of("sheercold", "Regice", generation = 9))
        assertEquals(NoEffect, of("sheercold", "Regice", user(ability = "normalize")))
    }

    // When the app can't tell

    @Test
    fun EffectivenessCalculator_UnknownBattleOrTarget_HasNoLabel() {
        listOf("icebeam", "fissure").forEach { id ->
            assertNull(id, of(id, "Garchomp", generation = null))
            assertNull(id, of(id, "Garchomp", generation = 10))
            assertNull(id, calculator(inverse = true).of(move(id), user(), species("Garchomp")))
            assertNull(id, of(id, "Notamon"))
            assertNull(id, of(id, FieldTyping(BaseTyping.Unknown)))
        }
    }

    @Test
    fun EffectivenessCalculator_MovesTheLabelDoesNotCover_HaveNone() {
        listOf("nastyplot", "struggle", "bide", "futuresight", "doomdesire", "synchronoise").forEach { id ->
            assertNull(id, of(id, "Gengar"))
        }
    }

    @Test
    fun EffectivenessCalculator_BeatUp_HasALabelFromGenerationFive() {
        assertNull(of("beatup", "Gengar", generation = 4))
        assertEquals(Multiplier(1), of("beatup", "Gengar", generation = 5))
    }

    @Test
    fun EffectivenessCalculator_AttackingTypeOutsideTheChart_HasNoLabel() {
        assertNull(of("moonblast", "Garchomp", generation = 5))
    }

    @Test
    fun EffectivenessCalculator_NewFormePicked_SilencesMovesItsAbilityCouldChange() {
        listOf(Gimmick.MegaEvolve, Gimmick.UltraBurst).forEach { gimmick ->
            val user = user("Garchomp", gimmick = GimmickOption(gimmick))

            assertNull(of("bodyslam", "Garchomp", user))
            assertNull(of("guillotine", "Garchomp", user))
            assertNull(of("horndrill", "Garchomp", user))
            assertNull(of("focusblast", "Gengar", user))
            assertEquals(Multiplier(1), of("focusblast", "Snorlax", user))
            assertEquals(Multiplier(2), of("icebeam", "Garchomp", user))
        }
    }

    @Test
    fun EffectivenessCalculator_NewFormePicked_IgnoresTheAbilityItReplaces() {
        val abilities =
            listOf(
                "aerilate",
                "pixilate",
                "refrigerate",
                "galvanize",
                "dragonize",
                "normalize",
                "liquidvoice",
                "scrappy",
                "mindseye",
            )
        val moves =
            listOf(
                "return",
                "hypervoice",
                "guillotine",
                "focusblast",
                "shadowball",
                "bugbuzz",
                "sheercold",
                "flyingpress",
                "terablast",
                "revelationdance",
            )
        for (gimmick in NEW_FORMES) {
            for (ability in abilities) {
                for (move in moves) {
                    for (target in listOf("Gengar", "Dragapult", "Garchomp", "Regice", "Snorlax")) {
                        val expected = of(move, target, user(ability = "", gimmick = gimmick))

                        assertEquals(
                            "$gimmick $ability $move $target",
                            expected,
                            of(move, target, user(ability = ability, gimmick = gimmick)),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun EffectivenessCalculator_NewFormePicked_JudgesMovesByTheirOwnType() {
        NEW_FORMES.forEach { gimmick ->
            fun with(ability: String) = user("Kangaskhan", ability = ability, gimmick = gimmick)

            assertNull(of("poweruppunch", "Gengar", with("scrappy")))
            assertNull(of("hammerarm", "Gengar", with("mindseye")))
            assertNull(of("return", "Garchomp", with("aerilate")))
            assertEquals(Multiplier(1), of("shadowball", "Dragapult", with("normalize")))
            assertEquals(Multiplier(-2), of("bugbuzz", "Charizard", with("liquidvoice")))
            assertNull(of("guillotine", "Gengar", with("scrappy")))
            assertEquals(OneHitKnockout, of("sheercold", "Garchomp", with("normalize")))
        }
        assertEquals(Multiplier(-1), of("poweruppunch", "Gengar", user("Kangaskhan", ability = "scrappy")))
    }

    private fun of(
        id: String,
        target: String,
        user: MoveUser = user(),
        generation: Int? = 9,
    ): Effectiveness? = calculator(generation).of(move(id), user, species(target))

    private fun of(
        id: String,
        target: FieldTyping,
        user: MoveUser = user(),
    ): Effectiveness? = calculator().of(move(id), user, target)

    private fun calculator(
        generation: Int? = 9,
        inverse: Boolean = false,
    ) = EffectivenessCalculator(BundledData.types, generation, inverse)

    private fun move(
        id: String,
        name: String = BundledData.moves.getValue(id).name,
    ) = UsedMove(id, name, BundledData.moves.getValue(id))

    private fun user(
        species: String = "Pikachu",
        ability: String = "static",
        tera: String? = null,
        typing: FieldTyping = FieldTyping(BaseTyping.OfSpecies(species), tera = tera),
        gimmick: GimmickOption? = null,
    ) = MoveUser(species, typing, ability, gimmick)

    private fun tera(type: String) = GimmickOption(Gimmick.Terastallize, teraType = type)

    private fun species(name: String) = FieldTyping(BaseTyping.OfSpecies(name))

    private fun named(vararg types: String) = FieldTyping(BaseTyping.Named(types.toList()))

    private fun foe(species: String): BattleField = BattleField().handle(switched(FOE_A, species))

    private fun BattleField.foeTyping(): FieldTyping = checkNotNull(at("p2", 1)).typing

    private fun switched(
        pokemon: PokemonRef,
        species: String,
    ) = ShowdownEvent.Switched(ROOM, pokemon, PokemonDetails.parse(species), PokemonCondition.parse("100/100"), dragged = false)

    private companion object {
        const val ROOM = "battle-gen9ou-1"
        val NEW_FORMES = listOf(GimmickOption(Gimmick.MegaEvolve), GimmickOption(Gimmick.UltraBurst))
        val FOE_A = PokemonRef("p2", "a", "Foe")
    }
}
