package com.example.thorshowdown.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.thorshowdown.ui.BattleMenuFixtures.AIMED_MOVE
import com.example.thorshowdown.ui.BattleMenuFixtures.AUTO_TIE_WARNING
import com.example.thorshowdown.ui.BattleMenuFixtures.COMMANDING_FOE
import com.example.thorshowdown.ui.BattleMenuFixtures.FAINTED_ALLY
import com.example.thorshowdown.ui.BattleMenuFixtures.LEFT_FOE
import com.example.thorshowdown.ui.BattleMenuFixtures.LONG_TEXT
import com.example.thorshowdown.ui.BattleMenuFixtures.MOVES
import com.example.thorshowdown.ui.BattleMenuFixtures.SECOND_SPECIES
import com.example.thorshowdown.ui.BattleMenuFixtures.SHORT_ERROR
import com.example.thorshowdown.ui.BattleMenuFixtures.SHORT_NOTICE
import com.example.thorshowdown.ui.BattleMenuFixtures.SmallBottomScreen
import com.example.thorshowdown.ui.BattleMenuFixtures.TURN_SECONDS
import com.example.thorshowdown.ui.BattleMenuFixtures.doubles
import com.example.thorshowdown.ui.BattleMenuFixtures.notice
import com.example.thorshowdown.ui.BattleMenuFixtures.runningTimer
import com.example.thorshowdown.ui.BattleMenuFixtures.singles
import com.example.thorshowdown.ui.BattleMenuFixtures.waiting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The battle menu stays readable however little height the notice banner, the error line and the countdown
 * leave it (#49, amendment 1): tiles and target buttons keep the height of their text, and what doesn't fit
 * scrolls between the fixed header and footer. Drawn at the size of the emulator's smaller second display.
 */
@RunWith(AndroidJUnit4::class)
class BattleScreenLayoutTest {
    @get:Rule val compose = createComposeRule()

    private var screen by mutableStateOf(BottomUiState())
    private var fontScale by mutableFloatStateOf(1f)
    private lateinit var inputModes: InputModeManager

    @Test
    fun BattleScreen_NoMessages_NothingScrollsAndTilesFillTheSpace() {
        showScreen()
        listOf(singles(), doubles()).forEach { battle ->
            show(battle)

            assertEquals(0f, scrollRange(TestTags.BATTLE_SCROLL_AREA).maxValue())
            assertTilesEquallyTall()
            // A button's place in the layout is its touch target, a little taller than what's drawn.
            val party = compose.onNodeWithTag(TestTags.BATTLE_PARTY).fetchSemanticsNode().touchBoundsInRoot
            val gap = party.top - boundsOf(TestTags.move(MOVES)).bottom
            assertEquals(px(ITEM_SPACING), gap, ONE_PIXEL)
        }
    }

    @Test
    fun MoveTiles_EveryBannerAndErrorLength_StayReadable() {
        showScreen()
        for (menu in MENUS) {
            for (banner in LENGTHS_OF_NOTICE) {
                for (error in LENGTHS_OF_ERROR) {
                    show(menu(error, null), banner)
                    assertTilesReadable()
                }
            }
        }
    }

    @Test
    fun MoveTiles_ShortMessagesWarningAndCountdown_StayReadableAndTheWarningScrolls() {
        showScreen()
        MENUS.forEach { menu ->
            show(menu("$AUTO_TIE_WARNING\n$SHORT_ERROR", runningTimer()), SHORT_NOTICE)
            val before = boundsOf(TestTags.BATTLE_ERROR).top

            assertTilesReadable()

            val moved = before - boundsOf(TestTags.BATTLE_ERROR).top
            assertEquals(scrollRange(TestTags.BATTLE_SCROLL_AREA).value(), moved, ONE_PIXEL)
            assertTrue(moved > 0f)
        }
    }

    @Test
    fun MoveTiles_LongBannerErrorAndCountdown_EveryLineFitsInTheArea() {
        showScreen()
        MENUS.forEach { menu ->
            show(menu(LONG_TEXT, runningTimer()), LONG_TEXT)
            assertTilesReadable(wholeTile = false)
        }
    }

    @Test
    fun TargetPicker_LongBannerAndError_EveryButtonStaysReadable() {
        showScreen()
        listOf(null, runningTimer()).forEach { timer ->
            showTargetPicker(timer)

            assertFixedPartsStay(TestTags.BATTLE_TARGET_CANCEL) {
                TARGETS.forEach { tag ->
                    assertTextInside(tag, clearance = 0f)
                    compose.onNodeWithTag(tag).performScrollTo()
                    assertInsideArea(tag, boundsOf(tag))
                }
            }
        }
    }

    @Test
    fun WaitingMenu_LongBannerErrorAndCountdown_CancelAndTilesCanBeReached() {
        showScreen()
        MENUS.forEach { menu ->
            show(menu(LONG_TEXT, runningTimer()).waiting(), LONG_TEXT)

            compose.onNodeWithTag(TestTags.BATTLE_UNDO).performScrollTo().assertIsDisplayed()
            assertTilesReadable(wholeTile = false)
        }
    }

    @Test
    fun MoveTiles_LargerSystemFonts_NoLineIsCutOff() {
        showScreen()
        for (scale in LARGER_FONTS) {
            for (menu in MENUS) {
                for (timer in listOf(null, runningTimer())) {
                    fontScale = scale
                    show(menu(LONG_TEXT, timer), LONG_TEXT)

                    TILES.forEach { assertTextInside(it, px(TILE_PADDING)) }
                    assertTilesEquallyTall()
                    assertFixedPartsStay(TestTags.BATTLE_PARTY, TestTags.BATTLE_FORFEIT) { assertEveryLineCanBeScrolledTo(TILES) }
                }
            }
        }
    }

    @Test
    fun TargetPicker_LargerSystemFonts_NoLineIsCutOff() {
        showScreen()
        for (scale in LARGER_FONTS) {
            for (timer in listOf(null, runningTimer())) {
                fontScale = scale
                showTargetPicker(timer)

                TARGETS.forEach { assertTextInside(it, clearance = 0f) }
                assertFixedPartsStay(TestTags.BATTLE_TARGET_CANCEL) { assertEveryLineCanBeScrolledTo(TARGETS) }
            }
        }
    }

    @Test
    fun LongError_SwipedPastItsEnd_ScrollsTheArea() {
        showScreen()
        show(doubles(LONG_TEXT, runningTimer()), LONG_TEXT)
        scrollBy(TestTags.BATTLE_ERROR, scrollRange(TestTags.BATTLE_ERROR).maxValue())
        assertEquals(0f, scrollRange(TestTags.BATTLE_SCROLL_AREA).value())

        dragUp(TestTags.BATTLE_ERROR)

        assertTrue(scrollRange(TestTags.BATTLE_SCROLL_AREA).value() > 0f)
    }

    @Test
    fun ScrollArea_MoveChosenByTouchWhileScrolled_ShowsTheNextSlotsPrompt() {
        showScreen()
        show(doubles(SHORT_ERROR, runningTimer()), LONG_TEXT)

        compose.onNodeWithTag(TestTags.move(MOVES)).performScrollTo().performClick()

        compose.onNodeWithText(SECOND_SPECIES, substring = true).assertIsDisplayed()
        assertEquals(0f, scrollRange(TestTags.BATTLE_SCROLL_AREA).value())
    }

    @Test
    fun ScrollArea_PickerOpenedByTouchWhileScrolled_StartsAtItsTop() {
        showScreen()
        show(doubles(timer = runningTimer()), LONG_TEXT)

        compose.onNodeWithTag(TestTags.move(AIMED_MOVE)).performScrollTo().performClick()

        compose.onNodeWithTag(TestTags.BATTLE_TARGET_PICKER).assertIsDisplayed()

        show(doubles(LONG_TEXT, runningTimer()).copy(turn = 2), LONG_TEXT)
        compose.onNodeWithTag(TestTags.move(AIMED_MOVE)).performScrollTo().performClick()

        assertInsideArea(TestTags.BATTLE_ERROR, boundsOf(TestTags.BATTLE_ERROR))
    }

    @Test
    fun ScrollArea_MoveChosenWithButtonsWhileScrolled_KeepsTheFocusedTileInView() {
        showScreen()
        show(doubles(SHORT_ERROR, runningTimer()), LONG_TEXT)
        useButtons()
        val tile = compose.onNodeWithTag(TestTags.move(MOVES)).requestFocus()

        tile.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        compose.onNodeWithTag(TestTags.BATTLE_SLOT_BACK).assertExists()
        tile.assertIsFocused()
        assertTextInsideArea(TestTags.move(MOVES))
    }

    @Test
    fun NewMessage_ScrolledByTouch_ShowsItsFirstLineAtTheTop() {
        showScreen()
        menusInEachState.forEach { (name, open) ->
            listOf(AUTO_TIE_WARNING, LONG_TEXT).forEach { message ->
                open()
                scrollToEnd()

                setError(message)
                assertErrorAtTheTop(name)

                scrollToEnd()
                setError("$message\n$SHORT_ERROR")
                assertErrorAtTheTop("$name, refused choice added")

                setError(null)
                scrollToEnd()
                setError(message)
                assertErrorAtTheTop("$name, same text after it was cleared")
                if (name == PICKER) compose.onNodeWithTag(TestTags.BATTLE_TARGET_PICKER).assertExists()
            }
        }
    }

    @Test
    fun NewMessage_WarningAddedToARefusedChoice_ShowsIt() {
        showScreen()
        menusInEachState.forEach { (name, open) ->
            open()
            setError(SHORT_ERROR)
            scrollToEnd()

            setError("$AUTO_TIE_WARNING\n$SHORT_ERROR")

            assertErrorAtTheTop(name)
        }
    }

    @Test
    fun OldMessage_SentAgainOrPartlyCleared_LeavesTheAreaWhereItIs() {
        showScreen()
        menusInEachState.forEach { (name, open) ->
            open()
            setError("$AUTO_TIE_WARNING\n$SHORT_ERROR")
            scrollToEnd()
            val end = areaScroll()
            assertTrue(name, end > 0f)

            // A new object with the same text, as the server's next line would make.
            update { it.copy(battle = it.battle?.copy(title = "again")) }
            assertEquals(name, end, areaScroll())

            setError(SHORT_ERROR)
            assertEquals(name, scrollRange(TestTags.BATTLE_SCROLL_AREA).maxValue(), areaScroll())
        }
    }

    @Test
    fun NewMessage_ArrivesDuringADrag_IsShownAfterTheFingerLifts() {
        showScreen()
        openMoves()
        val area = compose.onNodeWithTag(TestTags.BATTLE_SCROLL_AREA)
        // Fast, so the area would keep sliding once the finger lifts.
        area.performTouchInput {
            down(Offset(centerX, bottom - 1f))
            repeat(DRAG_STEPS) { moveBy(Offset(0f, -height / 4f), DRAG_STEP_MILLIS) }
        }
        val dragged = areaScroll()
        assertTrue(dragged > 0f)

        setError(AUTO_TIE_WARNING)
        assertTrue("The area was taken from under the finger", areaScroll() >= dragged)
        area.performTouchInput { up() }
        compose.waitForIdle()

        assertErrorAtTheTop("after a drag")
    }

    @Test
    fun NoticeBanner_AppearsWhileScrolledByTouch_LeavesTheAreaWhereItIs() {
        showScreen()
        show(doubles(LONG_TEXT, runningTimer()), notice = null)
        scrollBy(TestTags.BATTLE_SCROLL_AREA, scrollRange(TestTags.BATTLE_SCROLL_AREA).maxValue() / 2)
        val before = areaScroll()
        assertTrue(before > 0f)

        listOf("appeared" to SHORT_NOTICE, "grew" to LONG_TEXT, "went away" to null).forEach { (change, text) ->
            update { it.copy(notice = text?.let(::notice)) }
            assertEquals("The banner $change", before, areaScroll(), ONE_PIXEL)
        }
    }

    @Test
    fun Countdown_PanelsOpenedAndClosed_NeverGainsTime() {
        showScreen()
        show(doubles(timer = runningTimer()))
        compose.mainClock.advanceTimeBy(FIVE_SECONDS_MILLIS)
        var left = secondsLeft()
        assertEquals(TURN_SECONDS - 5, left)

        val panels =
            listOf(
                TestTags.BATTLE_PARTY to TestTags.BATTLE_BACK,
                TestTags.BATTLE_LOG to TestTags.BATTLE_BACK,
                TestTags.move(AIMED_MOVE) to TestTags.BATTLE_TARGET_CANCEL,
            )
        panels.flatMap { it.toList() }.forEach { tag ->
            compose.onNodeWithTag(tag).performClick()
            assertTrue("The countdown went up at $tag", secondsLeft() <= left)
            left = secondsLeft()
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun showScreen() {
        compose.setContent {
            inputModes = LocalInputModeManager.current
            SmallBottomScreen(screen, fontScale)
        }
    }

    /** Shows [battle] as a new battle would open: any panel or picker left open is closed first. */
    private fun show(
        battle: BattleUiState,
        notice: String? = null,
    ) {
        compose.runOnUiThread { screen = BottomUiState() }
        compose.waitForIdle()
        compose.runOnUiThread { screen = BottomUiState(battle = battle, notice = notice?.let { notice(it) }) }
        compose.waitForIdle()
    }

    /** Changes what's shown in place, as the server's next line would. */
    private fun update(change: (BottomUiState) -> BottomUiState) {
        compose.runOnUiThread { screen = change(screen) }
        compose.waitForIdle()
    }

    private fun setError(error: String?) = update { it.copy(battle = it.battle?.copy(error = error)) }

    private val menusInEachState = listOf("moves" to ::openMoves, PICKER to ::openPicker, "waiting" to ::openWaiting)

    private fun openMoves() = show(doubles(timer = runningTimer()), LONG_TEXT)

    private fun openPicker() {
        show(doubles(timer = runningTimer()).copy(turn = ++turn), LONG_TEXT)
        compose.onNodeWithTag(TestTags.move(AIMED_MOVE)).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun openWaiting() = show(doubles(timer = runningTimer()).waiting(), LONG_TEXT)

    private fun scrollToEnd() = scrollBy(TestTags.BATTLE_SCROLL_AREA, scrollRange(TestTags.BATTLE_SCROLL_AREA).run { maxValue() - value() })

    private fun areaScroll(): Float = scrollRange(TestTags.BATTLE_SCROLL_AREA).value()

    private fun assertErrorAtTheTop(case: String) {
        val firstLine = firstLineOf(TestTags.BATTLE_ERROR)
        assertEquals(case, boundsOf(TestTags.BATTLE_SCROLL_AREA).top, firstLine.top, ONE_PIXEL)
        assertInsideArea(case, firstLine)
    }

    /** Where the error's first line is drawn: its text is the tagged node itself. */
    private fun firstLineOf(tag: String): Rect {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        val box = node.unclipped()
        val scrolled =
            node.config
                .getOrNull(SemanticsProperties.VerticalScrollAxisRange)
                ?.value
                ?.invoke() ?: 0f
        val layout = node.layout()
        return Rect(box.left, box.top - scrolled, box.right, box.top - scrolled + layout.getLineBottom(0))
    }

    private fun showTargetPicker(timer: BattleTimer?) {
        // A turn of its own, so a picker left open by the last case isn't restored.
        show(doubles(LONG_TEXT, timer).copy(turn = ++turn), LONG_TEXT)
        compose.onNodeWithTag(TestTags.move(AIMED_MOVE)).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private var turn = 1

    private fun useButtons() = compose.runOnIdle { inputModes.requestInputMode(InputMode.Keyboard) }

    /**
     * Every line of every tile is whole, inside its tile and clear of its edge; rows are equally tall; each
     * tile (or only its text, unless [wholeTile]) can be scrolled into the area; and nothing fixed moves.
     */
    private fun assertTilesReadable(wholeTile: Boolean = true) {
        TILES.forEach { assertTextInside(it, px(TILE_PADDING)) }
        assertTilesEquallyTall()
        assertFixedPartsStay(TestTags.BATTLE_PARTY, TestTags.BATTLE_FORFEIT) {
            TILES.forEach { tag ->
                compose.onNodeWithTag(tag).performScrollTo()
                if (wholeTile) assertInsideArea(tag, boundsOf(tag)) else assertTextInsideArea(tag)
            }
        }
    }

    private fun assertTilesEquallyTall() {
        val heights = TILES.map { boundsOf(it).height }
        assertTrue("$heights", heights.max() - heights.min() <= ONE_PIXEL)
    }

    /** [footer], the header, and the countdown and Dismiss when there are any, show and don't move while [scroll] runs. */
    private fun assertFixedPartsStay(
        vararg footer: String,
        scroll: () -> Unit,
    ) {
        val fixed: List<SemanticsNodeInteraction> =
            (footer.toList() + TestTags.BATTLE_MENU).map { compose.onNodeWithTag(it) } +
                listOfNotNull(
                    screen.battle?.timer?.let { countdown() },
                    screen.notice?.let { compose.onNodeWithTag(TestTags.NOTICE_DISMISS) },
                )
        val before = fixed.map { it.assertIsDisplayed().unclipped() }
        scroll()
        assertEquals(before, fixed.map { it.assertIsDisplayed().unclipped() })
    }

    /** Every text in [tag] has its full height, at least [clearance] from the top and bottom of [tag]. */
    private fun assertTextInside(
        tag: String,
        clearance: Float,
    ) {
        val control = boundsOf(tag)
        textsIn(tag).forEach { text ->
            val box = text.unclipped()
            val needed = text.layout().multiParagraph.height
            assertTrue("$tag cuts a line to ${box.height} of $needed", box.height + ONE_PIXEL >= needed)
            assertTrue("$tag: $box is too close to the edge of $control", box.top - control.top + ONE_PIXEL >= clearance)
            assertTrue("$tag: $box is too close to the edge of $control", control.bottom - box.bottom + ONE_PIXEL >= clearance)
        }
    }

    private fun assertTextInsideArea(tag: String) = textsIn(tag).forEach { assertInsideArea(tag, it.unclipped()) }

    private fun assertInsideArea(
        what: String,
        box: Rect,
    ) {
        val area = boundsOf(TestTags.BATTLE_SCROLL_AREA)
        assertTrue("$what at $box isn't inside $area", box.top >= area.top - ONE_PIXEL && box.bottom <= area.bottom + ONE_PIXEL)
    }

    /**
     * Each line of [tags] is whole in the area once scrolled there, and dragging the area by touch goes all
     * the way from its top, above the first line, to its end, below the last.
     */
    private fun assertEveryLineCanBeScrolledTo(tags: List<String>) {
        tags.forEach { tag ->
            textsIn(tag).indices.forEach { text ->
                linesOf(tag, text).indices.forEach { line ->
                    scrollBy(TestTags.BATTLE_SCROLL_AREA, linesOf(tag, text)[line].top - boundsOf(TestTags.BATTLE_SCROLL_AREA).top)
                    assertInsideArea("$tag, text $text, line $line", linesOf(tag, text)[line])
                }
            }
        }
        scrollBy(TestTags.BATTLE_ERROR, scrollRange(TestTags.BATTLE_ERROR).maxValue())
        scrollBy(TestTags.BATTLE_SCROLL_AREA, -scrollRange(TestTags.BATTLE_SCROLL_AREA).value())
        repeat(MAX_DRAGS) { if (!isAtEnd()) dragUp(TestTags.BATTLE_SCROLL_AREA) }
        assertTrue("Touch doesn't reach the end", isAtEnd())
    }

    private fun isAtEnd(): Boolean = scrollRange(TestTags.BATTLE_SCROLL_AREA).let { it.value() >= it.maxValue() - ONE_PIXEL }

    /** Where each line of text number [text] in [tag] is drawn, including those of a label that wraps. */
    private fun linesOf(
        tag: String,
        text: Int,
    ): List<Rect> {
        val node = textsIn(tag)[text]
        val box = node.unclipped()
        val layout = node.layout()
        return List(layout.lineCount) { Rect(box.left, box.top + layout.getLineTop(it), box.right, box.top + layout.getLineBottom(it)) }
    }

    private fun scrollBy(
        tag: String,
        pixels: Float,
    ) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, pixels) }
        compose.waitForIdle()
    }

    /** A slow drag that moves [tag]'s content half its height, so nothing keeps sliding after it. */
    private fun dragUp(tag: String) {
        compose.onNodeWithTag(tag).performTouchInput {
            val distance = viewConfiguration.touchSlop + height / 2
            swipe(Offset(centerX, bottom - 1f), Offset(centerX, bottom - 1f - distance), DRAG_MILLIS)
        }
        compose.waitForIdle()
    }

    private fun countdown() = compose.onNodeWithText(COUNTDOWN_WORDS, substring = true)

    private fun secondsLeft(): Int {
        val text =
            countdown()
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .single()
                .text
        val (minutes, seconds) = checkNotNull(CLOCK.find(text)).destructured
        return minutes.toInt() * SECONDS_PER_MINUTE + seconds.toInt()
    }

    private fun scrollRange(tag: String) =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]

    private fun textsIn(tag: String): List<SemanticsNode> =
        compose
            .onAllNodes(hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filter { it.config.getOrNull(SemanticsProperties.Text) != null }
            .also { check(it.isNotEmpty()) }

    private fun SemanticsNode.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.runOnUiThread { config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) }
        return results.single()
    }

    private fun boundsOf(tag: String): Rect = compose.onNodeWithTag(tag).unclipped()

    private fun SemanticsNodeInteraction.unclipped(): Rect = fetchSemanticsNode().unclipped()

    private fun SemanticsNode.unclipped(): Rect = Rect(positionInRoot, Size(size.width.toFloat(), size.height.toFloat()))

    private fun px(length: Dp): Float = with(compose.density) { length.toPx() }

    private companion object {
        val ITEM_SPACING = 8.dp
        val TILE_PADDING = 4.dp
        const val ONE_PIXEL = 1f
        const val DRAG_MILLIS = 300L
        const val MAX_DRAGS = 30
        const val DRAG_STEPS = 4
        const val DRAG_STEP_MILLIS = 16L
        const val PICKER = "target picker"
        const val FIVE_SECONDS_MILLIS = 5_000L
        const val SECONDS_PER_MINUTE = 60
        const val COUNTDOWN_WORDS = "this turn"
        val CLOCK = Regex("""(\d+):(\d\d) this turn""")
        val LARGER_FONTS = listOf(1.3f, 2.0f)
        val TILES = (1..MOVES).map(TestTags::move)
        val TARGETS = listOf(LEFT_FOE, COMMANDING_FOE, FAINTED_ALLY).map(TestTags::target)
        val MENUS: List<(String?, BattleTimer?) -> BattleUiState> = listOf(::singles, ::doubles)
        val LENGTHS_OF_NOTICE = listOf(null, SHORT_NOTICE, LONG_TEXT)
        val LENGTHS_OF_ERROR = listOf(null, SHORT_ERROR, LONG_TEXT)
    }
}
