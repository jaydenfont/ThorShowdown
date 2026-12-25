package com.example.thorshowdown.ui

import androidx.compose.runtime.mutableStateListOf

/**
 * The inline dialogs open in one screen, oldest first. Only the newest is on top: it takes the
 * buttons' focus and Back, so a dialog opened from another (a format picker over the team import)
 * gets them and hands them back when it closes. Backed by snapshot state, so reading [isTop] or
 * [isAnyOpen] in composition recomposes when they change.
 */
class OpenDialogs {
    private val open = mutableStateListOf<Any>()

    /** Whether any dialog is open, so the screen behind can be kept out of focus. */
    val isAnyOpen: Boolean get() = open.isNotEmpty()

    /** Records that [dialog] is shown, on top of any already open. */
    fun open(dialog: Any) {
        open.add(dialog)
    }

    /** Records that [dialog] is gone; the one below it, if any, is on top again. */
    fun close(dialog: Any) {
        open.remove(dialog)
    }

    /** Whether [dialog] is the newest open dialog. */
    fun isTop(dialog: Any): Boolean = open.lastOrNull() === dialog
}
