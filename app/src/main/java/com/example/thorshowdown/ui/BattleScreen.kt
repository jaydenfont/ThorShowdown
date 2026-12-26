package com.example.thorshowdown.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.thorshowdown.R
import com.example.thorshowdown.data.BattleResult
import com.example.thorshowdown.data.moves.MoveInfo
import com.example.thorshowdown.showdown.Gimmick
import com.example.thorshowdown.showdown.GimmickOption
import com.example.thorshowdown.showdown.SlotChoice
import com.example.thorshowdown.showdown.Status
import com.example.thorshowdown.showdown.TargetLoc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

private val SCREEN_PADDING = 12.dp
private val ITEM_SPACING = 8.dp
private val CARD_PADDING = 8.dp
private val MAX_ERROR_HEIGHT = 96.dp

/** Above and below a move tile's lines, however little height there is. */
private val TILE_PADDING = 4.dp
private const val MOVES_PER_ROW = 2
private const val MOVE_LIST_SEPARATOR = ", "
private val TICK = 1.seconds
private const val LOW_TIME_SECONDS = 30
private const val SECONDS_PER_MINUTE = 60
private const val CLOCK_FORMAT = "%d:%02d"
private const val DISABLED_ALPHA = 0.6f

/** In doubles, the target column on the player's left. */
internal const val LEFT_COLUMN = 1

/** What the battle menu shows below its header. */
private enum class BattlePanel { Log, TeamPreview, Finished, MustSwitch, Party, Moves }

private fun panelOf(
    state: BattleUiState,
    showingLog: Boolean,
    showingParty: Boolean,
): BattlePanel =
    when {
        showingLog -> BattlePanel.Log
        state.teamPreview != null -> BattlePanel.TeamPreview
        state.phase == BattlePhase.Finished -> BattlePanel.Finished
        state.phase == BattlePhase.MustSwitch -> BattlePanel.MustSwitch
        showingParty -> BattlePanel.Party
        else -> BattlePanel.Moves
    }

/**
 * Bottom-screen battle menu (#7, functional pass): moves, Tera, party, switching, undo, forfeit. The header
 * and the countdown stay put; the moves scroll under them, with the error, when they don't fit ([ScrollArea]).
 */
