package com.example.thorshowdown.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.onFocusedBoundsChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Why the battle menu's scroll area may have to move. */
internal enum class ScrollReason { NewMessage, NewDecision, HeightChanged }

/**
 * Where the battle menu's scroll area stands when what it shows changes (#49):
 * - a new [error] is shown from the top, and so is a new [decision] (any value that changes with it);
 * - a control inside with D-pad focus wins: it stays whole in view, also when the area's height changes.
 *
 * Put [content] on what scrolls, inside `verticalScroll(scroll)`.
 */
@Composable
internal fun rememberScrollAreaPosition(
    scroll: ScrollState,
    error: String?,
    decision: Any,
): ScrollAreaPosition {
    val dragged = scroll.interactionSource.collectIsDraggedAsState()
    val position = remember(scroll) { ScrollAreaPosition(scroll, dragged) }
    val previous = remember { LastShown(error) }
    LaunchedEffect(position) { position.followChanges() }
    LaunchedEffect(position) {
        snapshotFlow { scroll.viewportSize to scroll.maxValue }.collect { position.request(ScrollReason.HeightChanged) }
    }
    LaunchedEffect(position, decision) { position.request(ScrollReason.NewDecision) }
    LaunchedEffect(position, error) {
        if (isNewMessage(error, previous.error)) position.request(ScrollReason.NewMessage)
        previous.error = error
    }
    return position
}

/** Whether [error] says something that [previous] didn't; a part of it that stays, or none, isn't new. */
internal fun isNewMessage(
    error: String?,
    previous: String?,
): Boolean = error != null && previous?.contains(error) != true

private class LastShown(
    var error: String?,
)

/** Moves [scroll] for one change after another, never while the area is [dragged]. */
internal class ScrollAreaPosition(
    private val scroll: ScrollState,
    private val dragged: State<Boolean>,
) {
    private val requests = Channel<ScrollReason>(Channel.UNLIMITED)
    private var contentPlace: LayoutCoordinates? = null
    private var focusedPlace: LayoutCoordinates? = null

    /** Tells this where the scrolling content and its focused control are. */
    val content: Modifier =
        Modifier
            .onPlaced { contentPlace = it }
            .onFocusedBoundsChanged { focusedPlace = it }

    fun request(reason: ScrollReason) {
        requests.trySend(reason)
    }

    suspend fun followChanges() {
        for (reason in requests) {
            do {
                snapshotFlow { dragged.value }.first { !it }
                // By the next frame the change is laid out, and a slide that follows a drag has started and can be stopped.
                withFrameNanos {}
            } while (!moveTo(placeFor(reason)))
        }
    }

    private fun placeFor(reason: ScrollReason): Int {
        val focusedInView = focusedInView()
        val start =
            when (reason) {
                ScrollReason.NewMessage -> 0
                ScrollReason.NewDecision -> if (focusedInView == null) 0 else scroll.value
                ScrollReason.HeightChanged -> scroll.value
            }
        return focusedInView?.let(start::coerceIn) ?: start
    }

    /** The scroll positions that show the focused control whole, or full of it when it's taller than the area. */
    private fun focusedInView(): IntRange? {
        val content = contentPlace?.takeIf { it.isAttached } ?: return null
        val focused = focusedPlace?.takeIf { it.isAttached } ?: return null
        val bounds = content.localBoundingBoxOf(focused, clipBounds = false)
        val topAligned = floor(bounds.top).toInt()
        val bottomAligned = ceil(bounds.bottom).toInt() - scroll.viewportSize
        return min(topAligned, bottomAligned)..max(topAligned, bottomAligned)
    }

    /** False when the player took hold of the area first. */
    private suspend fun moveTo(place: Int): Boolean {
        if (place == scroll.value) return true
        return try {
            scroll.scrollTo(place)
            true
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
            false
        }
    }
}
