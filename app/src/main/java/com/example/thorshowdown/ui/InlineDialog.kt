package com.example.thorshowdown.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp

private val DIALOG_PADDING = 24.dp
private val DIALOG_SPACING = 16.dp
private val DIALOG_MAX_WIDTH = 560.dp
private val DIALOG_ELEVATION = 6.dp
private const val SCRIM_ALPHA = 0.32f

/** The dialogs open in the nearest [DialogHost]; one outside any host is always on top. */
private val LocalOpenDialogs = staticCompositionLocalOf<OpenDialogs?> { null }

/**
 * A dialog drawn inside the screen's own layout, over [BoxScope]'s content, instead of in a separate
 * window. The bottom screen is a `Presentation`, and a dialog window can't be opened from a
 * presentation's context (and one opened from the Activity's lands on the top display), so the
 * bottom screen uses this. Tapping outside the card or pressing Back calls [onDismissRequest]. [text]
 * gets the height left after the title and buttons, so a lazy list in it scrolls instead of pushing
 * them off.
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
    BackHandler(enabled = onTop, onBack = onDismissRequest)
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
        Column(modifier = Modifier.padding(DIALOG_PADDING), verticalArrangement = Arrangement.spacedBy(DIALOG_SPACING)) {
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

/** A full-size box for screens that show [InlineDialog]s over their content. */
@Composable
fun DialogHost(content: @Composable BoxScope.() -> Unit) {
    val dialogs = remember { OpenDialogs() }
    CompositionLocalProvider(LocalOpenDialogs provides dialogs) {
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

/** Registers this dialog with its host while it's shown; returns whether it's the one on top. */
@Composable
private fun rememberOnTop(): Boolean {
    val dialogs = LocalOpenDialogs.current ?: return true
    val dialog = remember { Any() }
    DisposableEffect(dialogs) {
        dialogs.open(dialog)
        onDispose { dialogs.close(dialog) }
    }
    return dialogs.isTop(dialog)
}

/**
 * While the buttons are in use and [onTop], pulls focus into this group whenever it's elsewhere (the
 * dialog just opened, a dialog over it closed, or the first press landed behind it), and stops the
 * D-pad from moving focus out. A focus request (direction Enter) may still leave, so a dialog opened
 * over this one can take focus.
 */
@Composable
private fun Modifier.holdsFocusWhen(onTop: Boolean): Modifier {
    val requester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    val usingButtons = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    LaunchedEffect(onTop, usingButtons, hasFocus) {
        if (onTop && usingButtons && !hasFocus) requester.requestFocus()
    }
    return focusRequester(requester)
        .onFocusChanged { hasFocus = it.hasFocus }
        .focusProperties { onExit = { if (requestedFocusDirection != FocusDirection.Enter) cancelFocusChange() } }
        .focusGroup()
}
