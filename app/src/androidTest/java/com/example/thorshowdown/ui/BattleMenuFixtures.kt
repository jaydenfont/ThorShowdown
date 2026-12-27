package com.example.thorshowdown.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.data.NoticeContent
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.data.types.Effectiveness
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.TargetLoc
import com.example.thorshowdown.showdown.TimeLeft
import com.example.thorshowdown.ui.theme.ThorShowdownTheme

/** Battle menus for the instrumented tests: every move has type data and a label, so every tile has four lines. */
internal object BattleMenuFixtures {
    const val MOVES = 4

    /** The only move that asks for a target in doubles; the others are used at once. */
    const val AIMED_MOVE = 1
    const val FIRST_SPECIES = "Gholdengo"
    const val SECOND_SPECIES = "Amoonguss"
    const val SHORT_ERROR = "[Unavailable choice] Can't move: Gengar's Focus Blast is disabled"
    const val AUTO_TIE_WARNING = "You will auto-tie if you don't end the game in 10 turns."
    const val SHORT_NOTICE = "The server is restarting soon."
    const val TURN_SECONDS = 150

    val LONG_TEXT = List(40) { "Line $it" }.joinToString("\n")
    val LEFT_FOE = TargetLoc(2)
    val COMMANDING_FOE = TargetLoc(1)
    val FAINTED_ALLY = TargetLoc(-2)

    private const val ROOM = "battle-1"
    private const val NOTICE_ID = 7L
    private val SCREEN_WIDTH = 496.dp
    private val SCREEN_HEIGHT = 408.dp
    private val MOVE_NAMES = listOf("Shadow Ball", "Sludge Wave", "Focus Blast", "Make It Rain")
    private val TERA = GimmickOption(Gimmick.Terastallize, teraType = "Ghost")

    fun singles(
        error: String? = null,
        timer: BattleTimer? = null,
    ): BattleUiState = battle(listOf(slot(position = 1, FIRST_SPECIES, doubles = false)), error, timer)

    fun doubles(
        error: String? = null,
        timer: BattleTimer? = null,
    ): BattleUiState =
        battle(listOf(slot(position = 1, FIRST_SPECIES, doubles = true), slot(position = 2, SECOND_SPECIES, doubles = true)), error, timer)

    /** This menu after a choice was sent: its tiles greyed out, with Cancel choice. */
    fun BattleUiState.waiting(): BattleUiState =
        copy(
            phase = BattlePhase.Waiting,
            canUndo = true,
            slots = slots.map { slot -> slot.copy(moves = slot.moves.map { it.copy(enabled = false) }, gimmicks = emptyList()) },
        )

    fun runningTimer() = BattleTimer(TimeLeft(TURN_SECONDS, TURN_SECONDS), ticking = true)

    fun notice(text: String) = NoticeUi(NOTICE_ID, NoticeContent.FromServer(text), more = 0)

    private fun battle(
        slots: List<SlotUi>,
        error: String?,
        timer: BattleTimer?,
    ) = BattleUiState(
        roomId = ROOM,
        title = "qa-player vs. qa-opponent",
        turn = 1,
        phase = BattlePhase.Choose,
        slots = slots,
        party = emptyList(),
        canUndo = false,
        canStartTimer = timer == null,
        timer = timer,
        result = null,
        error = error,
        log = emptyList(),
    )

    private fun slot(
        position: Int,
        species: String,
        doubles: Boolean,
    ) = SlotUi(
        position = position,
        species = species,
        mode = SlotMode.Choose,
        moves = List(MOVES) { index -> move(index + 1, doubles) },
        gimmicks = listOf(TERA),
        canSwitch = true,
    )

    private fun move(
        slot: Int,
        doubles: Boolean,
    ) = MoveButton(
        slot = slot,
        name = MOVE_NAMES[slot - 1],
        pp = 16,
        maxPp = 16,
        enabled = true,
        info = MoveInfo(MOVE_NAMES[slot - 1], "Ghost", "Special", 80, 100, 0, "Damages the target."),
        targets = if (doubles && slot == AIMED_MOVE) targets() else emptyList(),
        foes = (if (doubles) listOf(1, 2) else listOf(1)).map { FoeEffectiveness(it, Effectiveness.Multiplier(-1)) },
    )

    /** A foe on the left, a commanding foe (the longest label) on the right, and a fainted ally. */
    private fun targets() =
        listOf(
            TargetOption(LEFT_FOE, "Garchomp", TargetSide.Foe, column = 1, enabled = true, effectiveness = Effectiveness.Multiplier(-1)),
            TargetOption(COMMANDING_FOE, "Tatsugiri-Droopy", TargetSide.Foe, column = 2, enabled = true, commanding = true),
            TargetOption(FAINTED_ALLY, SECOND_SPECIES, TargetSide.Ally, column = 2, enabled = false),
        )

    /** The real bottom screen at the size of the emulator's smaller second display, with system fonts scaled by [fontScale]. */
    @Composable
    fun SmallBottomScreen(
        state: BottomUiState,
        fontScale: Float = 1f,
        onAction: (UserAction) -> Unit = {},
    ) {
        ThorShowdownTheme {
            Box(Modifier.size(SCREEN_WIDTH, SCREEN_HEIGHT)) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    BottomScreen(state, onAction)
                }
            }
        }
    }
}
