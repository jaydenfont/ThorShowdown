package com.example.thorshowdown.ui

import com.example.thorshowdown.data.BattleResult
import com.example.thorshowdown.data.BattleSession
import com.example.thorshowdown.data.SessionManager
import com.example.thorshowdown.data.TeamPreview
import com.example.thorshowdown.data.log.BattleLog
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.data.types.BundledData
import com.example.thorshowdown.data.types.Effectiveness.Multiplier
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.showdown.ActivePokemon
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.Gender
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.MoveDisabled
import com.example.thorshowdown.showdown.MoveSlot
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.ProtocolParser
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.Side
import com.example.thorshowdown.showdown.SidePokemon
import com.example.thorshowdown.showdown.Stats
import com.example.thorshowdown.showdown.Status
import com.example.thorshowdown.showdown.TimeLeft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleUiStateTest {
    @Test
    fun BattleUiState_NoRequestYet_IsWaitingWithoutMoves() {
        val state = BattleUiState.from(BattleSession(ROOM, title = TITLE))

        assertEquals(BattlePhase.Waiting, state.phase)
        assertEquals(emptyList<SlotUi>(), state.slots)
        assertEquals(TITLE, state.title)
    }

    @Test
    fun BattleUiState_RequestToChoose_EnablesMovesInOrder() {
        val state = BattleUiState.from(session(chooseRequest()))

        assertEquals(BattlePhase.Choose, state.phase)
        assertEquals(
            listOf(MoveButton(1, THUNDERBOLT, 15, 24, enabled = true), MoveButton(2, PROTECT, 0, 16, enabled = false)),
            state.slots.single().moves,
        )
    }

    @Test
    fun BattleUiState_TerastallizeAllowed_OffersTeraWithItsType() {
        val state = BattleUiState.from(session(chooseRequest(canTerastallize = TERA_TYPE)))

        assertEquals(listOf(GimmickOption(Gimmick.Terastallize, teraType = TERA_TYPE)), state.slots.single().gimmicks)
    }

    @Test
    fun BattleUiState_TerastallizeNotAllowed_OffersNoGimmick() {
        val state = BattleUiState.from(session(chooseRequest(canTerastallize = null)))

        assertEquals(emptyList<GimmickOption>(), state.slots.single().gimmicks)
    }

    @Test
    fun BattleUiState_MegaAndTeraAllowed_OffersMegaThenTera() {
        val state = BattleUiState.from(session(chooseRequest(canTerastallize = TERA_TYPE, canMegaEvo = true)))

        assertEquals(
            listOf(GimmickOption(Gimmick.MegaEvolve), GimmickOption(Gimmick.Terastallize, teraType = TERA_TYPE)),
            state.slots.single().gimmicks,
        )
    }

    @Test
    fun BattleUiState_ChoiceSent_OffersNoGimmick() {
        val state =
            BattleUiState.from(
                session(chooseRequest(canTerastallize = TERA_TYPE, canMegaEvo = true)).copy(waitingForOpponent = true),
            )

        assertEquals(emptyList<GimmickOption>(), state.slots.single().gimmicks)
    }

    @Test
    fun BattleUiState_ChoiceSent_IsWaitingWithMovesDisabledAndUndoAvailable() {
        val state = BattleUiState.from(session(chooseRequest()).copy(waitingForOpponent = true))

        assertEquals(BattlePhase.Waiting, state.phase)
        assertTrue(state.slots.flatMap { it.moves }.none { it.enabled })
        assertTrue(state.party.none { it.canSwitchIn })
        assertTrue(state.canUndo)
    }

    @Test
    fun BattleUiState_ServerSaysWait_IsWaitingWithoutUndo() {
        val state = BattleUiState.from(session(BattleRequest(wait = true, side = side(), rqid = RQID)))

        assertEquals(BattlePhase.Waiting, state.phase)
        assertFalse(state.canUndo)
    }

    @Test
    fun BattleUiState_Choosing_CanSwitchToHealthyBenchOnly() {
        val state = BattleUiState.from(session(chooseRequest()))

        assertEquals(listOf(false, true, false), state.party.map { it.canSwitchIn })
    }

    @Test
    fun BattleUiState_Trapped_CannotSwitch() {
        val state = BattleUiState.from(session(chooseRequest(trapped = true)))

        assertTrue(state.party.none { it.canSwitchIn })
    }

    @Test
    fun BattleUiState_ForcedSwitch_MustSwitchWithMovesDisabled() {
        val request = BattleRequest(forceSwitch = listOf(true), side = side(), rqid = RQID)

        val state = BattleUiState.from(session(request))

        assertEquals(BattlePhase.MustSwitch, state.phase)
        assertTrue(state.slots.flatMap { it.moves }.none { it.enabled })
        assertEquals(listOf(false, true, false), state.party.map { it.canSwitchIn })
    }

    @Test
    fun BattleUiState_ForcedSwitchWhileTrappedFlagSet_StillAllowsSwitching() {
        val request = BattleRequest(forceSwitch = listOf(true), active = listOf(ActivePokemon(trapped = true)), side = side(), rqid = RQID)

        val state = BattleUiState.from(session(request))

        assertEquals(listOf(false, true, false), state.party.map { it.canSwitchIn })
    }

    @Test
    fun BattleUiState_BattleWon_IsFinishedWithResultAndNoChoices() {
        val state = BattleUiState.from(session(chooseRequest()).copy(result = BattleResult.Won))

        assertEquals(BattlePhase.Finished, state.phase)
        assertEquals(BattleResult.Won, state.result)
        assertTrue(state.slots.flatMap { it.moves }.none { it.enabled })
        assertFalse(state.canUndo)
    }

    @Test
    fun BattleUiState_PartyMember_HasParsedDetails() {
        val state = BattleUiState.from(session(chooseRequest()))

        assertEquals(
            PartyMember(
                slot = 2,
                species = "Whimsicott",
                level = 84,
                gender = Gender.Female,
                hp = 120,
                maxHp = 238,
                status = Status.Toxic,
                fainted = false,
                active = false,
                item = "leftovers",
                ability = "prankster",
                teraType = "Steel",
                stats = WHIMSICOTT_STATS,
                moves = listOf("moonblast", "encore"),
                canSwitchIn = true,
            ),
            state.party[1],
        )
    }

    @Test
    fun BattleUiState_WithMoveData_MoveButtonCarriesInfo() {
        val state = BattleUiState.from(session(chooseRequest()), MOVE_DATA)

        assertEquals(
            THUNDERBOLT_INFO,
            state.slots
                .single()
                .moves
                .first()
                .info,
        )
    }

    @Test
    fun BattleUiState_MoveNotInData_HasNoInfo() {
        val state = BattleUiState.from(session(chooseRequest()), MOVE_DATA)

        assertEquals(
            null,
            state.slots
                .single()
                .moves[1]
                .info,
        )
    }

    @Test
    fun BattleUiState_WithItemAndAbilityNames_PartyShowsDisplayNames() {
        val state =
            BattleUiState.from(
                session(chooseRequest()),
                itemNames = mapOf("leftovers" to "Leftovers"),
                abilityNames = mapOf("prankster" to "Prankster"),
            )

        assertEquals("Leftovers", state.party[1].item)
        assertEquals("Prankster", state.party[1].ability)
    }

    @Test
    fun BattleUiState_ItemAndAbilityNotInData_ShowsTheRawId() {
        val state = BattleUiState.from(session(chooseRequest()), itemNames = mapOf("choicescarf" to "Choice Scarf"))

        assertEquals("leftovers", state.party[1].item)
        assertEquals("prankster", state.party[1].ability)
    }

    @Test
    fun BattleUiState_SessionWithLog_ShowsTheLogByTurn() {
        val log = BattleLog().handle(ShowdownEvent.Turn(ROOM, 1)).handle(ShowdownEvent.Fainted(ROOM, PokemonRef("p2", "a", "Garchomp")))

        val state = BattleUiState.from(session(chooseRequest()).copy(log = log))

        assertEquals(listOf(LogTurnUi(1, listOf(LogLine.Fainted(LogActor(Owner.Opponent, "Garchomp"))))), state.log)
    }

    @Test
    fun BattleUiState_NothingLoggedYet_HasEmptyLog() {
        val state = BattleUiState.from(session(chooseRequest()))

        assertEquals(emptyList<LogTurnUi>(), state.log)
    }

    @Test
    fun BattleUiState_DisabledWithReason_CarriesReason() {
        val request =
            chooseRequest().let {
                it.copy(
                    active =
                        listOf(
                            it.active.first().copy(moves = listOf(MoveSlot(PROTECT, "protect", disabled = MoveDisabled.Disabled(TAUNTED)))),
                        ),
                )
            }

        val state = BattleUiState.from(session(request))

        assertEquals(
            TAUNTED,
            state.slots
                .single()
                .moves
                .first()
                .disabledReason,
        )
    }

    @Test
    fun BattleUiState_WithMoveData_PartyMovesShowNames() {
        val state = BattleUiState.from(session(chooseRequest()), mapOf("moonblast" to MOONBLAST_INFO))

        assertEquals(listOf("Moonblast", "encore"), state.party[1].moves)
    }

    @Test
    fun BattleUiState_TimerOff_CanStartTimer() {
        val state = BattleUiState.from(session(chooseRequest()))

        assertTrue(state.canStartTimer)
        assertEquals(null, state.timer)
    }

    @Test
    fun BattleUiState_TimerOnWhileChoosing_ShowsTickingCountdownInsteadOfButton() {
        val state = BattleUiState.from(session(chooseRequest()).copy(timerOn = true, timeLeft = TIME_LEFT))

        assertFalse(state.canStartTimer)
        assertEquals(BattleTimer(TIME_LEFT, ticking = true), state.timer)
    }

    @Test
    fun BattleUiState_TimerOnWhileWaiting_CountdownIsFrozen() {
        val state = BattleUiState.from(session(chooseRequest()).copy(timerOn = true, timeLeft = TIME_LEFT, waitingForOpponent = true))

        assertEquals(BattleTimer(TIME_LEFT, ticking = false), state.timer)
    }

    @Test
    fun BattleUiState_TimerOnBeforeFirstTimeLeft_ShowsTimerWithoutCountdown() {
        val state = BattleUiState.from(session(chooseRequest()).copy(timerOn = true))

        assertEquals(BattleTimer(timeLeft = null, ticking = true), state.timer)
    }

    @Test
    fun BattleUiState_BattleOver_HidesTimer() {
        val state = BattleUiState.from(session(chooseRequest()).copy(result = BattleResult.Lost, timerOn = true, timeLeft = TIME_LEFT))

        assertFalse(state.canStartTimer)
        assertEquals(null, state.timer)
    }

    @Test
    fun BattleTimer_CountdownAfterElapsedSeconds_SubtractsFromTurnAndTotal() {
        val counted = countdown(TimeLeft(turnSeconds = 150, totalSeconds = 240), elapsedSeconds = 20)

        assertEquals(TimeLeft(turnSeconds = 130, totalSeconds = 220), counted)
    }

    @Test
    fun BattleTimer_CountdownPastZero_StopsAtZero() {
        val counted = countdown(TimeLeft(turnSeconds = 10, totalSeconds = 25), elapsedSeconds = 30)

        assertEquals(TimeLeft(turnSeconds = 0, totalSeconds = 0), counted)
    }

    @Test
    fun BattleUiState_ErrorAndTurn_ArePassedThrough() {
        val state = BattleUiState.from(session(chooseRequest()).copy(turn = 4, lastError = ERROR))

        assertEquals(4, state.turn)
        assertEquals(ERROR, state.error)
    }

    @Test
    fun BattleUiState_ServerWarning_ShowsAboveTheChoiceErrorOrAlone() {
        val warned = session(chooseRequest()).copy(serverWarning = WARNING)

        assertEquals(WARNING, BattleUiState.from(warned).error)
        assertEquals("$WARNING\n$ERROR", BattleUiState.from(warned.copy(lastError = ERROR)).error)
        assertNull(BattleUiState.from(session(chooseRequest())).error)
    }

    @Test
    fun BattleUiState_ReplayFirstTurnOfRealBattle_ChooseWithFourMovesAndSixMembers() {
        val sessions = SessionManager(FakeShowdownClient())
        sessions.handle(ShowdownEvent.RoomInit(REPLAY_ROOM, RoomType.BATTLE))
        val upToSecondTurn = transcript().lineSequence().takeWhile { it != SECOND_TURN_LINE }.joinToString(LINE_BREAK)
        ProtocolParser.parse(upToSecondTurn).forEach(sessions::handle)

        val state =
            BattleUiState.from(
                sessions.state.value.sessions
                    .getValue(REPLAY_ROOM),
            )

        assertEquals(BattlePhase.Choose, state.phase)
        assertEquals(
            4,
            state.slots
                .single()
                .moves.size,
        )
        assertEquals(6, state.party.size)
        assertEquals(1, state.party.count { it.active && !it.canSwitchIn })
    }

    @Test
    fun BattleUiState_TeamPreviewRequest_IsTeamPreviewWithOurPartyAndTheOpponentsSpecies() {
        val preview = TeamPreview().with(SIDE_ID, EELEKTROSS_PREVIEW).with(OPPONENT_SIDE_ID, GARCHOMP_PREVIEW)
        val session = session(previewRequest(maxChosenTeamSize = 3)).copy(preview = preview, turn = 0)

        val state = BattleUiState.from(session)

        assertEquals(BattlePhase.TeamPreview, state.phase)
        assertEquals(TeamPreviewUi(pickCount = 3, opponent = listOf(GARCHOMP)), state.teamPreview)
        assertEquals(3, state.party.size)
        assertTrue(state.party.none { it.canSwitchIn })
        assertEquals(emptyList<SlotUi>(), state.slots)
    }

    @Test
    fun BattleUiState_TeamPreviewWithoutAnyCount_PicksOnlyTheLead() {
        val state = BattleUiState.from(session(previewRequest(maxChosenTeamSize = null)))

        assertEquals(1, state.teamPreview?.pickCount)
    }

    @Test
    fun BattleUiState_TeamPreviewCountOnlyFromTheTeamPreviewLine_UsesThatCount() {
        val session = session(previewRequest(maxChosenTeamSize = null)).copy(preview = TeamPreview(count = 3))

        val state = BattleUiState.from(session)

        assertEquals(3, state.teamPreview?.pickCount)
    }

    @Test
    fun BattleUiState_TeamPreviewCountAboveTeamSize_IsCappedAtTeamSize() {
        val state = BattleUiState.from(session(previewRequest(maxChosenTeamSize = 6)))

        assertEquals(3, state.teamPreview?.pickCount)
    }

    @Test
    fun BattleUiState_TeamOrderSent_IsWaitingWithPreviewStillShownAndUndoAvailable() {
        val session = session(previewRequest(maxChosenTeamSize = 3)).copy(waitingForOpponent = true)

        val state = BattleUiState.from(session)

        assertEquals(BattlePhase.Waiting, state.phase)
        assertEquals(3, state.teamPreview?.pickCount)
        assertTrue(state.canUndo)
    }

    @Test
    fun BattleUiState_RequestAfterTeamPreview_HasNoTeamPreview() {
        val preview = TeamPreview().with(OPPONENT_SIDE_ID, GARCHOMP_PREVIEW)

        val state = BattleUiState.from(session(chooseRequest()).copy(preview = preview))

        assertEquals(BattlePhase.Choose, state.phase)
        assertNull(state.teamPreview)
    }

    @Test
    fun BattleUiState_ReplayUpToBattleStart_PicksALeadFromSixAgainstSix() {
        val sessions = SessionManager(FakeShowdownClient())
        sessions.handle(ShowdownEvent.RoomInit(REPLAY_ROOM, RoomType.BATTLE))
        val upToStart = transcript().lineSequence().takeWhile { it != START_LINE }.joinToString(LINE_BREAK)
        ProtocolParser.parse(upToStart).forEach(sessions::handle)

        val state =
            BattleUiState.from(
                sessions.state.value.sessions
                    .getValue(REPLAY_ROOM),
            )

        assertEquals(BattlePhase.TeamPreview, state.phase)
        assertEquals(1, state.teamPreview?.pickCount)
        assertEquals(6, state.teamPreview?.opponent?.size)
        assertEquals(6, state.party.size)
    }

    @Test
    fun BattleUiState_DamagingMoveInSingles_ShowsHowItFaresAgainstTheFoe() {
        val slot = labelled(moves = listOf("icebeam", "nastyplot"))

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(2))), slot.moves[0].foes)
        assertEquals(emptyList<FoeEffectiveness>(), slot.moves[1].foes)
    }

    @Test
    fun BattleUiState_ChoiceSent_KeepsTheMovesEffectiveness() {
        val state = battle(moves = listOf("icebeam"), waitingForOpponent = true)

        assertEquals(BattlePhase.Waiting, state.phase)
        assertEquals(
            listOf(FoeEffectiveness(column = 1, Multiplier(2))),
            state.slots
                .single()
                .moves
                .single()
                .foes,
        )
    }

    @Test
    fun BattleUiState_FoeTerastallizes_ChangesTheEffectiveness() {
        val slot =
            labelled(
                moves = listOf("icebeam"),
                lines = "|-terastallize|p2a: Garchomp|Steel",
            )

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(-1))), slot.moves.single().foes)
    }

    @Test
    fun BattleUiState_TemporaryFormOnTheField_DecidesOurMovesType() {
        val slot =
            labelled(
                moves = listOf("aurawheel"),
                ours = "Morpeko",
                foe = "Gengar",
                lines = "|-formechange|p1a: Morpeko|Morpeko-Hangry",
            )

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(1))), slot.moves.single().foes)
    }

    /** Hidden Power's type is read from its name, so the calculator needs it as sent, not as shown on the tile. */
    @Test
    fun BattleUiState_HiddenPower_IsShownShortenedButJudgedByTheNameAsSent() {
        fun hiddenPower(name: String) = labelled(moves = listOf("hiddenpower"), foe = "Tangela", nameOf = { name }).moves.single()

        val asSent = hiddenPower("Hidden Power Fire")
        val shortened = hiddenPower("Hidden Power\nFire")

        assertEquals(asSent.name, shortened.name)
        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(1))), asSent.foes)
        assertEquals(emptyList<FoeEffectiveness>(), shortened.foes)
    }

    @Test
    fun BattleUiState_OnlyABaseAbility_IsUsedForOurMoves() {
        val slot = labelled(moves = listOf("hypervoice"), baseAbility = "pixilate")

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(1))), slot.moves.single().foes)
    }

    @Test
    fun BattleUiState_TeraPicked_ChangesTeraBlast() {
        val slot = labelled(moves = listOf("terablast", "icebeam"), canTerastallize = "Ice")

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(0))), slot.movesWith(null)[0].foes)
        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(2))), slot.movesWith(Gimmick.Terastallize)[0].foes)
    }

    @Test
    fun BattleUiState_MegaPicked_SilencesNormalMoves() {
        val slot = labelled(moves = listOf("bodyslam"), canMegaEvo = true)

        assertEquals(listOf(FoeEffectiveness(column = 1, Multiplier(0))), slot.movesWith(null).single().foes)
        assertEquals(emptyList<FoeEffectiveness>(), slot.movesWith(Gimmick.MegaEvolve).single().foes)
    }

    /** Its Mega has Parental Bond, so Showdown answers `-immune` where Scrappy alone would hit. */
    @Test
    fun BattleUiState_ScrappyKangaskhanMegaPicked_SilencesFightingMovesOnAGhost() {
        val sessions = SessionManager(FakeShowdownClient())
        val opening =
            """
            >$ROOM
            |init|battle
            |gen|7
            |request|$KANGASKHAN_REQUEST
            |switch|p1a: Kangaskhan|Kangaskhan, L50|100/100
            |switch|p2a: Gengar|Gengar, L50|100/100
            |turn|1
            """.trimIndent()
        ProtocolParser.parse(opening).forEach(sessions::handle)
        val session =
            sessions.state.value.sessions
                .getValue(ROOM)

        val slot = BattleUiState.from(session, BundledData.moves, typeData = BundledData.types).slots.single()

        val hits = listOf(FoeEffectiveness(column = 1, Multiplier(-1)))
        assertEquals(listOf(hits, hits), slot.movesWith(null).map { it.foes })
        assertEquals(listOf(emptyList<FoeEffectiveness>(), emptyList()), slot.movesWith(Gimmick.MegaEvolve).map { it.foes })
    }

    @Test
    fun BattleUiState_GimmickThatChangesNothing_KeepsTheSameMoves() {
        val slot = labelled(moves = listOf("icebeam"), canTerastallize = "Ice", canMegaEvo = true)

        assertEquals(emptyMap<Gimmick, List<MoveButton>>(), slot.movesByGimmick)
        assertEquals(slot.moves, slot.movesWith(Gimmick.Terastallize))
    }

    private fun labelled(
        moves: List<String>,
        ours: String = "Eelektross",
        foe: String = GARCHOMP,
        baseAbility: String = "",
        canTerastallize: String? = null,
        canMegaEvo: Boolean = false,
        lines: String = "",
        nameOf: (String) -> String = ::bundledName,
    ): SlotUi = battle(moves, ours, foe, baseAbility, canTerastallize, canMegaEvo, lines, nameOf = nameOf).slots.single()

    private fun bundledName(moveId: String): String = BundledData.moves.getValue(moveId).name

    /** A generation 9 battle of [ours] against [foe] with the bundled data, after the extra battle [lines]. */
    private fun battle(
        moves: List<String>,
        ours: String = "Eelektross",
        foe: String = GARCHOMP,
        baseAbility: String = "",
        canTerastallize: String? = null,
        canMegaEvo: Boolean = false,
        lines: String = "",
        waitingForOpponent: Boolean = false,
        nameOf: (String) -> String = ::bundledName,
    ): BattleUiState {
        val sessions = SessionManager(FakeShowdownClient())
        val opening = "|gen|9\n|switch|p1a: $ours|$ours, L50|100/100\n|switch|p2a: $foe|$foe, L50|100/100\n$lines"
        sessions.handle(ShowdownEvent.RoomInit(ROOM, RoomType.BATTLE))
        ProtocolParser.parse(">$ROOM\n$opening").forEach(sessions::handle)
        val request =
            BattleRequest(
                active =
                    listOf(
                        ActivePokemon(
                            moves = moves.map { MoveSlot(nameOf(it), it, pp = 8, maxPp = 8) },
                            canTerastallize = canTerastallize,
                            canMegaEvo = canMegaEvo,
                        ),
                    ),
                side =
                    Side(
                        PLAYER,
                        SIDE_ID,
                        listOf(SidePokemon("p1: $ours", "$ours, L50", "100/100", active = true, baseAbility = baseAbility)),
                    ),
                rqid = RQID,
            )
        val session =
            sessions.state.value.sessions
                .getValue(ROOM)
                .copy(request = request, waitingForOpponent = waitingForOpponent)
        return BattleUiState.from(session, BundledData.moves, typeData = BundledData.types)
    }

    private fun previewRequest(maxChosenTeamSize: Int?) =
        BattleRequest(teamPreview = true, maxChosenTeamSize = maxChosenTeamSize, side = side(), rqid = RQID)

    private fun session(request: BattleRequest) = BattleSession(ROOM, title = TITLE, request = request, turn = 1)

    private fun chooseRequest(
        canTerastallize: String? = null,
        trapped: Boolean = false,
        canMegaEvo: Boolean = false,
    ) = BattleRequest(
        active =
            listOf(
                ActivePokemon(
                    moves =
                        listOf(
                            MoveSlot(THUNDERBOLT, "thunderbolt", pp = 15, maxPp = 24),
                            MoveSlot(PROTECT, "protect", pp = 0, maxPp = 16, disabled = MoveDisabled.Disabled(reason = null)),
                        ),
                    trapped = trapped,
                    canTerastallize = canTerastallize,
                    canMegaEvo = canMegaEvo,
                ),
            ),
        side = side(),
        rqid = RQID,
    )

    private fun side() =
        Side(
            name = PLAYER,
            id = SIDE_ID,
            pokemon =
                listOf(
                    SidePokemon("p1: Eelektross", "Eelektross, L87, M", "290/290", active = true),
                    SidePokemon(
                        "p1: Whimsicott",
                        "Whimsicott, L84, F",
                        "120/238 tox",
                        stats = WHIMSICOTT_STATS,
                        moves = listOf("moonblast", "encore"),
                        item = "leftovers",
                        ability = "prankster",
                        teraType = "Steel",
                    ),
                    SidePokemon("p1: Groudon", "Groudon, L72", "0 fnt"),
                ),
        )

    private fun transcript(): String = checkNotNull(javaClass.getResource(TRANSCRIPT_PATH)) { "Missing $TRANSCRIPT_PATH" }.readText()

    private companion object {
        val KANGASKHAN_REQUEST =
            """{"active":[{"moves":[{"move":"Power-Up Punch","id":"poweruppunch","pp":32,"maxpp":32,"target":"normal",""" +
                """"disabled":false},{"move":"Hammer Arm","id":"hammerarm","pp":16,"maxpp":16,"target":"normal",""" +
                """"disabled":false}],"canMegaEvo":true}],"side":{"name":"player","id":"p1","pokemon":[""" +
                """{"ident":"p1: Kangaskhan","details":"Kangaskhan, L50","condition":"100/100","active":true,""" +
                """"stats":{"atk":1,"def":1,"spa":1,"spd":1,"spe":1},"moves":["poweruppunch","hammerarm"],""" +
                """"baseAbility":"scrappy","item":"kangaskhanite","pokeball":"pokeball","ability":"scrappy"}]},"rqid":3}"""
        const val ROOM = "battle-gen9randombattle-1"
        const val TITLE = "Alice vs. Bob"
        const val PLAYER = "Alice"
        const val SIDE_ID = "p1"
        const val OPPONENT_SIDE_ID = "p2"
        const val GARCHOMP = "Garchomp"
        val EELEKTROSS_PREVIEW = PokemonDetails("Eelektross", 87, Gender.Male)
        val GARCHOMP_PREVIEW = PokemonDetails(GARCHOMP, 50, Gender.Female)
        const val RQID = 3
        const val THUNDERBOLT = "Thunderbolt"
        const val PROTECT = "Protect"
        const val TERA_TYPE = "Fighting"
        val TIME_LEFT = TimeLeft(turnSeconds = 120, totalSeconds = 240)
        const val TAUNTED = "Taunt"
        val THUNDERBOLT_INFO = MoveInfo("Thunderbolt", "Electric", "Special", 90, 100, 0, "Has a 10% chance to paralyze the target.")
        val MOONBLAST_INFO =
            MoveInfo("Moonblast", "Fairy", "Special", 95, 100, 0, "Has a 30% chance to lower the target's Special Attack by 1 stage.")
        val MOVE_DATA = mapOf("thunderbolt" to THUNDERBOLT_INFO)
        const val WARNING = "You will auto-tie if you don't end the game in 10 turns."
        const val ERROR = "[Invalid choice] Can't undo"
        val WHIMSICOTT_STATS = Stats(atk = 117, def = 191, spa = 178, spd = 174, spe = 243)
        const val TRANSCRIPT_PATH = "/battles/gen9-singles.txt"
        const val REPLAY_ROOM = "battle-gen9randombattle-2043118842"
        const val SECOND_TURN_LINE = "|turn|2"
        const val START_LINE = "|start"
        const val LINE_BREAK = "\n"
    }
}
