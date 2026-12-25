package com.example.thorshowdown.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.thorshowdown.R

/** True inside [BlocksInput] while it blocks: Back handlers there are off, and dialogs don't take focus. */
internal val LocalInputBlocked = compositionLocalOf { false }

/**
 * [content] that takes no button input while [blocked] (reconnecting, #9): focus is dropped, even out
 * of a dialog that holds it, can't move back in, and Back (B) does nothing. Touch is blocked separately,
 * by a scrim over [content].
 */
@Composable
fun BlocksInput(
    blocked: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(blocked) {
        // Forced: a dialog's own exit guard would otherwise keep focus on its buttons.
        if (blocked) focusManager.clearFocus(force = true)
    }
    CompositionLocalProvider(LocalInputBlocked provides blocked) {
        Box(
            modifier = modifier.focusProperties { onEnter = { if (blocked) cancelFocusChange() } }.focusGroup(),
            content = content,
        )
    }
}

/** A Back (B) handler for the bottom screen; it's off while a [BlocksInput] around it blocks input. */
@Composable
fun ScreenBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
) {
    BackHandler(enabled = enabled && !LocalInputBlocked.current, onBack = onBack)
}

/** The full-width Back button at the bottom of a screen or panel, tagged [testTag]; B does the same. */
@Composable
fun BackButton(
    onBack: () -> Unit,
    testTag: String,
) {
    ScreenBackHandler(onBack = onBack)
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().testTag(testTag).focusRing()) {
        Text(stringResource(R.string.battle_back))
    }
}
