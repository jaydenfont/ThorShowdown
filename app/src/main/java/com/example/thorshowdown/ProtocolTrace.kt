package com.example.thorshowdown

import android.util.Log
import com.example.thorshowdown.showdown.DefaultShowdownClient
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

/** Pieces stay within logcat's limit of about 4,000 bytes a line, even when every character takes several. */
private const val MAX_PIECE_LENGTH = 1_000

/**
 * Writes the client's protocol traffic, which it logs at `FINE`, to logcat under [TAG]. Android drops
 * `FINE` lines itself. The traffic includes teams and private messages, so this is for debug builds only.
 */
object ProtocolTrace {
    private const val TAG = "ShowdownProtocol"

    /** Loggers are only weakly held by the system; losing this one would lose its handler and level. */
    private val logger: Logger = Logger.getLogger(DefaultShowdownClient::class.java.name)

    /** Starts tracing; call it once. */
    fun install() {
        logger.level = Level.FINE
        logger.addHandler(TraceHandler { Log.d(TAG, it) })
    }
}

/** Gives [write] the `FINE` records, in pieces, and no others: Android's own handler already prints the levels above it. */
internal class TraceHandler(
    private val write: (String) -> Unit,
) : Handler() {
    init {
        level = Level.FINE
    }

    override fun publish(record: LogRecord) {
        if (record.level != Level.FINE) return
        logcatPieces(record.message.orEmpty()).forEach(write)
    }

    override fun flush() = Unit

    override fun close() = Unit
}

/** [text] split at its line breaks, and longer lines into pieces logcat won't cut, none ending halfway through a character. */
internal fun logcatPieces(text: String): List<String> = text.split('\n').flatMap(::piecesOf)

private fun piecesOf(line: String): List<String> {
    if (line.length <= MAX_PIECE_LENGTH) return listOf(line)
    val pieces = mutableListOf<String>()
    var start = 0
    while (start < line.length) {
        val limit = minOf(start + MAX_PIECE_LENGTH, line.length)
        val splitsCharacter = limit < line.length && line[limit - 1].isHighSurrogate() && line[limit].isLowSurrogate()
        val end = if (splitsCharacter) limit - 1 else limit
        pieces += line.substring(start, end)
        start = end
    }
    return pieces
}
