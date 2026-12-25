package com.example.thorshowdown

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Back (the gamepad's B) on the bottom screen goes to the app's back handling, never closing the screen (#9). */
class BackKeysTest {
    private var backs = 0
    private val keys = BackKeys(onBack = { backs++ })

    @Test
    fun BackKeys_BackPressed_IsConsumedWithoutGoingBackYet() {
        val consumed = keys.onKey(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, isCanceled = false)

        assertTrue(consumed)
        assertEquals(0, backs)
    }

    @Test
    fun BackKeys_BackReleased_GoesBackOnce() {
        keys.onKey(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, isCanceled = false)

        val consumed = keys.onKey(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, isCanceled = false)

        assertTrue(consumed)
        assertEquals(1, backs)
    }

    @Test
    fun BackKeys_CanceledBackReleased_IsConsumedWithoutGoingBack() {
        val consumed = keys.onKey(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_UP, isCanceled = true)

        assertTrue(consumed)
        assertEquals(0, backs)
    }

    @Test
    fun BackKeys_OtherKey_IsLeftForTheScreen() {
        val consumed = keys.onKey(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP, isCanceled = false)

        assertFalse(consumed)
        assertEquals(0, backs)
    }
}
