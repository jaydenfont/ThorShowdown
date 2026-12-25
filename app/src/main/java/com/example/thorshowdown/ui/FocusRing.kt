package com.example.thorshowdown.ui

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp

private val FOCUS_RING_WIDTH = 3.dp

/**
 * Draws a ring in the theme's primary color, in [shape], around this control while it has focus, so
 * the control the D-pad is on is easy to see (#9). Put it before the control's own click modifier.
 * Compose doesn't let clickable controls take focus by touch, so the ring only shows when the
 * buttons are in use. A focus change only redraws; it doesn't recompose.
 */
@Composable
fun Modifier.focusRing(shape: Shape = ButtonDefaults.shape): Modifier = this then FocusRingElement(shape, MaterialTheme.colorScheme.primary)

private data class FocusRingElement(
    val shape: Shape,
    val color: Color,
) : ModifierNodeElement<FocusRingNode>() {
    override fun create() = FocusRingNode(shape, color)

    override fun update(node: FocusRingNode) {
        node.shape = shape
        node.color = color
        node.invalidateDraw()
    }
}

private class FocusRingNode(
    var shape: Shape,
    var color: Color,
) : Modifier.Node(),
    FocusEventModifierNode,
    DrawModifierNode {
    private var focused = false

    override fun onFocusEvent(focusState: FocusState) {
        if (focused == focusState.hasFocus) return
        focused = focusState.hasFocus
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!focused) return
        // A stroke is centred on its path, so the path is inset by half the width to keep the ring inside.
        val width = FOCUS_RING_WIDTH.toPx()
        val inset = width / 2
        val outline = shape.createOutline(Size(size.width - width, size.height - width), layoutDirection, this)
        translate(inset, inset) { drawOutline(outline, color, style = Stroke(width)) }
    }
}
