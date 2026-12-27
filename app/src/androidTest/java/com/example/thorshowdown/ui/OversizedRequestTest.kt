package com.example.thorshowdown.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.data.SessionManager
import com.example.thorshowdown.showdown.DefaultShowdownClient
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.ProtocolParser
import com.example.thorshowdown.showdown.ShowdownConfig
import com.example.thorshowdown.showdown.SlotChoice
import com.example.thorshowdown.showdown.TargetLoc
import com.example.thorshowdown.showdown.fakes.FakeLoginApi
import com.example.thorshowdown.showdown.fakes.FakeShowdownServer
import com.example.thorshowdown.ui.BattleMenuFixtures.SmallBottomScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * No text or list the server sends can make the battle menu's scroll area too tall or too wide to lay out
 * (#49), and what is sent back doesn't depend on what was cut. Every case goes from the raw protocol lines
 * through the parser, the session and [BattleUiState.from] to the real bottom screen.
 */
@RunWith(AndroidJUnit4::class)
class OversizedRequestTest {
    @get:Rule val compose = createComposeRule()

    private var screen by mutableStateOf(BottomUiState())
    private var fontScale by mutableFloatStateOf(1f)
    private val actions = mutableListOf<UserAction>()

    @Test
    fun BattleScreen_OversizedNamesEverywhere_ShowsEveryControlAndSendsTheRightTurn() {
        showScreen()
        forEachOversizedText { text ->
            show(doublesRequest(ourName = text, moveName = text, teraType = text), foeName = text)

            assertCanBeScrolledTo(TestTags.BATTLE_SLOT_PROMPT, TestTags.gimmick(Gimmick.Terastallize), TestTags.move(LAST_MOVE))
            press(TestTags.gimmick(Gimmick.Terastallize))
            press(TestTags.move(LAST_MOVE))
            assertCanBeScrolledTo(TestTags.BATTLE_TARGET_PICKER, *TARGETS.map(TestTags::target).toTypedArray())
            press(TestTags.target(RIGHT_FOE))
            assertCanBeScrolledTo(TestTags.BATTLE_SLOT_BACK, TestTags.move(LAST_MOVE))
            press(TestTags.move(1))
            press(TestTags.target(LEFT_FOE))

            val expected = listOf(SlotChoice.Move(LAST_MOVE, RIGHT_FOE, Gimmick.Terastallize), SlotChoice.Move(1, LEFT_FOE))
            assertEquals(UserAction.ChooseTurn(expected), actions.last())
        }
    }

    @Test
    fun BattleScreen_OversizedNamesWhileCommanding_ShowsTheNoteAndEveryTile() {
        showScreen()
        forEachOversizedText { text ->
            show(doublesRequest(ourName = text, moveName = text, teraType = text, commanding = true), foeName = text)

            assertCanBeScrolledTo(TestTags.BATTLE_COMMANDING, TestTags.move(LAST_MOVE))
        }
    }

    @Test
    fun BattleScreen_OversizedNamesWhileWaiting_ShowsEveryTile() {
        showScreen()
        forEachOversizedText { text ->
            show(
                doublesRequest(ourName = text, moveName = text, teraType = text),
                foeName = text,
                extraLines = "|sentchoice|move 1 +1, move 1 +1",
            )

            assertCanBeScrolledTo(TestTags.BATTLE_WAITING, TestTags.move(LAST_MOVE))
        }
    }

    @Test
    fun BattleScreen_OversizedErrorAndWarning_ShowsEveryTile() {
        showScreen()
        forEachOversizedText { text ->
            val oneLine = text.onOneProtocolLine()
            show(doublesRequest(), extraLines = "|error|[Invalid choice] $oneLine\n|bigerror|$oneLine")

            assertCanBeScrolledTo(TestTags.BATTLE_ERROR, TestTags.move(LAST_MOVE))
        }
    }

    @Test
    fun BattleScreen_ThousandsOfMoves_ShowsTheMostABattleAllowsAndSendsTheOnePicked() {
        showScreen()
        FONT_SCALES.forEach { scale ->
            fontScale = scale
            show(doublesRequest(moveCount = THOUSANDS_OF_MOVES))

            assertCanBeScrolledTo(TestTags.move(1), TestTags.move(MOST_MOVES))
            compose.onNodeWithTag(TestTags.move(MOST_MOVES + 1)).assertDoesNotExist()
            repeat(2) {
                press(TestTags.move(MOST_MOVES))
                press(TestTags.target(LEFT_FOE))
            }

            val pick = SlotChoice.Move(MOST_MOVES, LEFT_FOE)
            assertEquals(UserAction.ChooseTurn(listOf(pick, pick)), actions.last())
        }
    }

    @Test
    fun BattleScreen_TooManyPositionsToChooseFor_OffersNoMovesButPartyAndForfeit() {
        showScreen()
        TOO_MANY_POSITIONS.forEach { count ->
            show(requestFor(count, list = "active", entry = """{"moves":[${move(1, "Tackle")}]}"""))

            assertShown(TestTags.BATTLE_MENU, TestTags.BATTLE_PARTY, TestTags.BATTLE_FORFEIT)
            assertAbsent(TestTags.move(1), TestTags.BATTLE_SLOT_PROMPT, TestTags.BATTLE_MUST_SWITCH)
            press(TestTags.BATTLE_PARTY)
            assertBenchedPokemonCannotSwitchIn()
        }
        assertTrue("$actions", actions.isEmpty())
    }

    @Test
    fun BattleScreen_TooManyPositionsToSwitchFor_ShowsThePartyWithNothingToSwitchIn() {
        showScreen()
        TOO_MANY_POSITIONS.forEach { count ->
            show(requestFor(count, list = "forceSwitch", entry = "true"))

            assertShown(TestTags.BATTLE_MENU, TestTags.BATTLE_LOG, TestTags.BATTLE_MUST_SWITCH)
            assertAbsent(TestTags.BATTLE_PARTY, TestTags.BATTLE_FORFEIT, TestTags.BATTLE_PASS, TestTags.move(1))
            assertBenchedPokemonCannotSwitchIn()
        }
        assertTrue("$actions", actions.isEmpty())
    }

    private fun requestFor(
        positions: Int,
        list: String,
        entry: String,
    ) = """{"$list":[${List(positions) { entry }.joinToString(",")}],"side":${side(OUR_NAME)},"rqid":3}"""

    private fun assertBenchedPokemonCannotSwitchIn() {
        press(TestTags.partyMember(BENCHED))
        assertAbsent(TestTags.switchIn(BENCHED))
    }

    private fun assertShown(vararg tags: String) = tags.forEach { compose.onNodeWithTag(it).assertIsDisplayed() }

    private fun assertAbsent(vararg tags: String) = tags.forEach { compose.onNodeWithTag(it).assertDoesNotExist() }

    private fun forEachOversizedText(check: (String) -> Unit) =
        FONT_SCALES.forEach { scale ->
            fontScale = scale
            OVERSIZED_TEXTS.forEach(check)
        }

    private fun showScreen() = compose.setContent { SmallBottomScreen(screen, fontScale) { actions += it } }

    /** Shows the battle the server's lines make, as a new battle. */
    private fun show(
        request: String,
        foeName: String = "Garchomp",
        extraLines: String = "",
    ) {
        val foe = foeName.onOneProtocolLine()
        val lines =
            """
            |>$ROOM
            ||init|battle
            ||gen|9
            ||request|$request
            ||switch|p2a: One|$foe, L50|100/100
            ||switch|p2b: Two|$foe, L50|100/100
            ||turn|1
            """.trimMargin() + "\n" + extraLines
        val sessions = SessionManager(offlineClient())
        ProtocolParser.parse(lines).forEach(sessions::handle)
        val session =
            sessions.state.value.sessions
                .getValue(ROOM)
        compose.runOnUiThread { screen = BottomUiState() }
        compose.waitForIdle()
        compose.runOnUiThread { screen = BottomUiState(battle = BattleUiState.from(session)) }
        compose.waitForIdle()
    }

    /** Never connects: the lines go to the session straight from the parser. */
    private fun offlineClient() =
        DefaultShowdownClient(ShowdownConfig(), FakeShowdownServer(), FakeLoginApi(), CoroutineScope(Dispatchers.Unconfined))

    private fun doublesRequest(
        ourName: String = OUR_NAME,
        moveName: String = "Tackle",
        teraType: String? = null,
        moveCount: Int = LAST_MOVE,
        commanding: Boolean = false,
    ): String {
        val tera = teraType?.let { ""","canTerastallize":"${it.inJson()}"""" }.orEmpty()
        val active = """{"moves":[${(1..moveCount).joinToString(",") { move(it, moveName) }}]$tera}"""
        return """{"active":[$active,$active],"side":${side(ourName, commanding)},"rqid":3}"""
    }

    private fun move(
        number: Int,
        name: String,
    ) = """{"move":"${name.inJson()}","id":"move$number","pp":16,"maxpp":16,"target":"normal","disabled":false}"""

    private fun side(
        name: String,
        firstCommanding: Boolean = false,
    ): String {
        val details = """"details":"${name.inJson()}, L50","condition":"100/100""""
        return """{"name":"Alice","id":"p1","pokemon":[""" +
            """{"ident":"p1: One",$details,"active":true,"commanding":$firstCommanding},""" +
            """{"ident":"p1: Two",$details,"active":true},{"ident":"p1: Three",$details}]}"""
    }

    /** A line break can't be sent in a protocol line, but this character breaks one on screen just the same. */
    private fun String.onOneProtocolLine(): String = replace("\n", "\u2028")

    private fun String.inJson(): String = replace("\n", "\\n")

    private fun press(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun assertCanBeScrolledTo(vararg tags: String) {
        tags.forEach { compose.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
        val range =
            compose
                .onNodeWithTag(
                    TestTags.BATTLE_SCROLL_AREA,
                ).fetchSemanticsNode()
                .config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("The area is ${range.maxValue()} px longer than the screen", range.maxValue() < TALLEST_AREA_PIXELS)
    }

    private companion object {
        const val ROOM = "battle-gen9doubles-1"
        const val OUR_NAME = "Gholdengo"
        const val LAST_MOVE = 4

        /** The most moves the server lets a Pokémon have (`Max Move Count`). */
        const val MOST_MOVES = 24
        const val THOUSANDS = 14_000

        /** The one of our three that isn't on the field. */
        const val BENCHED = 3
        const val THOUSANDS_OF_MOVES = 4_000

        /** Compose can't lay out more than about 262,000 px. */
        const val TALLEST_AREA_PIXELS = 60_000f

        /** Just past the 3 of triples, and thousands. */
        val TOO_MANY_POSITIONS = listOf(4, THOUSANDS)
        val LEFT_FOE = TargetLoc.foe(2)
        val RIGHT_FOE = TargetLoc.foe(1)
        val TARGETS = listOf(LEFT_FOE, RIGHT_FOE, TargetLoc.ally(2))
        val FONT_SCALES = listOf(1f, 2f)

        /** Many lines, one endless word, and many words. */
        val OVERSIZED_TEXTS = listOf("A" + "\n".repeat(THOUSANDS) + "B", "W".repeat(60_000), "Wide ".repeat(THOUSANDS))
    }
}