@Composable
fun BattleScreen(
    state: BattleUiState,
    onAction: (UserAction) -> Unit,
) {
    var showingParty by rememberSaveable(state.roomId) { mutableStateOf(false) }
    var showingLog by rememberSaveable(state.roomId) { mutableStateOf(false) }
    var confirmingForfeit by rememberSaveable(state.roomId) { mutableStateOf(false) }
    var describedSlot by rememberSaveable(state.roomId) { mutableStateOf<Int?>(null) }
    val bench =
        remember(state.party) {
            state.party
                .filter { it.canSwitchIn }
                .map { it.slot }
                .toSet()
        }
    // A new request (or the phase changing, e.g. after Cancel choice) starts the turn over.
    var draft by remember(state.roomId, state.phase, state.slots, bench) { mutableStateOf(TurnDraft.start(state.slots, bench)) }
    val pick: (SlotChoice) -> Unit = { choice ->
        // Each pick moves on to the next slot's moves, not the party; the last one sends the turn.
        showingParty = false
        val next = draft.pick(choice)
        draft =
            if (next.isComplete) {
                onAction(UserAction.ChooseTurn(next.picks))
                TurnDraft.start(state.slots, bench)
            } else {
                next
            }
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val shownSlot = if (state.phase == BattlePhase.Waiting) state.slots.firstOrNull() else draft.current

    DialogHost {
        Column(
            modifier = Modifier.fillMaxSize().behindDialogs().padding(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING),
        ) {
            Header(
                state,
                onStartTimer = { onAction(UserAction.StartTimer) },
                onShowLog = { showingLog = true },
                onShowMenu = { onAction(UserAction.OpenMenu) },
                // Text above the first control can't take focus, so going past it shows it.
                modifier = Modifier.onFocusEntered { scope.launch { scroll.animateScrollTo(0) } },
            )
            state.timer?.let { TimerCountdown(it, turn = state.turn) }
            val panel = panelOf(state, showingLog, showingParty)
            if (panel != BattlePanel.Moves) state.error?.let { ErrorText(it, MAX_ERROR_HEIGHT) }
            when (panel) {
                BattlePanel.Log -> LogPanel(state.log, onBack = { showingLog = false })
                BattlePanel.TeamPreview -> state.teamPreview?.let { TeamPreviewPanel(state, it, onAction) }
                BattlePanel.Finished -> Finished(state, onAction)
                BattlePanel.MustSwitch -> MustSwitch(state, draft, onPick = pick, onBack = { draft = draft.back() })
                BattlePanel.Party ->
                    PartyPanel(
                        // In doubles, name who would be switched out.
                        replacing = draft.current?.species?.takeIf { state.slots.size > 1 },
                        party = state.party,
                        canSwitchIn = draft::canSwitchIn,
                        onSwitchIn = { slot -> pick(SlotChoice.Switch(slot)) },
                        onBack = { showingParty = false },
                    )
                BattlePanel.Moves ->
                    ChooseOrWait(
                        state = state,
                        slot = shownSlot,
                        draft = draft,
                        scroll = scroll,
                        onAction = onAction,
                        onPick = pick,
                        onBack = { draft = draft.back() },
                        onShowParty = { showingParty = true },
                        onForfeit = { confirmingForfeit = true },
                        onDescribe = { slot -> describedSlot = slot },
                    )
            }
        }

        shownSlot?.moves?.firstOrNull { it.slot == describedSlot }?.let { MoveInfoDialog(it, onDismiss = { describedSlot = null }) }
        if (confirmingForfeit) {
            ForfeitDialog(
                onConfirm = {
                    confirmingForfeit = false
                    onAction(UserAction.Forfeit)
                },
                onDismiss = { confirmingForfeit = false },
            )
        }
    }
}

/** Scrolls beyond [maxHeight], by touch and with the D-pad, so long server text can't push the controls off (#11). */
@Composable
private fun ErrorText(
    text: String,
    maxHeight: Dp,
) {
    // Keyed, so a new error starts at its top.
    key(text) {
        val scroll = rememberScrollState()
        val scrolls = scroll.canScrollForward || scroll.canScrollBackward
        Text(
            text,
            color = MaterialTheme.colorScheme.error,
            modifier =
                Modifier
                    .heightIn(max = maxHeight)
                    .testTag(TestTags.BATTLE_ERROR)
                    // Text that fits needs no stop on the D-pad's way to the moves.
                    .then(if (scrolls) Modifier.keyScrollable(scroll) else Modifier)
                    .verticalScroll(scroll),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Header(
    state: BattleUiState,
    onStartTimer: () -> Unit,
    onShowLog: () -> Unit,
    onShowMenu: () -> Unit,
    modifier: Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            state.title ?: stringResource(R.string.battle_untitled),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = onShowMenu, modifier = Modifier.testTag(TestTags.BATTLE_MENU).focusRing()) {
            Text(stringResource(R.string.battle_menu))
        }
        TextButton(
            onClick = onShowLog,
            modifier = Modifier.testTag(TestTags.BATTLE_LOG).focusRing(),
        ) { Text(stringResource(R.string.battle_log)) }
        if (state.canStartTimer) {
            TextButton(onClick = onStartTimer, modifier = Modifier.focusRing()) { Text(stringResource(R.string.battle_start_timer)) }
        }
        if (state.turn > 0) Text(stringResource(R.string.battle_turn, state.turn), style = MaterialTheme.typography.titleSmall)
    }
}

/**
 * Fills the height it's given, and scrolls when [content] needs more. The content is measured by its
 * intrinsic height, so nothing lazy, and no `BoxWithConstraints`, may go inside. [content] gets the area's height.
 */
@Composable
private fun ColumnScope.ScrollArea(
    state: ScrollState,
    modifier: Modifier,
    content: @Composable ColumnScope.(areaHeight: Dp) -> Unit,
) {
    BoxWithConstraints(modifier.weight(1f)) {
        val areaHeight = maxHeight
        Column(
            modifier =
                Modifier
                    .testTag(TestTags.BATTLE_SCROLL_AREA)
                    .verticalScroll(state)
                    .remembersFocusBehindDialogs()
                    // At least the space there is, which the weights inside share out, or what the content needs.
                    .heightIn(min = areaHeight)
                    .height(IntrinsicSize.Min),
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING),
        ) { content(areaHeight) }
    }
}

/**
 * The moves of [slot] (the slot being decided, or while waiting the first one, greyed out). In doubles a
 * prompt names whose move it is, Back returns to the previous slot, and a move that needs a target
 * opens the target picker in place of the moves. Everything but the buttons at the bottom is in a [ScrollArea],
 * which starts at its top for each new decision.
 */
@Composable
private fun ColumnScope.ChooseOrWait(
    state: BattleUiState,
    slot: SlotUi?,
    draft: TurnDraft,
    scroll: ScrollState,
    onAction: (UserAction) -> Unit,
    onPick: (SlotChoice) -> Unit,
    onBack: () -> Unit,
    onShowParty: () -> Unit,
    onForfeit: () -> Unit,
    onDescribe: (slot: Int) -> Unit,
) {
    // A gimmick applies to this slot's next move only, so the pick resets every turn and every slot.
    var gimmick by rememberSaveable(state.roomId, state.turn, slot?.position) { mutableStateOf<Gimmick?>(null) }
    var aimingSlot by rememberSaveable(state.roomId, state.turn, slot?.position) { mutableStateOf<Int?>(null) }
    val choosing = state.phase == BattlePhase.Choose && slot != null
    val gimmicks = draft.gimmicks.takeIf { choosing }.orEmpty()
    val usedGimmick = gimmick?.takeIf { picked -> gimmicks.any { it.gimmick == picked } }
    val moves = slot?.movesWith(usedGimmick).orEmpty()
    val useMove: (MoveButton, TargetLoc?) -> Unit = { move, target ->
        aimingSlot = null
        onPick(SlotChoice.Move(move.slot, target, gimmick = usedGimmick))
    }

    val aimed = moves.firstOrNull { it.slot == aimingSlot }
    val scope = rememberCoroutineScope()
    val decision = Decision(state.roomId, state.turn, state.phase, slot?.position, aiming = aimed != null)
    var areaHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(decision) { if (!areaHasFocus) scroll.scrollTo(0) }
    ScrollArea(scroll, Modifier.onFocusChanged { areaHasFocus = it.hasFocus }) { areaHeight ->
        state.error?.let { ErrorText(it, maxHeight = minOf(MAX_ERROR_HEIGHT, areaHeight)) }
        if (state.phase == BattlePhase.Waiting) WaitingStatus(state, onAction)
        if (choosing && state.slots.size > 1) {
            // While aiming, the picker's own Back is the way out, so the slot's Back isn't offered too.
            val canGoBack = draft.canGoBack && aimed == null
            SlotHeader(stringResource(R.string.battle_slot_prompt, slot.species), canGoBack, onBack, TestTags.BATTLE_SLOT_PROMPT)
            CommandingNote(state.slots, slot)
        }
        if (aimed != null) {
            TargetPicker(aimed, onTarget = { target -> useMove(aimed, target) })
        } else {
            GimmickChips(gimmicks, picked = gimmick, onPick = { gimmick = it })
            MoveGrid(
                moves = moves,
                doubles = state.slots.size > 1,
                modifier = Modifier.weight(1f),
                decision = decision,
                onChoose = { moveSlot ->
                    val move = moves.firstOrNull { it.slot == moveSlot }
                    when {
                        move == null -> Unit
                        move.targets.isEmpty() -> useMove(move, null)
                        else -> aimingSlot = moveSlot
                    }
                },
                onDescribe = onDescribe,
            )
        }
    }
    // As in the header: what's below the last control, such as a greyed-out target, shows on the way out.
    Box(Modifier.onFocusEntered { scope.launch { scroll.animateScrollTo(scroll.maxValue) } }) {
        if (aimed != null) {
            BackButton(onBack = { aimingSlot = null }, testTag = TestTags.BATTLE_TARGET_CANCEL)
        } else {
            PartyAndForfeit(onShowParty, onForfeit)
        }
    }
}

/** What the player is deciding; when it changes, the [ScrollArea] starts over. */
private data class Decision(
    val roomId: String,
    val turn: Int,
    val phase: BattlePhase,
    val position: Int?,
    val aiming: Boolean,
)

/** Calls [onEntered] when one of the controls inside takes focus from outside, not when it moves between them. */
private fun Modifier.onFocusEntered(onEntered: () -> Unit): Modifier = onFocusChanged { if (it.hasFocus) onEntered() }

/** Why our commanding Tatsugiri never gets a turn to choose: it passes on its own while [choosing] decides. */
@Composable
private fun CommandingNote(
    slots: List<SlotUi>,
    choosing: SlotUi,
) {
    val commander = slots.firstOrNull { it.commanding && it.position != choosing.position } ?: return
    Text(
        stringResource(R.string.battle_commanding, commander.species, choosing.species),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag(TestTags.BATTLE_COMMANDING),
    )
}

@Composable
private fun PartyAndForfeit(
    onShowParty: () -> Unit,
    onForfeit: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
        OutlinedButton(onClick = onShowParty, modifier = Modifier.weight(1f).testTag(TestTags.BATTLE_PARTY).focusRing()) {
            Text(stringResource(R.string.battle_party))
        }
        OutlinedButton(onClick = onForfeit, modifier = Modifier.weight(1f).testTag(TestTags.BATTLE_FORFEIT).focusRing()) {
            Text(stringResource(R.string.battle_forfeit))
        }
    }
}

