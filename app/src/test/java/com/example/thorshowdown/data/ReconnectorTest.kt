package com.example.thorshowdown.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ReconnectorTest {
    @Test
    fun RetrySchedule_EachAttempt_DoublesFromOneSecondUpToTen() {
        val schedule = RetrySchedule()

        val delays = (1..7).map(schedule::delayBefore)

        val expected = listOf(1, 2, 4, 8, 10, 10, 10).map { it.seconds }
        assertEquals(expected, delays)
    }

    @Test
    fun Reconnector_Start_ReportsTheFirstAttemptAtOnce() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)

            reconnector.start { ReconnectOutcome.Reconnected }

            assertEquals(ReconnectState.Reconnecting(attempt = 1), reconnector.state.value)
        }

    @Test
    fun Reconnector_FirstAttemptSucceeds_TriesOnceAfterOneSecondAndGoesIdle() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)
            val attemptTimes = mutableListOf<Long>()

            reconnector.start {
                attemptTimes += currentTime
                ReconnectOutcome.Reconnected
            }
            runPastEveryAttempt()

            assertEquals(listOf(1_000L), attemptTimes)
            assertEquals(ReconnectState.Idle, reconnector.state.value)
        }

    @Test
    fun Reconnector_AttemptsFail_RetriesOnTheScheduleWithTheAttemptNumber() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)
            val attempts = mutableListOf<Pair<Int, Long>>()

            reconnector.start { attempt ->
                attempts += attempt to currentTime
                if (attempt < LAST_ATTEMPT) ReconnectOutcome.Retry else ReconnectOutcome.Reconnected
            }
            runPastEveryAttempt()

            val expected = listOf(1 to 1_000L, 2 to 3_000L, 3 to 7_000L, 4 to 15_000L, 5 to 25_000L, 6 to 35_000L)
            assertEquals(expected, attempts)
        }

    @Test
    fun Reconnector_WaitingToRetry_ReportsTheNextAttempt() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)
            reconnector.start { ReconnectOutcome.Retry }

            advanceTimeBy(1_500)

            assertEquals(ReconnectState.Reconnecting(attempt = 2), reconnector.state.value)
        }

    @Test
    fun Reconnector_AttemptGivesUp_StopsAndGoesIdle() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)
            var attempts = 0

            reconnector.start {
                attempts++
                ReconnectOutcome.GaveUp
            }
            runPastEveryAttempt()

            assertEquals(1, attempts)
            assertEquals(ReconnectState.Idle, reconnector.state.value)
        }

    @Test
    fun Reconnector_StartWhileRunning_IsIgnored() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)
            var secondLoopRan = false
            val first = reconnector.start { ReconnectOutcome.Reconnected }

            val second =
                reconnector.start {
                    secondLoopRan = true
                    ReconnectOutcome.Reconnected
                }
            runPastEveryAttempt()

            assertTrue(first)
            assertFalse(second)
            assertFalse(secondLoopRan)
        }

    @Test
    fun Reconnector_StopWhileWaiting_EndsTheLoopBeforeTheAttempt() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)
            var attempts = 0
            reconnector.start {
                attempts++
                ReconnectOutcome.Retry
            }

            reconnector.stop()
            runPastEveryAttempt()

            assertEquals(0, attempts)
            assertEquals(ReconnectState.Idle, reconnector.state.value)
        }

    @Test
    fun Reconnector_StartAfterSuccess_RunsANewLoop() =
        runTest(UnconfinedTestDispatcher()) {
            val reconnector = Reconnector(backgroundScope)
            reconnector.start { ReconnectOutcome.Reconnected }
            runPastEveryAttempt()

            val restarted = reconnector.start { ReconnectOutcome.Reconnected }

            assertTrue(restarted)
            assertEquals(ReconnectState.Reconnecting(attempt = 1), reconnector.state.value)
        }

    /** Runs the loop's work; advanceUntilIdle() doesn't wait for backgroundScope, where the loop runs. */
    private fun TestScope.runPastEveryAttempt() {
        advanceTimeBy(LONG_WAIT_MS)
        runCurrent()
    }

    private companion object {
        const val LAST_ATTEMPT = 6
        const val LONG_WAIT_MS = 120_000L
    }
}
