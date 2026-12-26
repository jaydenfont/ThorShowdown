package com.example.thorshowdown.data.diagnostics

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class CrashRecorderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val handled = mutableListOf<Throwable>()
    private val previous = Thread.UncaughtExceptionHandler { _, exception -> handled += exception }

    @Test
    fun CrashRecorder_Crash_IsRecordedWithoutMessagesAndThePreviousHandlerRuns() {
        val crash = IllegalStateException(MESSAGE, IOException(MESSAGE))

        val line = recordCrash(crash)

        assertTrue(line, "Crashed exception1=java.lang.IllegalStateException frames1=" in line)
        assertTrue(line, "exception2=java.io.IOException frames2=" in line)
        assertTrue(line, "${javaClass.name}.CrashRecorder_Crash_IsRecordedWithoutMessagesAndThePreviousHandlerRuns:" in line)
        assertFalse(line, MESSAGE in line)
        assertEquals(listOf<Throwable>(crash), handled)
    }

    @Test
    fun CrashRecorder_LongCauseChainAndDeepStack_AreCutToFiveCausesOfThirtyFrames() {
        val deepStack = Array(100) { StackTraceElement("Deep", "call", "Deep.kt", it) }
        val crash =
            (1..8).fold(RuntimeException()) { cause, _ -> RuntimeException(cause) }.also { exception ->
                generateSequence<Throwable>(exception) { it.cause }.forEach { it.stackTrace = deepStack }
            }

        val line = recordCrash(crash)

        assertEquals(5, Regex("exception\\d=").findAll(line).count())
        assertEquals(5 * 30, Regex("Deep\\.call:").findAll(line).count())
    }

    @Test
    fun CrashRecorder_RecordingFails_ThePreviousHandlerStillRuns() {
        val brokenLog =
            object : DiagnosticLog {
                override fun record(event: DiagnosticEvent) = throw OutOfMemoryError()

                override suspend fun export(): File? = null
            }
        val crash = IllegalStateException(MESSAGE)

        assertThrows(OutOfMemoryError::class.java) {
            CrashRecorder(brokenLog, previous).uncaughtException(Thread.currentThread(), crash)
        }

        assertEquals(listOf<Throwable>(crash), handled)
    }

    private fun recordCrash(crash: Throwable): String {
        val log =
            FileDiagnosticLog(folder.root.resolve("log"), folder.root.resolve("shared"), LogHeader("1.0", true, "AYN", "Thor", "13"))
        CrashRecorder(log, previous).uncaughtException(Thread.currentThread(), crash)
        return runBlocking { checkNotNull(log.export()) }.readLines().last()
    }

    private companion object {
        const val MESSAGE = "secret message"
    }
}
