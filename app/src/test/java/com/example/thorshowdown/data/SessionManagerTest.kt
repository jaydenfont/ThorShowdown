package com.example.thorshowdown.data

import com.example.thorshowdown.data.log.BattleLog
import com.example.thorshowdown.data.log.BattleLogEntry
import com.example.thorshowdown.fakes.FakeShowdownClient
import com.example.thorshowdown.fakes.FakeShowdownClient.RoomCommand
import com.example.thorshowdown.showdown.ActivePokemon
import com.example.thorshowdown.showdown.BattleRequest
import com.example.thorshowdown.showdown.Choice
import com.example.thorshowdown.showdown.Gender
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.MoveDisabled
import com.example.thorshowdown.showdown.MoveSlot
import com.example.thorshowdown.showdown.NotConnectedException
import com.example.thorshowdown.showdown.PokemonCondition
import com.example.thorshowdown.showdown.PokemonDetails
import com.example.thorshowdown.showdown.PokemonRef
import com.example.thorshowdown.showdown.RoomType
import com.example.thorshowdown.showdown.ServerText
import com.example.thorshowdown.showdown.ShowdownEvent
import com.example.thorshowdown.showdown.Side
import com.example.thorshowdown.showdown.SlotChoice
import com.example.thorshowdown.showdown.TimeLeft
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SessionManagerTest {
    private val client = FakeShowdownClient()
    private val sessions = SessionManager(client)

    @Test
    fun SessionManager_BattleRoomInit_CreatesSessionAndMakesItCurrent() {
        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

        val state = sessions.state.value

        assertEquals(mapOf(BATTLE_1 to BattleSession(BATTLE_1)), state.sessions)
        assertEquals(BATTLE_1, state.currentRoomId)
    }

    @Test
    fun SessionManager_ChatRoomInit_CreatesNoSession() {
        sessions.handle(ShowdownEvent.RoomInit(LOBBY, RoomType.CHAT))

        assertEquals(SessionsState(), sessions.state.value)
    }

    @Test
    fun SessionManager_SecondBattleStarts_BecomesCurrentAndKeepsFirst() {
        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

        sessions.handle(ShowdownEvent.RoomInit(BATTLE_2, RoomType.BATTLE))

        assertEquals(
            listOf(BATTLE_1, BATTLE_2),
            sessions.state.value.sessions.keys
                .toList(),
        )
        assertEquals(BATTLE_2, sessions.state.value.currentRoomId)
    }

    @Test
    fun SessionManager_BattleLine_IsAddedToThatSessionsLog() {
        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))
        sessions.handle(ShowdownEvent.RoomInit(BATTLE_2, RoomType.BATTLE))

        sessions.handle(ShowdownEvent.Fainted(BATTLE_1, PokemonRef("p2", "a", "Garchomp")))

        val sessionsByRoom = sessions.state.value.sessions
        assertEquals(
            listOf(BattleLogEntry.Fainted(PokemonRef("p2", "a", "Garchomp"))),
            sessionsByRoom
                .getValue(BATTLE_1)
                .log.turns
                .single()
                .entries,
        )
        assertEquals(BattleLog(), sessionsByRoom.getValue(BATTLE_2).log)
    }

    @Test
    fun SessionManager_TurnEvent_StartsANewLogSectionAndStillSetsTheTurn() {
        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

        sessions.handle(ShowdownEvent.Turn(BATTLE_1, 3))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertEquals(3, session.turn)
        assertEquals(listOf(0, 3), session.log.turns.map { it.number })
    }

    @Test
    fun SessionManager_BattleLineForUnknownRoom_IsIgnored() {
        sessions.handle(ShowdownEvent.Fainted(BATTLE_1, PokemonRef("p2", "a", "Garchomp")))

        assertEquals(SessionsState(), sessions.state.value)
    }

    @Test
    fun SessionManager_Title_SetsSessionTitle() {
        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

        sessions.handle(ShowdownEvent.Title(BATTLE_1, TITLE))

        assertEquals(
            TITLE,
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .title,
        )
    }

    @Test
    fun SessionManager_EventForUnknownRoom_IsIgnored() {
        sessions.handle(ShowdownEvent.Title(BATTLE_1, TITLE))

        assertEquals(SessionsState(), sessions.state.value)
    }

    @Test
    fun SessionManager_CurrentRoomDeinit_RemovesSessionAndFallsBackToMostRecent() {
        startBattles(BATTLE_1, BATTLE_2, BATTLE_3)

        sessions.handle(ShowdownEvent.RoomDeinit(BATTLE_3))

        assertEquals(
            listOf(BATTLE_1, BATTLE_2),
            sessions.state.value.sessions.keys
                .toList(),
        )
        assertEquals(BATTLE_2, sessions.state.value.currentRoomId)
    }

    @Test
    fun SessionManager_OtherRoomDeinit_KeepsCurrentRoom() {
        startBattles(BATTLE_1, BATTLE_2)

        sessions.handle(ShowdownEvent.RoomDeinit(BATTLE_1))

        assertEquals(BATTLE_2, sessions.state.value.currentRoomId)
    }

    @Test
    fun SessionManager_LastRoomDeinit_HasNoCurrentRoom() {
        startBattles(BATTLE_1)

        sessions.handle(ShowdownEvent.RoomDeinit(BATTLE_1))

        assertEquals(emptyMap<String, BattleSession>(), sessions.state.value.sessions)
        assertNull(sessions.state.value.currentRoomId)
    }

    @Test
    fun SessionManager_Request_StoresRequestAndAwaitsChoice() {
        startBattles(BATTLE_1)

        sessions.handle(requestEvent(BATTLE_1, rqid = 3))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertEquals(3, session.request?.rqid)
        assertFalse(session.waitingForOpponent)
        assertTrue(session.awaitingChoice)
    }

    @Test
    fun SessionManager_WaitRequest_IsWaitingWithoutChoice() {
        startBattles(BATTLE_1)

        sessions.handle(requestEvent(BATTLE_1, rqid = 3, wait = true))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertTrue(session.waitingForOpponent)
        assertFalse(session.awaitingChoice)
    }

    @Test
    fun SessionManager_Turn_SetsTurnNumber() {
        startBattles(BATTLE_1)

        sessions.handle(ShowdownEvent.Turn(BATTLE_1, 7))

        assertEquals(
            7,
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .turn,
        )
    }

    @Test
    fun SessionManager_BattleError_SetsErrorAndAllowsChoosingAgain() {
        startBattles(BATTLE_1)
        sessions.handle(requestEvent(BATTLE_1, rqid = 3, wait = true))

        sessions.handle(ShowdownEvent.BattleError(BATTLE_1, INVALID_CHOICE))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertEquals(INVALID_CHOICE, session.lastError)
        assertFalse(session.waitingForOpponent)
    }

    @Test
    fun SessionManager_NewRequestAfterError_ClearsError() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.BattleError(BATTLE_1, INVALID_CHOICE))

        sessions.handle(requestEvent(BATTLE_1, rqid = 4))

        assertNull(
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .lastError,
        )
    }

    @Test
    fun SessionManager_WeWin_ResultIsWonAndSessionIsKept() {
        startBattles(BATTLE_1)
        sessions.handle(requestEvent(BATTLE_1, rqid = 3))

        sessions.handle(ShowdownEvent.Win(BATTLE_1, OUR_DISPLAY_NAME))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertEquals(BattleResult.Won, session.result)
        assertFalse(session.awaitingChoice)
        assertEquals(BATTLE_1, sessions.state.value.currentRoomId)
    }

    @Test
    fun SessionManager_OpponentWins_ResultIsLost() {
        startBattles(BATTLE_1)
        sessions.handle(requestEvent(BATTLE_1, rqid = 3))

        sessions.handle(ShowdownEvent.Win(BATTLE_1, OPPONENT))

        assertEquals(
            BattleResult.Lost,
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .result,
        )
    }

    @Test
    fun SessionManager_Tie_ResultIsTied() {
        startBattles(BATTLE_1)

        sessions.handle(ShowdownEvent.Tie(BATTLE_1))

        assertEquals(
            BattleResult.Tied,
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .result,
        )
    }

    @Test
    fun SessionManager_ChooseTurnMoveWhenAwaitingChoice_SendsMoveWithRqidAndWaits() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(2, gimmick = Gimmick.Terastallize)))

            assertEquals(
                listOf(RoomCommand.Choose(BATTLE_1, Choice.Actions(listOf(SlotChoice.Move(2, gimmick = Gimmick.Terastallize))), 3)),
                client.roomCommands,
            )
            assertTrue(
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
                    .waitingForOpponent,
            )
        }

    @Test
    fun SessionManager_ChooseTurnSwitchWhenAwaitingChoice_SendsSwitchWithRqid() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Switch(4)))

            assertEquals(listOf(RoomCommand.Choose(BATTLE_1, Choice.Actions(listOf(SlotChoice.Switch(4))), 3)), client.roomCommands)
        }

    @Test
    fun SessionManager_ChooseTwiceForOneRequest_SendsOnlyFirstChoice() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(2)))

            assertEquals(1, client.roomCommands.size)
        }

    @Test
    fun SessionManager_ChooseWithoutRequest_SendsNothing() =
        runTest {
            startBattles(BATTLE_1)

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))

            assertEquals(emptyList<RoomCommand>(), client.roomCommands)
        }

    @Test
    fun SessionManager_ChooseInUnknownRoom_SendsNothing() =
        runTest {
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Switch(2)))

            assertEquals(emptyList<RoomCommand>(), client.roomCommands)
        }

    @Test
    fun SessionManager_ChooseAfterBattleEnded_SendsNothing() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.handle(ShowdownEvent.Win(BATTLE_1, OPPONENT))

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))

            assertEquals(emptyList<RoomCommand>(), client.roomCommands)
        }

    @Test
    fun SessionManager_ChooseWhenSendFails_RecordsErrorAndStaysAbleToChoose() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            client.commandFailure = NotConnectedException()

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))

            val session =
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
            assertNotNull(session.lastError)
            assertTrue(session.awaitingChoice)
        }

    @Test
    fun SessionManager_Forfeit_SendsForfeitAndKeepsSession() =
        runTest {
            startBattles(BATTLE_1)

            sessions.forfeit(BATTLE_1)

            assertEquals(listOf(RoomCommand.Forfeit(BATTLE_1)), client.roomCommands)
            assertTrue(BATTLE_1 in sessions.state.value.sessions)
        }

    @Test
    fun SessionManager_LeaveUnfinishedBattle_ForfeitsThenLeavesAndWaitsForDeinit() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))

            sessions.leave(BATTLE_1)

            assertEquals(listOf(RoomCommand.Forfeit(BATTLE_1), RoomCommand.Leave(BATTLE_1)), client.roomCommands)
            assertTrue(BATTLE_1 in sessions.state.value.sessions)
        }

    @Test
    fun SessionManager_LeaveFinishedBattle_LeavesWithoutForfeiting() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(ShowdownEvent.Tie(BATTLE_1))

            sessions.leave(BATTLE_1)

            assertEquals(listOf(RoomCommand.Leave(BATTLE_1)), client.roomCommands)
        }

    @Test
    fun SessionManager_LeaveWhenSendFails_RecordsErrorWithoutThrowing() =
        runTest {
            startBattles(BATTLE_1)
            client.commandFailure = IOException(SOCKET_CLOSED)

            sessions.leave(BATTLE_1)

            assertNotNull(
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
                    .lastError,
            )
        }

    @Test
    fun SessionManager_SelectRoom_SwitchesCurrentWithoutSendingAnything() {
        startBattles(BATTLE_1, BATTLE_2)

        sessions.selectRoom(BATTLE_1)

        assertEquals(BATTLE_1, sessions.state.value.currentRoomId)
        assertEquals(emptyList<RoomCommand>(), client.roomCommands)
        assertEquals(setOf(BATTLE_1, BATTLE_2), sessions.state.value.sessions.keys)
    }

    @Test
    fun SessionManager_SelectUnknownRoom_KeepsCurrentRoom() {
        startBattles(BATTLE_1)

        sessions.selectRoom(BATTLE_2)

        assertEquals(BATTLE_1, sessions.state.value.currentRoomId)
    }

    @Test
    fun SessionManager_UndoAfterChoosing_SendsUndoWithRqidAndAwaitsChoiceAgain() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 7))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))

            sessions.undo(BATTLE_1)

            assertEquals(RoomCommand.Choose(BATTLE_1, Choice.Undo, 7), client.roomCommands.last())
            assertTrue(
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
                    .awaitingChoice,
            )
        }

    @Test
    fun SessionManager_UndoThenChooseAgain_SendsNewChoice() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 7))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            sessions.undo(BATTLE_1)

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Switch(3)))

            assertEquals(RoomCommand.Choose(BATTLE_1, Choice.Actions(listOf(SlotChoice.Switch(3))), 7), client.roomCommands.last())
        }

    @Test
    fun SessionManager_UndoWithoutChoice_SendsNothing() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 7))

            sessions.undo(BATTLE_1)

            assertEquals(emptyList<RoomCommand>(), client.roomCommands)
        }

    @Test
    fun SessionManager_UndoWhileServerSaysWait_SendsNothing() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 7, wait = true))

            sessions.undo(BATTLE_1)

            assertEquals(emptyList<RoomCommand>(), client.roomCommands)
        }

    @Test
    fun SessionManager_UndoAfterBattleEnded_SendsNothing() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 7))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            sessions.handle(ShowdownEvent.Win(BATTLE_1, OPPONENT))
            val sentBefore = client.roomCommands.size

            sessions.undo(BATTLE_1)

            assertEquals(sentBefore, client.roomCommands.size)
        }

    @Test
    fun SessionManager_UndoSendFails_StaysWaitingAndShowsError() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 7))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            client.commandFailure = IOException(SOCKET_CLOSED)

            sessions.undo(BATTLE_1)

            val session =
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
            assertTrue(session.waitingForOpponent)
            assertNotNull(session.lastError)
        }

    @Test
    fun SessionManager_StartTimer_SendsTimerOnButWaitsForServer() =
        runTest {
            startBattles(BATTLE_1)

            sessions.startTimer(BATTLE_1)

            assertEquals(listOf(RoomCommand.StartTimer(BATTLE_1)), client.roomCommands)
            assertFalse(
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
                    .timerOn,
            )
        }

    @Test
    fun SessionManager_ServerSaysTimeLeft_TimerIsOnWithParsedTimeLeft() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.Inactive(BATTLE_1, TIMER_ON_MESSAGE))

        sessions.handle(ShowdownEvent.Inactive(BATTLE_1, TIME_LEFT_MESSAGE))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertTrue(session.timerOn)
        assertEquals(TimeLeft(turnSeconds = 120, totalSeconds = 240), session.timeLeft)
    }

    @Test
    fun SessionManager_ServerTurnsTimerOff_TimerIsOffWithoutTimeLeft() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.Inactive(BATTLE_1, TIMER_ON_MESSAGE))

        sessions.handle(ShowdownEvent.InactiveOff(BATTLE_1, TIMER_OFF_MESSAGE))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertFalse(session.timerOn)
        assertNull(session.timeLeft)
    }

    @Test
    fun SessionManager_OpponentTimeWarning_KeepsOurTimeLeft() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.Inactive(BATTLE_1, TIME_LEFT_MESSAGE))

        sessions.handle(ShowdownEvent.Inactive(BATTLE_1, OPPONENT_WARNING))

        assertEquals(
            TimeLeft(turnSeconds = 120, totalSeconds = 240),
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .timeLeft,
        )
    }

    @Test
    fun SessionManager_StartTimerSendFails_ShowsError() =
        runTest {
            startBattles(BATTLE_1)
            client.commandFailure = IOException(SOCKET_CLOSED)

            sessions.startTimer(BATTLE_1)

            assertNotNull(
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
                    .lastError,
            )
        }

    @Test
    fun SessionManager_PreviewPokemon_AreKeptPerSideInOrder() {
        startBattles(BATTLE_1)

        sessions.handle(ShowdownEvent.PreviewPokemon(BATTLE_1, SIDE_ID, GENGAR))
        sessions.handle(ShowdownEvent.PreviewPokemon(BATTLE_1, OPPONENT_SIDE_ID, GARCHOMP))
        sessions.handle(ShowdownEvent.PreviewPokemon(BATTLE_1, SIDE_ID, PELIPPER))

        val preview =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .preview
        assertEquals(listOf(GENGAR, PELIPPER), preview.pokemonOf(SIDE_ID))
        assertEquals(listOf(GARCHOMP), preview.pokemonOf(OPPONENT_SIDE_ID))
    }

    @Test
    fun SessionManager_ClearPoke_ForgetsPreviewedPokemon() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.PreviewPokemon(BATTLE_1, SIDE_ID, GENGAR))

        sessions.handle(ShowdownEvent.ClearPoke(BATTLE_1))

        assertEquals(
            TeamPreview(),
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .preview,
        )
    }

    @Test
    fun SessionManager_TeamPreviewWithCount_StoresTheCount() {
        startBattles(BATTLE_1)

        sessions.handle(ShowdownEvent.TeamPreview(BATTLE_1, 3))

        assertEquals(
            3,
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .preview.count,
        )
    }

    @Test
    fun SessionManager_ChooseTeamOrderAtTeamPreview_SendsTeamWithRqidAndWaits() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 2, teamPreview = true))

            sessions.chooseTeamOrder(BATTLE_1, listOf(3, 1, 2))

            assertEquals(listOf(RoomCommand.Choose(BATTLE_1, Choice.Team(listOf(3, 1, 2)), 2)), client.roomCommands)
            assertTrue(
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
                    .canUndo,
            )
        }

    @Test
    fun SessionManager_UndoTeamOrder_SendsUndoAndAwaitsChoiceAgain() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 2, teamPreview = true))
            sessions.chooseTeamOrder(BATTLE_1, listOf(3, 1, 2))

            sessions.undo(BATTLE_1)

            assertEquals(RoomCommand.Choose(BATTLE_1, Choice.Undo, 2), client.roomCommands.last())
            assertTrue(
                sessions.state.value.sessions
                    .getValue(BATTLE_1)
                    .awaitingChoice,
            )
        }

    @Test
    fun SessionManager_SwitchLine_UpdatesTheFieldAndTheLog() {
        startBattles(BATTLE_1)
        val switched =
            ShowdownEvent.Switched(
                BATTLE_1,
                PokemonRef(OPPONENT_SIDE_ID, "b", "Garchomp"),
                GARCHOMP,
                PokemonCondition.parse("100/100"),
                dragged = false,
            )

        sessions.handle(switched)

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertEquals(FieldPokemon("Garchomp", fainted = false), session.field.at(OPPONENT_SIDE_ID, 2))
        assertEquals(
            1,
            session.log.turns
                .single()
                .entries.size,
        )
    }

    @Test
    fun SessionManager_RoomInitForAKnownRoom_RebuildsItFromTheReplay() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.Title(BATTLE_1, TITLE))
        sessions.handle(requestEvent(BATTLE_1, rqid = 3))
        sessions.handle(ShowdownEvent.Turn(BATTLE_1, 4))

        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertEquals(BattleSession(BATTLE_1, rejoins = 1), session)
    }

    @Test
    fun SessionManager_ReplayAfterARejoin_IsNotAddedTwice() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.Fainted(BATTLE_1, PokemonRef("p2", "a", "Garchomp")))

        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))
        sessions.handle(ShowdownEvent.Fainted(BATTLE_1, PokemonRef("p2", "a", "Garchomp")))

        val log =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
                .log
        assertEquals(listOf(BattleLogEntry.Fainted(PokemonRef("p2", "a", "Garchomp"))), log.turns.single().entries)
    }

    @Test
    fun SessionManager_GenerationLine_IsKeptOnTheSession() {
        startBattles(BATTLE_1)

        sessions.handle(ShowdownEvent.Generation(BATTLE_1, 9))

        assertEquals(BattleSession(BATTLE_1, generation = 9), session(BATTLE_1))
    }

    @Test
    fun SessionManager_InverseRule_MarksTheSessionInverse() {
        startBattles(BATTLE_1, BATTLE_2)

        sessions.handle(ShowdownEvent.RuleAnnounced(BATTLE_1, INVERSE_RULE))
        sessions.handle(ShowdownEvent.RuleAnnounced(BATTLE_2, OTHER_RULE))

        assertTrue(session(BATTLE_1).inverse)
        assertFalse(session(BATTLE_2).inverse)
    }

    @Test
    fun SessionManager_AnotherRuleAfterInverse_LeavesItInverse() {
        startBattles(BATTLE_1)
        sessions.handle(ShowdownEvent.RuleAnnounced(BATTLE_1, INVERSE_RULE))

        sessions.handle(ShowdownEvent.RuleAnnounced(BATTLE_1, OTHER_RULE))

        assertTrue(session(BATTLE_1).inverse)
    }

    @Test
    fun SessionManager_RejoinReplay_RestoresTheGenerationAndInverseRule() {
        val opening = listOf(ShowdownEvent.Generation(BATTLE_1, 6), ShowdownEvent.RuleAnnounced(BATTLE_1, INVERSE_RULE))
        startBattles(BATTLE_1)
        opening.forEach(sessions::handle)

        startBattles(BATTLE_1)
        opening.forEach(sessions::handle)

        assertEquals(BattleSession(BATTLE_1, generation = 6, inverse = true, rejoins = 1), session(BATTLE_1))
    }

    @Test
    fun SessionManager_RejoinOfABattleInTheBackground_KeepsTheCurrentRoom() {
        startBattles(BATTLE_1, BATTLE_2)

        sessions.handle(ShowdownEvent.RoomInit(BATTLE_1, RoomType.BATTLE))

        val state = sessions.state.value
        assertEquals(BATTLE_2, state.currentRoomId)
        assertEquals(listOf(BATTLE_1, BATTLE_2), state.sessions.keys.toList())
    }

    @Test
    fun SessionManager_SentChoiceAfterARejoin_WaitsAndAllowsUndo() {
        startBattles(BATTLE_1)
        sessions.handle(requestEvent(BATTLE_1, rqid = 3))

        sessions.handle(ShowdownEvent.SentChoice(BATTLE_1, MOVE_1_CHOICE))

        val session =
            sessions.state.value.sessions
                .getValue(BATTLE_1)
        assertTrue(session.waitingForOpponent)
        assertFalse(session.awaitingChoice)
        assertTrue(session.canUndo)
    }

    @Test
    fun SessionManager_JoinFailedForAKnownRoom_EndsTheBattleAsExpiredAndKeepsIt() {
        startBattles(BATTLE_1, BATTLE_2)
        sessions.handle(requestEvent(BATTLE_2, rqid = 4))
        sessions.handle(ShowdownEvent.SentChoice(BATTLE_2, MOVE_1_CHOICE))

        sessions.handle(ShowdownEvent.RoomJoinFailed(BATTLE_2, ROOM_GONE))

        val state = sessions.state.value
        val expired = state.sessions.getValue(BATTLE_2)
        assertEquals(BattleResult.Expired, expired.result)
        assertFalse(expired.awaitingChoice)
        assertFalse(expired.canUndo)
        assertEquals(BATTLE_2, state.currentRoomId)
    }

    @Test
    fun SessionManager_JoinFailedForAnUnknownRoom_AddsNoSession() {
        startBattles(BATTLE_1)

        sessions.handle(ShowdownEvent.RoomJoinFailed(BATTLE_2, ROOM_GONE))

        assertEquals(
            listOf(BATTLE_1),
            sessions.state.value.sessions.keys
                .toList(),
        )
    }

    @Test
    fun SessionManager_LeaveExpiredBattle_RemovesItWithoutSendingAnything() =
        runTest {
            startBattles(BATTLE_1, BATTLE_2)
            sessions.handle(ShowdownEvent.RoomJoinFailed(BATTLE_2, ROOM_GONE))

            sessions.leave(BATTLE_2)

            val state = sessions.state.value
            assertEquals(emptyList<RoomCommand>(), client.roomCommands)
            assertEquals(listOf(BATTLE_1), state.sessions.keys.toList())
            assertEquals(BATTLE_1, state.currentRoomId)
        }

    @Test
    fun SessionManager_UnavailableChoiceThenCorrectedRequest_ShowsTheNewMovesAndKeepsTheReason() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))

            sessions.handle(ShowdownEvent.BattleError(BATTLE_1, UNAVAILABLE_CHOICE))
            sessions.handle(requestEvent(BATTLE_1, rqid = 3, active = listOf(FOCUS_BLAST_DISABLED), update = true))

            val session = session(BATTLE_1)
            assertEquals(listOf(FOCUS_BLAST_DISABLED), session.request?.active)
            assertEquals(UNAVAILABLE_CHOICE, session.lastError)
            assertTrue(session.awaitingChoice)
        }

    @Test
    fun SessionManager_NewChoiceAfterARefusedOne_ClearsTheReason() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.handle(ShowdownEvent.BattleError(BATTLE_1, UNAVAILABLE_CHOICE))

            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(2)))

            assertNull(session(BATTLE_1).lastError)
        }

    @Test
    fun SessionManager_UndoRefused_GoesBackToWaitingWithoutUndoUntilTheNextRequest() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            sessions.undo(BATTLE_1)

            sessions.handle(ShowdownEvent.BattleError(BATTLE_1, CANT_UNDO))

            val refused = session(BATTLE_1)
            assertTrue(refused.waitingForOpponent)
            assertEquals(CANT_UNDO, refused.lastError)
            assertFalse(refused.canUndo)

            sessions.handle(requestEvent(BATTLE_1, rqid = 5))
            assertTrue(session(BATTLE_1).awaitingChoice)
            assertNull(session(BATTLE_1).lastError)
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            assertTrue(session(BATTLE_1).canUndo)
        }

    @Test
    fun SessionManager_UndoRefusedAfterANewMoveWasPicked_GoesBackToWaitingWithoutUndo() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            sessions.undo(BATTLE_1)
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(2)))

            sessions.handle(ShowdownEvent.BattleError(BATTLE_1, CANT_UNDO))
            // The server refuses the new move for the same reason.
            sessions.handle(ShowdownEvent.BattleError(BATTLE_1, CANT_UNDO))

            assertTrue(session(BATTLE_1).waitingForOpponent)
            assertEquals(CANT_UNDO, session(BATTLE_1).lastError)
            assertFalse(session(BATTLE_1).canUndo)
        }

    @Test
    fun SessionManager_TooLateToCancelAfterTheNextRequest_DoesntBlockThatTurn() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            sessions.undo(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 5))

            sessions.handle(ShowdownEvent.BattleError(BATTLE_1, TOO_LATE_TO_CANCEL))

            assertTrue(session(BATTLE_1).awaitingChoice)
            assertEquals(TOO_LATE_TO_CANCEL, session(BATTLE_1).lastError)
        }

    @Test
    fun SessionManager_RefusalArrivesWhileUndoIsBeingSent_StillCounts() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            client.onRoomCommand = { sessions.handle(ShowdownEvent.BattleError(BATTLE_1, CANT_UNDO)) }

            sessions.undo(BATTLE_1)

            assertTrue(session(BATTLE_1).waitingForOpponent)
            assertEquals(UndoState.Refused, session(BATTLE_1).undo)
        }

    @Test
    fun SessionManager_UndoSendFails_CanBeTriedAgain() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))
            client.commandFailure = IOException(SOCKET_CLOSED)

            sessions.undo(BATTLE_1)

            assertEquals(UndoState.None, session(BATTLE_1).undo)
            assertTrue(session(BATTLE_1).canUndo)
            assertNotNull(session(BATTLE_1).lastError)
        }

    @Test
    fun SessionManager_OtherRoomErrorWhileWaiting_ShowsItAndStaysWaiting() =
        runTest {
            startBattles(BATTLE_1)
            sessions.handle(requestEvent(BATTLE_1, rqid = 3))
            sessions.chooseTurn(BATTLE_1, listOf(SlotChoice.Move(1)))

            sessions.handle(ShowdownEvent.BattleError(BATTLE_1, ROOM_ERROR))

            assertTrue(session(BATTLE_1).waitingForOpponent)
            assertEquals(ROOM_ERROR, session(BATTLE_1).lastError)
            assertTrue(session(BATTLE_1).canUndo)
        }

    @Test
    fun SessionManager_BigError_StaysWithAChoiceErrorUntilTheNextRequest() {
        startBattles(BATTLE_1)
        sessions.handle(requestEvent(BATTLE_1, rqid = 3))

        sessions.handle(ShowdownEvent.BigError(BATTLE_1, AUTO_TIE_WARNING))
        sessions.handle(ShowdownEvent.BattleError(BATTLE_1, INVALID_CHOICE))

        assertEquals(AUTO_TIE_WARNING, session(BATTLE_1).serverWarning)
        assertEquals(INVALID_CHOICE, session(BATTLE_1).lastError)
        assertTrue(session(BATTLE_1).awaitingChoice)
        sessions.handle(requestEvent(BATTLE_1, rqid = 5))
        assertNull(session(BATTLE_1).serverWarning)
    }

    @Test
    fun SessionManager_OverlongBattleErrors_AreCutLikeOtherServerText() {
        startBattles(BATTLE_1)
        val overlong = "a".repeat(5_000)

        sessions.handle(ShowdownEvent.BigError(BATTLE_1, overlong))
        sessions.handle(ShowdownEvent.BattleError(BATTLE_1, overlong))

        assertEquals(ServerText.limited(overlong), session(BATTLE_1).serverWarning)
        assertEquals(ServerText.limited(overlong), session(BATTLE_1).lastError)
    }

    private fun requestEvent(
        roomId: String,
        rqid: Int,
        wait: Boolean = false,
        teamPreview: Boolean = false,
        active: List<ActivePokemon> = emptyList(),
        update: Boolean = false,
    ): ShowdownEvent.Request =
        ShowdownEvent.Request(
            roomId,
            BattleRequest(
                wait = wait,
                active = active,
                side = Side(OUR_SIDE_NAME, SIDE_ID),
                teamPreview = teamPreview,
                rqid = rqid,
                update = update,
            ),
            rawJson = RAW_JSON,
        )

    private fun session(roomId: String): BattleSession =
        sessions.state.value.sessions
            .getValue(roomId)

    private fun startBattles(vararg roomIds: String) {
        roomIds.forEach { sessions.handle(ShowdownEvent.RoomInit(it, RoomType.BATTLE)) }
    }

    private companion object {
        const val BATTLE_1 = "battle-gen9randombattle-1"
        const val BATTLE_2 = "battle-gen9randombattle-2"
        const val BATTLE_3 = "battle-gen9randombattle-3"
        const val LOBBY = "lobby"
        const val TITLE = "Alice vs. Bob"
        const val OUR_SIDE_NAME = "alice"
        const val OUR_DISPLAY_NAME = "Alice"
        const val OPPONENT = "Bob"
        const val SIDE_ID = "p1"
        const val OPPONENT_SIDE_ID = "p2"
        val GENGAR = PokemonDetails("Gengar", 50, Gender.Male)
        val PELIPPER = PokemonDetails("Pelipper", 50, Gender.Female)
        val GARCHOMP = PokemonDetails("Garchomp", 50, null)
        const val RAW_JSON = "{}"
        const val SOCKET_CLOSED = "socket closed"
        const val TIMER_ON_MESSAGE = "Battle timer is ON: inactive players will automatically lose when time's up."
        const val TIME_LEFT_MESSAGE = "Time left: 120 sec this turn | 240 sec total"
        const val OPPONENT_WARNING = "Bob has 60 seconds left."
        const val TIMER_OFF_MESSAGE = "Battle timer is now OFF."
        const val ROOM_GONE = "The room does not exist."
        const val MOVE_1_CHOICE = "move 1"
        const val INVERSE_RULE = "Inverse Mod: Weaknesses become resistances, while resistances and immunities become weaknesses."
        const val OTHER_RULE = "Species Clause: Limit one of each Pokémon"
        const val UNAVAILABLE_CHOICE = "[Unavailable choice] Can't move: Gengar's Focus Blast is disabled"
        const val CANT_UNDO = "[Invalid choice] Can't undo: A trapping/disabling effect would cause undo to leak information"
        const val TOO_LATE_TO_CANCEL = "[Invalid choice] Sorry, too late to cancel; the next turn has already started"
        const val ROOM_ERROR = "You can't chat in this battle."
        const val AUTO_TIE_WARNING = "You will auto-tie if you don't end the game in 10 turns."
        val FOCUS_BLAST_DISABLED = ActivePokemon(listOf(MoveSlot("Focus Blast", "focusblast", disabled = MoveDisabled.Disabled(null))))
        const val INVALID_CHOICE = "[Invalid choice] Can't move: Gengar's Shadow Ball is disabled"
    }
}
