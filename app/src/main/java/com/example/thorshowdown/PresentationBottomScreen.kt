package com.example.thorshowdown

import android.app.Presentation
import android.view.Display
import android.view.KeyEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * The bottom screen as a [Presentation] on [display], showing [content].
 *
 * A Presentation is a dialog, so on its own Back would close just the bottom screen. Back pressed
 * there goes to [onBack] instead, so it does what Back on the top screen does.
 */
class PresentationBottomScreen(
    activity: ComponentActivity,
    display: Display,
    content: View,
    private val onBack: () -> Unit,
) : BottomScreenWindow {
    override var isClosed = false
        private set

    private val presentation =
        Presentation(activity, display).apply {
            setContentView(content)
            // Compose needs these owners, which a Presentation window doesn't provide.
            window?.decorView?.let {
                it.setViewTreeLifecycleOwner(activity)
                it.setViewTreeViewModelStoreOwner(activity)
                it.setViewTreeSavedStateRegistryOwner(activity)
            }
            setCancelable(false)
            setOnKeyListener { _, keyCode, event -> keyCode == KeyEvent.KEYCODE_BACK && handleBack(event) }
            setOnDismissListener { isClosed = true }
        }

    override fun show() = presentation.show()

    override fun hide() = presentation.hide()

    override fun dismiss() = presentation.dismiss()

    /** Consumes both halves of a Back press and acts on its release, as the activity does. */
    private fun handleBack(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack()
        return true
    }
}
