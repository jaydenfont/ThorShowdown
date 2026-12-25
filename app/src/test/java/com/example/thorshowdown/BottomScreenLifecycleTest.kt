package com.example.thorshowdown

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.thorshowdown.fakes.FakeBottomScreenWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomScreenLifecycleTest {
    private val openedWindows = mutableListOf<FakeBottomScreenWindow>()
    private var hasBottomDisplay = true
    private val activity = TestActivityLifecycle()

    init {
        activity.lifecycle.addObserver(BottomScreenLifecycle(::openWindow))
    }

    @Test
    fun BottomScreenLifecycle_ActivityCreatedOnly_OpensNoWindow() {
        activity.moveTo(Lifecycle.State.CREATED)

        assertTrue(openedWindows.isEmpty())
    }

    @Test
    fun BottomScreenLifecycle_ActivityStarted_OpensAndShowsWindow() {
        activity.moveTo(Lifecycle.State.STARTED)

        assertEquals(1, openedWindows.size)
        assertTrue(openedWindows.single().visible)
    }

    @Test
    fun BottomScreenLifecycle_ActivityStopped_HidesWindowWithoutClosingIt() {
        activity.moveTo(Lifecycle.State.RESUMED)

        activity.moveTo(Lifecycle.State.CREATED)

        val window = openedWindows.single()
        assertFalse(window.visible)
        assertEquals(0, window.dismisses)
    }

    @Test
    fun BottomScreenLifecycle_ActivityStartedAgain_ShowsTheSameWindow() {
        activity.moveTo(Lifecycle.State.RESUMED)
        activity.moveTo(Lifecycle.State.CREATED)

        activity.moveTo(Lifecycle.State.RESUMED)

        val window = openedWindows.single()
        assertTrue(window.visible)
        assertEquals(2, window.shows)
    }

    @Test
    fun BottomScreenLifecycle_ActivityDestroyed_DismissesWindow() {
        activity.moveTo(Lifecycle.State.RESUMED)

        activity.moveTo(Lifecycle.State.DESTROYED)

        assertEquals(1, openedWindows.single().dismisses)
    }

    @Test
    fun BottomScreenLifecycle_NoBottomDisplay_OpensNoWindowAndDoesNotFail() {
        hasBottomDisplay = false

        activity.moveTo(Lifecycle.State.RESUMED)
        activity.moveTo(Lifecycle.State.DESTROYED)

        assertTrue(openedWindows.isEmpty())
    }

    @Test
    fun BottomScreenLifecycle_BottomDisplayAddedWhileStopped_OpensWindowOnNextStart() {
        hasBottomDisplay = false
        activity.moveTo(Lifecycle.State.RESUMED)
        activity.moveTo(Lifecycle.State.CREATED)
        hasBottomDisplay = true

        activity.moveTo(Lifecycle.State.RESUMED)

        assertTrue(openedWindows.single().visible)
    }

    @Test
    fun BottomScreenLifecycle_WindowClosedBySystemWhileStopped_OpensNewWindowOnNextStart() {
        activity.moveTo(Lifecycle.State.RESUMED)
        activity.moveTo(Lifecycle.State.CREATED)
        openedWindows.single().close()

        activity.moveTo(Lifecycle.State.RESUMED)

        assertEquals(2, openedWindows.size)
        assertEquals(1, openedWindows.first().shows)
        assertTrue(openedWindows.last().visible)
    }

    private fun openWindow(): BottomScreenWindow? = if (hasBottomDisplay) FakeBottomScreenWindow().also { openedWindows += it } else null

    /** A lifecycle the test moves by hand, like an activity going through Home and back. */
    private class TestActivityLifecycle : LifecycleOwner {
        private val registry = LifecycleRegistry.createUnsafe(this)

        override val lifecycle: Lifecycle get() = registry

        fun moveTo(state: Lifecycle.State) {
            registry.currentState = state
        }
    }
}
