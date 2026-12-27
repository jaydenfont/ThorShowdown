package com.example.thorshowdown.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which changes of the error line count as a new message; what the area does about it needs a screen. */
class ScrollAreaPositionTest {
    @Test
    fun NewMessage_TextAppearsGrowsOrIsReplaced_IsNew() {
        assertTrue(isNewMessage(REFUSED, previous = null))
        assertTrue(isNewMessage("$WARNING\n$REFUSED", previous = REFUSED))
        assertTrue(isNewMessage("$WARNING\n$REFUSED", previous = WARNING))
        assertTrue(isNewMessage(REFUSED, previous = WARNING))
    }

    @Test
    fun NewMessage_TextStaysOrGoesAway_IsNotNew() {
        assertFalse(isNewMessage(REFUSED, previous = REFUSED))
        assertFalse(isNewMessage(REFUSED, previous = "$WARNING\n$REFUSED"))
        assertFalse(isNewMessage(WARNING, previous = "$WARNING\n$REFUSED"))
        assertFalse(isNewMessage(null, previous = REFUSED))
        assertFalse(isNewMessage(null, previous = null))
    }

    private companion object {
        const val WARNING = "You will auto-tie if you don't end the game in 10 turns."
        const val REFUSED = "[Unavailable choice] Can't move: Gengar's Focus Blast is disabled"
    }
}
