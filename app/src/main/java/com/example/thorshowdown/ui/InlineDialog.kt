package com.example.thorshowdown.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

private val DIALOG_PADDING = 24.dp
private val DIALOG_SPACING = 16.dp
private val DIALOG_MAX_WIDTH = 560.dp

/** Room for the title, the buttons and, between them, the tallest thing that is typed into (a team to import). */
private val DIALOG_MIN_SPACE = 300.dp
private val DIALOG_ELEVATION = 6.dp
private const val SCRIM_ALPHA = 0.32f
private const val NO_DIALOG_HOST = "InlineDialog used outside a DialogHost"

/** The dialogs open in the nearest [DialogHost]; an [InlineDialog] must be inside one. */
private val LocalOpenDialogs = staticCompositionLocalOf<OpenDialogs> { error(NO_DIALOG_HOST) }

/**
 * A dialog drawn inside the screen's own layout, over [BoxScope]'s content, instead of in a separate
 * window. The bottom screen is a `Presentation`, and a dialog window can't be opened from a
 * presentation's context (and one opened from the Activity's lands on the top display), so the
 * bottom screen uses this. Tapping outside the card or pressing Back calls [onDismissRequest]. [text]
 * gets the height left after the title and buttons, so a lazy list in it scrolls instead of pushing
 * them off. Where that would leave it almost nothing (the keyboard is open, #11), the whole card scrolls.
 *
 * With the buttons (#9), the dialog on top takes focus and keeps it: the D-pad can't move out to the
 * screen behind, and the scrim can't be focused. A dialog opened from this one takes focus over it.
 */
@Composable
fun BoxScope.InlineDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    val onTop = rememberOnTop()
    ScreenBackHandler(enabled = onTop, onBack = onDismissRequest)
    Box(
        modifier =
            Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
                .pointerInput(onDismissRequest) { detectTapGestures { onDismissRequest() } },
    )
    Surface(
        modifier =
            Modifier
                .align(Alignment.Center)
                .padding(DIALOG_PADDING)
                .widthIn(max = DIALOG_MAX_WIDTH)
                .holdsFocusWhen(onTop),
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = DIALOG_ELEVATION,
    ) {
        BoxWithConstraints {
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        // A limit inside the scroll, so the text still shrinks to fit when there's room for the card.
                        .heightIn(max = maxOf(maxHeight, DIALOG_MIN_SPACE))
                        .padding(DIALOG_PADDING),
                verticalArrangement = Arrangement.spacedBy(DIALOG_SPACING),
            ) {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
                // Long content (e.g. a scrolling list) shrinks to fit, so the buttons stay on screen.
                Box(modifier = Modifier.weight(1f, fill = false)) { text() }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

/** What a [DialogHost]'s content can use: a [BoxScope] to draw [InlineDialog]s in, and [behindDialogs]. */
interface DialogHostScope : BoxScope {
    /**
     * Marks the screen's own content, behind the dialogs. While a dialog is open focus can't move into
     * it, and when the last one closes focus goes back to the control that had it (#9).
     */
    fun Modifier.behindDialogs(): Modifier
}

/**
 * A full-size box for screens that show [InlineDialog]s over their content; the content goes in a
 * [DialogHostScope.behindDialogs] layout.
 */
@Composable
fun DialogHost(content: @Composable DialogHostScope.() -> Unit) {
    val dialogs = remember { OpenDialogs() }
    val behind = remember { FocusRequester() }
    val inputModes = LocalInputModeManager.current
    LaunchedEffect(dialogs) {
        snapshotFlow { dialogs.isAnyOpen }.drop(1).filter { open -> !open }.collect {
            if (inputModes.inputMode == InputMode.Keyboard) behind.requestFocus()
        }
    }
    CompositionLocalProvider(LocalOpenDialogs provides dialogs) {
        Box(modifier = Modifier.fillMaxSize()) {
            val scope = remember(this) { HostScope(this, dialogs, behind) }
            scope.content()
        }
    }
}

private class HostScope(
    box: BoxScope,
    private val dialogs: OpenDialogs,
    private val behind: FocusRequester,
) : DialogHostScope,
    BoxScope by box {
    // Two groups: one focusProperties per group, as the restorer sets its own onEnter and onExit.
    override fun Modifier.behindDialogs(): Modifier =
        focusProperties { onEnter = { if (dialogs.isAnyOpen) cancelFocusChange() } }
            .focusGroup()
            .focusRequester(behind)
            .focusRestorer()
            .focusGroup()
}

/**
 * For a scrolling part of a [DialogHostScope.behindDialogs] layout, whose restorer can't see past the scroll:
 * a group that remembers its focused control when a dialog takes focus, and gives it back when focus is
 * requested after the dialog closes. The D-pad leaves and enters by position as usual. Put it inside the scroll.
 */
@Composable
internal fun Modifier.remembersFocusBehindDialogs(): Modifier {
    val group = remember { FocusRequester() }
    var leftForDialog by remember { mutableStateOf(false) }
    return focusRequester(group)
        .focusProperties {
            // Only a request (a dialog taking focus, or its host asking for it back) moves in the Enter direction.
            onExit = {
                leftForDialog = requestedFocusDirection == FocusDirection.Enter
                if (leftForDialog) group.saveFocusedChild()
            }
            onEnter = {
                if (leftForDialog && requestedFocusDirection == FocusDirection.Enter) group.restoreFocusedChild()
                leftForDialog = false
            }
        }.focusGroup()
}

/** Registers this dialog with its host while it's shown; returns whether it's the one on top. */
@Composable
private fun rememberOnTop(): Boolean {
    val dialogs = LocalOpenDialogs.current
    val dialog = remember { Any() }
    DisposableEffect(dialogs) {
        dialogs.open(dialog)
        onDispose { dialogs.close(dialog) }
    }
    return dialogs.isTop(dialog)
}

/**
 * While the buttons are in use and [onTop], pulls focus into this group whenever it's elsewhere (the
 * dialog just opened, a dialog over it closed, a reconnect block ([BlocksInput]) lifted), and stops the
 * D-pad from moving focus out. A focus request (direction Enter) may still leave, so a dialog opened
 * over this one can take focus.
 */
@Composable
private fun Modifier.holdsFocusWhen(onTop: Boolean): Modifier {
    val requester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    val usingButtons = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    // A key, so focus comes back when a reconnect block lifts: nothing else changes then.
    val blocked = LocalInputBlocked.current
    LaunchedEffect(onTop, usingButtons, hasFocus, blocked) {
        if (onTop && usingButtons && !hasFocus && !blocked) requester.requestFocus()
    }
    return focusRequester(requester)
        .onFocusChanged { hasFocus = it.hasFocus }
        .focusProperties { onExit = { if (requestedFocusDirection != FocusDirection.Enter) cancelFocusChange() } }
        .focusGroup()
}
