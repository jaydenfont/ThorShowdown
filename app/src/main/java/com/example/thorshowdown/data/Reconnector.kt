package com.example.thorshowdown.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import java.util.logging.Logger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Whether the app is trying to get a dropped connection back. */
sealed interface ReconnectState {
    /** Connected, or not trying (logged out). */
    data object Idle : ReconnectState

    /** The connection dropped; [attempt] is the attempt being waited for or run, from 1. */
    data class Reconnecting(
        val attempt: Int,
    ) : ReconnectState
}

/** How one reconnect attempt went. */
enum class ReconnectOutcome {
    /** Connected and logged in again. */
    Reconnected,

    /** Failed in a way that may pass (no network, a timeout); try again later. */
    Retry,

    /** Failed in a way retrying can't fix (the password was refused); stop. */
    GaveUp,
}

/**
 * How long to wait before each attempt: doubling from [first], capped at [longest].
 * The defaults reach the cap within 15 s, well inside the server's 60 s disconnect window.
 */
data class RetrySchedule(
    val first: Duration = DEFAULT_FIRST,
    val longest: Duration = DEFAULT_LONGEST,
) {
    /** The wait before attempt [attempt] (from 1). */
    fun delayBefore(attempt: Int): Duration {
        val doublings = (attempt - 1).coerceIn(0, MAX_DOUBLINGS)
        return (first * (1 shl doublings)).coerceAtMost(longest)
    }

    private companion object {
        val DEFAULT_FIRST = 1.seconds
        val DEFAULT_LONGEST = 10.seconds

        /** Enough to pass any sensible cap without overflowing the shift. */
        const val MAX_DOUBLINGS = 16
    }
}

/**
 * Runs reconnect attempts in [scope] on a [schedule] until one reconnects or gives up, or [stop] is
 * called. It knows nothing about connections: the caller passes the attempt to [start].
 */
class Reconnector(
    private val scope: CoroutineScope,
    private val schedule: RetrySchedule = RetrySchedule(),
) {
    private val mutableState = MutableStateFlow<ReconnectState>(ReconnectState.Idle)

    /** Whether a reconnect is under way, and which attempt it's on. */
    val state: StateFlow<ReconnectState> = mutableState.asStateFlow()

    /** The loop running now; a loop that was stopped or replaced can no longer change [state]. */
    private var loop: Job? = null

    /**
     * Starts reconnecting with [attempt], which gets the attempt number and says how it went.
     * Returns false, and does nothing, if a reconnect is already under way.
     */
    @Synchronized
    fun start(attempt: suspend (number: Int) -> ReconnectOutcome): Boolean {
        if (mutableState.value is ReconnectState.Reconnecting) {
            logger.fine("Already reconnecting")
            return false
        }
        mutableState.value = ReconnectState.Reconnecting(attempt = 1)
        val job = scope.launch(start = CoroutineStart.LAZY) { runAttempts(currentCoroutineContext().job, attempt) }
        loop = job
        job.start()
        return true
    }

    /** Stops reconnecting, e.g. on logout. Does nothing when idle. */
    @Synchronized
    fun stop() {
        loop?.cancel()
        loop = null
        mutableState.value = ReconnectState.Idle
    }

    private suspend fun runAttempts(
        job: Job,
        attempt: suspend (number: Int) -> ReconnectOutcome,
    ) {
        var number = 1
        while (report(job, ReconnectState.Reconnecting(number))) {
            delay(schedule.delayBefore(number))
            logger.info { "Reconnect attempt $number" }
            val outcome = attempt(number)
            logger.info { "Reconnect attempt $number: $outcome" }
            if (outcome != ReconnectOutcome.Retry) break
            number++
        }
        finish(job)
    }

    /** Sets [state] if [job] is still the current loop; returns whether it is. */
    @Synchronized
    private fun report(
        job: Job,
        state: ReconnectState,
    ): Boolean {
        if (loop !== job) return false
        mutableState.value = state
        return true
    }

    /** Ends [job]'s reconnect, unless it was already stopped or replaced. */
    @Synchronized
    private fun finish(job: Job) {
        if (loop !== job) return
        loop = null
        mutableState.value = ReconnectState.Idle
    }

    private companion object {
        val logger: Logger = Logger.getLogger(Reconnector::class.java.name)
    }
}
