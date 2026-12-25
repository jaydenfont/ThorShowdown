package com.example.thorshowdown

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/** A window on the bottom display that can be shown, hidden and closed. */
interface BottomScreenWindow {
    /** True once the window is closed for good, by [dismiss] or by the system (its display went away). */
    val isClosed: Boolean

    /** Makes the window visible. */
    fun show()

    /** Makes the window invisible but keeps it, and its content and state, for the next [show]. */
    fun hide()

    /** Closes the window for good. */
    fun dismiss()
}

/**
 * Ties the bottom screen to the activity's lifecycle, so both screens come and go together (#14).
 *
 * The bottom screen is a separate window on another display, so the system doesn't hide it when the
 * activity goes to the background (Home, Back, recents). This shows it while the activity is started,
 * hides it while it is stopped and closes it when the activity is destroyed. Hiding keeps the window,
 * so the bottom screen comes back exactly as it was.
 *
 * @param openWindow opens a new, not yet shown bottom-screen window, or returns null when there is no
 *   bottom display. It is asked again on the next start if there was no display or the window was closed.
 */
class BottomScreenLifecycle(
    private val openWindow: () -> BottomScreenWindow?,
) : DefaultLifecycleObserver {
    private var window: BottomScreenWindow? = null

    override fun onStart(owner: LifecycleOwner) {
        currentOrNewWindow()?.show()
    }

    override fun onStop(owner: LifecycleOwner) {
        window?.hide()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        window?.dismiss()
        window = null
    }

    private fun currentOrNewWindow(): BottomScreenWindow? {
        val open = window?.takeUnless { it.isClosed } ?: openWindow()
        window = open
        return open
    }
}
