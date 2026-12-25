package com.example.thorshowdown.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which inline dialog is on top, so only that one takes the buttons' focus and Back (#9). */
class OpenDialogsTest {
    private val dialogs = OpenDialogs()

    @Test
    fun OpenDialogs_OneOpen_IsOnTop() {
        dialogs.open(FIRST)

        assertTrue(dialogs.isTop(FIRST))
    }

    @Test
    fun OpenDialogs_SecondOpenedOverTheFirst_OnlyTheSecondIsOnTop() {
        dialogs.open(FIRST)

        dialogs.open(SECOND)

        assertTrue(dialogs.isTop(SECOND))
        assertFalse(dialogs.isTop(FIRST))
    }

    @Test
    fun OpenDialogs_TopOneClosed_TheOneBelowIsOnTopAgain() {
        dialogs.open(FIRST)
        dialogs.open(SECOND)

        dialogs.close(SECOND)

        assertTrue(dialogs.isTop(FIRST))
    }

    @Test
    fun OpenDialogs_LowerOneClosed_TheTopOneStaysOnTop() {
        dialogs.open(FIRST)
        dialogs.open(SECOND)

        dialogs.close(FIRST)

        assertTrue(dialogs.isTop(SECOND))
    }

    @Test
    fun OpenDialogs_NeverOpened_IsNotOnTop() {
        dialogs.open(FIRST)

        assertFalse(dialogs.isTop(SECOND))
    }

    @Test
    fun OpenDialogs_AllClosed_NoneIsOnTop() {
        dialogs.open(FIRST)

        dialogs.close(FIRST)

        assertFalse(dialogs.isTop(FIRST))
    }

    private companion object {
        val FIRST = Any()
        val SECOND = Any()
    }
}
