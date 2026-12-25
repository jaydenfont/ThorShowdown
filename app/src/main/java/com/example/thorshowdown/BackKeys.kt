package com.example.thorshowdown

import android.view.KeyEvent

/**
 * Turns the Back key (the gamepad's B) on the bottom screen into [onBack], the app's own back
 * handling. The bottom screen is a `Presentation`, a dialog that Back would otherwise close.
 * Both halves of the press are consumed; [onBack] runs once, on a release that wasn't canceled.
 */
class BackKeys(
    private val onBack: () -> Unit,
) {
    /** Returns whether the key was consumed: true for every Back event, false for any other key. */
    fun onKey(
        keyCode: Int,
        action: Int,
        isCanceled: Boolean,
    ): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BACK) return false
        if (action == KeyEvent.ACTION_UP && !isCanceled) onBack()
        return true
    }
}
