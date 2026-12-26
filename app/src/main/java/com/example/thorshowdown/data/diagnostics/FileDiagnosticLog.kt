package com.example.thorshowdown.data.diagnostics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Clock
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.logging.Level
import java.util.logging.Logger

/** The app and the device the log comes from; written at the top of an exported log. */
data class LogHeader(
    val appVersion: String,
    val debuggable: Boolean,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
)

/**
 * A [DiagnosticLog] in two files in [directory], so it never grows past 1 MiB: when a line won't fit in
 * `current.log`, that file replaces `previous.log`. Each line is written before [record] returns, in order,
 * so it survives a crash. Exports go to [shareDirectory], with [header] on top. Times are UTC, from [clock].
 */
class FileDiagnosticLog(
    private val directory: File,
    private val shareDirectory: File,
    private val header: LogHeader,
    private val clock: Clock = Clock.systemUTC(),
) : DiagnosticLog {
    private val current = directory.resolve(CURRENT_FILE)
    private val previous = directory.resolve(PREVIOUS_FILE)

    @Synchronized
    override fun record(event: DiagnosticEvent) {
        try {
            append("${now()} ${event.toLine()}\n".toByteArray())
        } catch (e: IOException) {
            logger.log(Level.WARNING, "Couldn't write to the diagnostic log", e)
        }
    }

    override suspend fun export(): File? =
        withContext(Dispatchers.IO) {
            try {
                writeExport()
            } catch (e: IOException) {
                logger.log(Level.WARNING, "Couldn't export the diagnostic log", e)
                null
            }
        }

    private fun append(line: ByteArray) {
        Files.createDirectories(directory.toPath())
        if (current.length() + line.size > MAX_FILE_BYTES) {
            Files.move(current.toPath(), previous.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        FileOutputStream(current, true).use { it.write(line) }
    }

    /** The old copy is deleted, not overwritten, so an app still reading it isn't handed a half-written file. */
    @Synchronized
    private fun writeExport(): File {
        Files.createDirectories(shareDirectory.toPath())
        val export = shareDirectory.resolve(EXPORT_FILE)
        Files.deleteIfExists(export.toPath())
        export.outputStream().use { output ->
            output.write(headerText().toByteArray())
            listOf(previous, current).filter(File::exists).forEach { part -> part.inputStream().use { it.copyTo(output) } }
        }
        return export
    }

    private fun headerText(): String =
        """
        |Thor Showdown log
        |App: ${header.appVersion} (${if (header.debuggable) DEBUG else RELEASE})
        |Device: ${header.manufacturer} ${header.model}
        |Android: ${header.androidVersion}
        |Exported: ${now()}
        |
        |
        """.trimMargin()

    private fun now(): String = TIME_FORMAT.format(clock.instant())

    private companion object {
        val logger: Logger = Logger.getLogger(FileDiagnosticLog::class.java.name)
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)
        const val CURRENT_FILE = "current.log"
        const val PREVIOUS_FILE = "previous.log"
        const val EXPORT_FILE = "thorshowdown-log.txt"
        const val MAX_FILE_BYTES = 512 * 1024
        const val DEBUG = "debug"
        const val RELEASE = "release"
    }
}