/** One chip per gimmick the slot may use; at most one is picked, and tapping it again clears it. */
@Composable
private fun GimmickChips(
    gimmicks: List<GimmickOption>,
    picked: Gimmick?,
    onPick: (Gimmick?) -> Unit,
) {
    if (gimmicks.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
        gimmicks.forEach { option ->
            val selected = option.gimmick == picked
            FilterChip(
                selected = selected,
                onClick = { onPick(if (selected) null else option.gimmick) },
                label = { Text(gimmickLabel(option)) },
                modifier = Modifier.testTag(TestTags.gimmick(option.gimmick)).focusRing(FilterChipDefaults.shape),
            )
        }
    }
}

@Composable
private fun gimmickLabel(option: GimmickOption): String =
    when (option.gimmick) {
        Gimmick.MegaEvolve -> stringResource(R.string.battle_mega_evolve)
        Gimmick.UltraBurst -> stringResource(R.string.battle_ultra_burst)
        Gimmick.Terastallize -> stringResource(R.string.battle_terastallize, option.teraType.orEmpty())
    }

@Composable
internal fun WaitingStatus(
    state: BattleUiState,
    onAction: (UserAction) -> Unit,
) {
    Row(
        modifier = Modifier.testTag(TestTags.BATTLE_WAITING),
        horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator()
        val noMoves = state.slots.all { it.moves.isEmpty() }
        val waitingFor = if (noMoves && state.teamPreview == null) R.string.battle_starting else R.string.battle_waiting
        Text(stringResource(waitingFor), modifier = Modifier.weight(1f))
        if (state.canUndo) {
            TextButton(onClick = { onAction(UserAction.UndoChoice) }, modifier = Modifier.testTag(TestTags.BATTLE_UNDO).focusRing()) {
                Text(stringResource(R.string.battle_undo))
            }
        }
    }
}

