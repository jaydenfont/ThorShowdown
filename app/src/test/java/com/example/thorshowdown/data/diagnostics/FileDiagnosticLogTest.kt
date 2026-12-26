package com.example.thorshowdown.data.diagnostics

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class FileDiagnosticLogTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val directory by lazy { folder.root.resolve("diagnostics") }
    private val shareDirectory by lazy { folder.root.resolve("shared-log") }

    @Test
    fun FileDiagnosticLog_Export_HasTheHeaderThenOneTimedLinePerEvent() =
        runTest {
            val log = newLog()
            log.record(DiagnosticEvent.AppStarted)
            log.record(DiagnosticEvent.Disconnected(closedByClient = false))

            val exported = checkNotNull(log.export())

            assertEquals(shareDirectory.resolve("thorshowdown-log.txt"), exported)
            assertEquals(
                """
                Thor Showdown log
                App: 1.2.3 (release)
                Device: AYN Thor
                Android: 13
                Exported: 2026-12-25T10:20:30.045Z

                2026-12-25T10:20:30.045Z AppStarted
                2026-12-25T10:20:30.045Z Disconnected closedByClient=false

                """.trimIndent(),
                exported.readText(),
            )
        }

    @Test
    fun FileDiagnosticLog_ExportTwice_ReplacesTheFirstCopy() =
        runTest {
            val log = newLog()
            log.record(DiagnosticEvent.AppStarted)
            log.export()
            log.record(DiagnosticEvent.Connected)

            val text = checkNotNull(log.export()).readText()

            assertEquals(1, text.lines().count { "Thor Showdown log" in it })
            assertEquals(listOf("AppStarted", "Connected"), eventsIn(text))
            assertEquals(1, shareDirectory.listFiles()?.size)
        }

    @Test
    fun FileDiagnosticLog_NewInstance_AddsToWhatWasRecordedBefore() =
        runTest {
            newLog().record(DiagnosticEvent.AppStarted)
            val afterRestart = newLog()
            afterRestart.record(DiagnosticEvent.AppStarted)

            assertEquals(listOf("AppStarted", "AppStarted"), eventsIn(checkNotNull(afterRestart.export()).readText()))
        }

    @Test
    fun FileDiagnosticLog_MoreThanFits_KeepsBothFilesWithinTheLimitAndDropsTheOldestLines() =
        runTest {
            val log = newLog()
            // About 45 bytes a line, so this passes twice the 1 MiB both files hold.
            (1..EVENT_COUNT).forEach { log.record(DiagnosticEvent.Reconnecting(it)) }

            val files = checkNotNull(directory.listFiles()).associate { it.name to it.length() }
            assertEquals(setOf("current.log", "previous.log"), files.keys)
            assertTrue("$files", files.values.all { it <= MAX_FILE_BYTES })
            assertTrue("$files", files.getValue("previous.log") > MAX_FILE_BYTES - 100)
            val attempts = eventsIn(checkNotNull(log.export()).readText()).map { it.substringAfter("attempt=").toInt() }
            assertEquals(((EVENT_COUNT - attempts.size + 1)..EVENT_COUNT).toList(), attempts)
        }

    @Test
    fun FileDiagnosticLog_DirectoriesCantBeWritten_RecordsAndExportsNothingWithoutThrowing() =
        runTest {
            directory.writeText("a file where the folder should go")
            shareDirectory.writeText("a file where the folder should go")
            val log = newLog()

            log.record(DiagnosticEvent.AppStarted)

            assertNull(log.export())
        }

    private fun newLog() = FileDiagnosticLog(directory, shareDirectory, HEADER, CLOCK)

    private fun eventsIn(text: String): List<String> =
        text
            .substringAfter("\n\n")
            .lines()
            .filter(String::isNotEmpty)
            .map { it.substringAfter("Z ") }

    private companion object {
        val HEADER = LogHeader(appVersion = "1.2.3", debuggable = false, manufacturer = "AYN", model = "Thor", androidVersion = "13")
        val CLOCK: Clock = Clock.fixed(Instant.parse("2026-12-25T10:20:30.045Z"), ZoneOffset.ofHours(9))
        const val MAX_FILE_BYTES = 512L * 1024
        const val EVENT_COUNT = 50_000
    }
}
