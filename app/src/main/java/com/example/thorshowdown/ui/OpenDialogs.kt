package com.example.thorshowdown.ui

import androidx.compose.runtime.mutableStateListOf

/**
 * The inline dialogs open in one screen, oldest first. Only the newest is on top: it takes the
 * buttons' focus and Back, so a dialog opened from another (a format picker over the team import)
 * gets them and hands them back when it closes. Backed by snapshot state, so reading [isTop] in
 * composition recomposes when it changes.
 */
class OpenDialogs {
    private val open = mutableStateListOf<Any>()

    fun open(dialog: Any) {
        open.add(dialog)
    }

    fun close(dialog: Any) {
        open.remove(dialog)
    }

    fun isTop(dialog: Any): Boolean = open.lastOrNull() === dialog
}
