package com.example.thorshowdown.fakes

import com.example.thorshowdown.BottomScreenWindow

/** Records what was done to the window; [close] stands in for the system closing it (its display went away). */
class FakeBottomScreenWindow : BottomScreenWindow {
    var shows = 0
        private set

    var hides = 0
        private set

    var dismisses = 0
        private set

    var visible = false
        private set

    override var isClosed = false
        private set

    override fun show() {
        shows++
        visible = true
    }

    override fun hide() {
        hides++
        visible = false
    }

    override fun dismiss() {
        dismisses++
        close()
    }

    /** Closes the window the way the system does, without [dismiss] being called. */
    fun close() {
        visible = false
        isClosed = true
    }
}
