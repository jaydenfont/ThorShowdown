package com.example.thorshowdown.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** A held key repeats faster than a step animates, so its repeats jump instead of queueing animations. */
private suspend fun scrollStep(
    state: ScrollableState,
    delta: Float,
    held: Boolean,
) {
    if (held) state.scrollBy(delta) else state.animateScrollBy(delta)
}

private val KEY_SCROLL_STEP = 120.dp

/**
 * Lets the D-pad scroll [state]'s content when it has nothing to focus inside (a battle log, a team's
 * text): the content takes focus, with a ring, and Up / Down scroll it a step. At either end the key is
 * left alone, so focus moves on to the control above or below (#9).
 */
@Composable
fun Modifier.keyScrollable(state: ScrollableState): Modifier {
    val step = with(LocalDensity.current) { KEY_SCROLL_STEP.toPx() }
    val scope = rememberCoroutineScope()
    return focusRing(RectangleShape)
        .onPreviewKeyEvent { event ->
            val delta =
                when {
                    event.type != KeyEventType.KeyDown -> null
                    event.key == Key.DirectionDown && state.canScrollForward -> step
                    event.key == Key.DirectionUp && state.canScrollBackward -> -step
                    else -> null
                }
            delta?.let { scope.launch { scrollStep(state, it, held = event.nativeKeyEvent.repeatCount > 0) } } != null
        }.focusable()
}
