package com.example.thorshowdown.ui

import androidx.compose.foundation.border
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val FOCUS_RING_WIDTH = 3.dp

/**
 * Draws a ring in the theme's primary color, in [shape], around this control while it has focus, so
 * the control the D-pad is on is easy to see (#9). Put it before the control's own click modifier.
 * Compose doesn't let clickable controls take focus by touch, so the ring only shows when the
 * buttons are in use.
 */
@Composable
fun Modifier.focusRing(shape: Shape = ButtonDefaults.shape): Modifier {
    var focused by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.primary
    return onFocusChanged { focused = it.hasFocus }
        .then(if (focused) Modifier.border(FOCUS_RING_WIDTH, color, shape) else Modifier)
}
