package com.example.thorshowdown

import android.app.Presentation
import android.view.Display
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * The bottom screen as a [Presentation] on [display], showing [content].
 *
 * A Presentation is a dialog, so on its own Back would close just the bottom screen. Back pressed
 * there (the gamepad's B) goes to [onBack] instead, the activity's back handling, where the bottom
 * screen's `BackHandler`s are registered (#9).
 */
class PresentationBottomScreen(
    activity: ComponentActivity,
    display: Display,
    content: View,
    onBack: () -> Unit,
) : BottomScreenWindow {
    private val backKeys = BackKeys(onBack)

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
                it.setViewTreeOnBackPressedDispatcherOwner(activity)
            }
            setCancelable(false)
            setOnKeyListener { _, keyCode, event -> backKeys.onKey(keyCode, event.action, event.isCanceled) }
            setOnDismissListener { isClosed = true }
        }

    override fun show() = presentation.show()

    override fun hide() = presentation.hide()

    override fun dismiss() = presentation.dismiss()
}