@Composable
private fun MoveGrid(
    moves: List<MoveButton>,
    doubles: Boolean,
    modifier: Modifier,
    decision: Decision,
    onChoose: (slot: Int) -> Unit,
    onDescribe: (slot: Int) -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
        moves.chunked(MOVES_PER_ROW).forEach { row ->
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                row.forEach { move ->
                    MoveTile(
                        move = move,
                        doubles = doubles,
                        modifier = Modifier.weight(1f).fillMaxSize().staysInViewWhenFocused(decision),
                        onChoose = { onChoose(move.slot) },
                        onDescribe = { onDescribe(move.slot) },
                    )
                }
            }
        }
    }
}

/**
 * Focus stays on the tile used last when [decision] changes, but what's above it may not: the next slot's
 * prompt has a Back button, for example. So a focused tile scrolls back into view.
 */
@Composable
private fun Modifier.staysInViewWhenFocused(decision: Decision): Modifier {
    val view = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(decision) { if (focused) view.bringIntoView() }
    return bringIntoViewRequester(view).onFocusChanged { focused = it.hasFocus }
}

/** A move button: tap chooses it (when enabled); a long press always shows its description. */
@Composable
private fun MoveTile(
    move: MoveButton,
    doubles: Boolean,
    modifier: Modifier,
    onChoose: () -> Unit,
    onDescribe: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = if (move.enabled) colors.primary else colors.surfaceVariant,
        contentColor = if (move.enabled) colors.onPrimary else colors.onSurfaceVariant.copy(alpha = DISABLED_ALPHA),
        modifier =
            modifier
                .testTag(TestTags.move(move.slot))
                .focusRing(MaterialTheme.shapes.extraLarge)
                .combinedClickable(onClick = { if (move.enabled) onChoose() }, onLongClick = onDescribe),
    ) {
        Column(
            modifier = Modifier.padding(vertical = TILE_PADDING),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(move.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            move.info?.let { info ->
                val power = info.basePower.takeIf { it > 0 }?.toString() ?: stringResource(R.string.move_no_value)
                Text(stringResource(R.string.move_tile_type_power, info.type, power), style = MaterialTheme.typography.bodySmall)
            }
            FoesEffectivenessText(move.foes, doubles)
            Text(stringResource(R.string.battle_move_pp, move.pp, move.maxPp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BoxScope.MoveInfoDialog(
    move: MoveButton,
    onDismiss: () -> Unit,
) {
    InlineDialog(
        onDismissRequest = onDismiss,
        title = { Text(move.info?.name ?: move.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                move.info?.let { info ->
                    Text(moveSummary(info), fontWeight = FontWeight.Bold)
                    if (info.priority != 0) Text(stringResource(R.string.move_priority, info.priority))
                }
                Text(move.info?.description?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.move_no_description))
                if (move.info?.isStatus == false) {
                    Text(stringResource(R.string.move_effectiveness_note), style = MaterialTheme.typography.bodySmall)
                }
                move.disabledReason?.let { Text(stringResource(R.string.move_disabled, it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.focusRing()) { Text(stringResource(R.string.move_close)) } },
    )
}

/** e.g. "Electric · Special · Power 90 · Accuracy 100%"; status moves and never-miss moves show a dash. */
@Composable
private fun moveSummary(info: MoveInfo): String {
    val none = stringResource(R.string.move_no_value)
    val power = info.basePower.takeIf { it > 0 }?.toString() ?: none
    val accuracy = info.accuracy?.let { stringResource(R.string.move_accuracy_percent, it) } ?: none
    return stringResource(R.string.move_summary, info.type, info.category, power, accuracy)
}

/** A slot must be replaced: in doubles, named, with Back and (when the bench is short) Pass. */
@Composable
private fun ColumnScope.MustSwitch(
    state: BattleUiState,
    draft: TurnDraft,
    onPick: (SlotChoice) -> Unit,
    onBack: () -> Unit,
) {
    val slot = draft.current
    val prompt =
        if (slot != null && state.slots.size > 1) {
            stringResource(R.string.battle_slot_replace, slot.species)
        } else {
            stringResource(R.string.battle_must_switch)
        }
    SlotHeader(prompt, draft.canGoBack, onBack, TestTags.BATTLE_MUST_SWITCH)
    Column(modifier = Modifier.weight(1f)) {
        PartyList(state.party, canSwitchIn = draft::canSwitchIn, onSwitchIn = { partySlot -> onPick(SlotChoice.Switch(partySlot)) })
    }
    if (draft.canPass) {
        OutlinedButton(
            onClick = { onPick(SlotChoice.Pass) },
            modifier = Modifier.fillMaxWidth().testTag(TestTags.BATTLE_PASS).focusRing(),
        ) {
            Text(stringResource(R.string.battle_pass))
        }
    }
}

/** Whose choice it is ([testTag] on the text), with Back to the previous slot when there is one. */
@Composable
private fun SlotHeader(
    text: String,
    canGoBack: Boolean,
    onBack: () -> Unit,
    testTag: String,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).testTag(testTag))
        if (canGoBack) {
            ScreenBackHandler(onBack = onBack)
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestTags.BATTLE_SLOT_BACK).focusRing(),
            ) { Text(stringResource(R.string.battle_back)) }
        }
    }
}

/**
 * Where to aim [move]: the opponent's side on top, ours below, each laid out left to right as on the
 * field. Empty and fainted positions are greyed out. The way back is drawn apart, below the scrolling part.
 */
@Composable
private fun ColumnScope.TargetPicker(
    move: MoveButton,
    onTarget: (TargetLoc) -> Unit,
) {
    Text(
        stringResource(R.string.battle_pick_target, move.name),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.testTag(TestTags.BATTLE_TARGET_PICKER),
    )
    val columns = move.targets.maxOf { it.column }
    val (foes, ours) = move.targets.partition { it.side == TargetSide.Foe }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
        listOf(foes, ours).filter { it.isNotEmpty() }.forEach { row ->
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
                (1..columns).forEach { column ->
                    val option = row.firstOrNull { it.column == column }
                    if (option == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        Button(
                            onClick = { onTarget(option.target) },
                            enabled = option.enabled,
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .testTag(TestTags.target(option.target))
                                    .focusRing(),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(targetLabel(option))
                                EffectivenessText(option.effectiveness)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** e.g. "Garchomp (foe, right)"; "Empty" names a position nobody has entered. */
@Composable
private fun targetLabel(option: TargetOption): String {
    val name = option.species ?: stringResource(R.string.battle_target_empty)
    val left = option.column == LEFT_COLUMN
    val place =
        when (option.side) {
            TargetSide.Foe -> if (left) R.string.battle_target_foe_left else R.string.battle_target_foe_right
            TargetSide.Ally -> if (left) R.string.battle_target_ally_left else R.string.battle_target_ally_right
            TargetSide.Self -> R.string.battle_target_self
        }
    val where = stringResource(place)
    val note = if (option.commanding) stringResource(R.string.battle_target_commanding, where) else where
    return stringResource(R.string.battle_target, name, note)
}

/** The party, to switch the current slot's Pokémon ([replacing], named in doubles) out for one of them. */
@Composable
private fun ColumnScope.PartyPanel(
    replacing: String?,
    party: List<PartyMember>,
    canSwitchIn: (partySlot: Int) -> Boolean,
    onSwitchIn: (partySlot: Int) -> Unit,
    onBack: () -> Unit,
) {
    replacing?.let {
        Text(
            stringResource(R.string.battle_slot_replace, it),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.testTag(TestTags.BATTLE_PARTY_REPLACING),
        )
    }
    Column(modifier = Modifier.weight(1f)) { PartyList(party, canSwitchIn, onSwitchIn) }
    BackButton(onBack = onBack, testTag = TestTags.BATTLE_BACK)
}

/** All six Pokémon; tapping one shows its details and, when [canSwitchIn] allows, Switch in. */
@Composable
private fun PartyList(
    party: List<PartyMember>,
    canSwitchIn: (partySlot: Int) -> Boolean,
    onSwitchIn: (partySlot: Int) -> Unit,
) {
    var expandedSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(ITEM_SPACING)) {
        items(party, key = PartyMember::slot) { member ->
            PartyMemberCard(
                member = member,
                expanded = expandedSlot == member.slot,
                canSwitchIn = canSwitchIn(member.slot),
                onToggle = { expandedSlot = member.slot.takeUnless { it == expandedSlot } },
                onSwitchIn = { onSwitchIn(member.slot) },
            )
        }
    }
}

@Composable
private fun PartyMemberCard(
    member: PartyMember,
    expanded: Boolean,
    canSwitchIn: Boolean,
    onToggle: () -> Unit,
    onSwitchIn: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(
                    TestTags.partyMember(member.slot),
                ).focusRing(CardDefaults.shape)
                .clickable(onClick = onToggle),
    ) {
        Column(modifier = Modifier.padding(CARD_PADDING), verticalArrangement = Arrangement.spacedBy(ITEM_SPACING / 2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.party_level, member.species, member.level),
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Bold,
                )
                Text(hpText(member))
                member.status?.let { Text(statusText(it), color = MaterialTheme.colorScheme.error) }
                when {
                    member.fainted -> Text(stringResource(R.string.party_fainted), color = MaterialTheme.colorScheme.error)
                    member.active -> Text(stringResource(R.string.party_active), color = MaterialTheme.colorScheme.primary)
                }
            }
            if (expanded) MemberDetails(member, canSwitchIn, Modifier.testTag(TestTags.switchIn(member.slot)), onSwitchIn)
        }
    }
}

@Composable
private fun MemberDetails(
    member: PartyMember,
    canSwitchIn: Boolean,
    switchInModifier: Modifier,
    onSwitchIn: () -> Unit,
) {
    val small = MaterialTheme.typography.bodySmall
    if (member.item.isNotEmpty()) Text(stringResource(R.string.party_item, member.item), style = small)
    if (member.ability.isNotEmpty()) Text(stringResource(R.string.party_ability, member.ability), style = small)
    member.teraType?.let { Text(stringResource(R.string.party_tera, it), style = small) }
    member.stats?.let { Text(stringResource(R.string.party_stats, it.atk, it.def, it.spa, it.spd, it.spe), style = small) }
    if (member.moves.isNotEmpty()) Text(stringResource(R.string.party_moves, member.moves.joinToString(MOVE_LIST_SEPARATOR)), style = small)
    if (canSwitchIn) {
        Button(
            onClick = onSwitchIn,
            modifier = switchInModifier.fillMaxWidth().focusRing(),
        ) { Text(stringResource(R.string.battle_switch_in)) }
    }
}

@Composable
private fun Finished(
    state: BattleUiState,
    onAction: (UserAction) -> Unit,
) {
    state.result?.let {
        Text(resultText(it), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag(TestTags.BATTLE_RESULT))
    }
    Button(
        onClick = { onAction(UserAction.LeaveBattle(state.roomId)) },
        modifier = Modifier.fillMaxWidth().testTag(TestTags.BATTLE_LEAVE).focusRing(),
    ) {
        Text(stringResource(R.string.battle_leave))
    }
}

@Composable
private fun BoxScope.ForfeitDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    InlineDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.battle_forfeit_title)) },
        text = { Text(stringResource(R.string.battle_forfeit_text)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(TestTags.BATTLE_FORFEIT_CONFIRM).focusRing()) {
                Text(stringResource(R.string.battle_forfeit_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(TestTags.BATTLE_FORFEIT_DISMISS).focusRing()) {
                Text(stringResource(R.string.battle_forfeit_dismiss))
            }
        },
    )
}

@Composable
private fun hpText(member: PartyMember): String =
    member.maxHp?.let { stringResource(R.string.party_hp, member.hp, it) }
        ?: stringResource(R.string.party_hp_unknown_max, member.hp)

@Composable
internal fun resultText(result: BattleResult): String =
    when (result) {
        BattleResult.Won -> stringResource(R.string.battle_result_won)
        BattleResult.Lost -> stringResource(R.string.battle_result_lost)
        BattleResult.Tied -> stringResource(R.string.battle_result_tied)
        BattleResult.Expired -> stringResource(R.string.battle_result_expired)
    }

@Composable
internal fun statusText(status: Status): String =
    when (status) {
        Status.Burn -> stringResource(R.string.status_brn)
        Status.Paralysis -> stringResource(R.string.status_par)
        Status.Sleep -> stringResource(R.string.status_slp)
        Status.Freeze -> stringResource(R.string.status_frz)
        Status.Poison -> stringResource(R.string.status_psn)
        Status.Toxic -> stringResource(R.string.status_tox)
    }

/**
 * The battle timer, counted down once a second from the server's latest reading while it's our turn
 * to choose, frozen while we wait. Restarts whenever a new reading arrives or the turn changes.
 */
@Composable
private fun TimerCountdown(
    timer: BattleTimer,
    turn: Int,
) {
    val reading = timer.timeLeft
    if (reading == null) {
        Text(stringResource(R.string.battle_timer_on), style = MaterialTheme.typography.bodyMedium)
        return
    }
    var elapsedSeconds by remember(reading, turn) { mutableIntStateOf(0) }
    LaunchedEffect(reading, turn, timer.ticking) {
        while (timer.ticking) {
            delay(TICK)
            elapsedSeconds++
        }
    }
    val shown = countdown(reading, elapsedSeconds)
    val color = if (shown.turnSeconds <= LOW_TIME_SECONDS) MaterialTheme.colorScheme.error else Color.Unspecified
    Text(
        stringResource(R.string.battle_timer, clock(shown.turnSeconds), clock(shown.totalSeconds)),
        color = color,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Seconds as m:ss. */
private fun clock(seconds: Int): String = CLOCK_FORMAT.format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
