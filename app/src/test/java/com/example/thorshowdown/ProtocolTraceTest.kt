package com.example.thorshowdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.logging.Level
import java.util.logging.LogRecord

class ProtocolTraceTest {
    @Test
    fun ProtocolTrace_LevelsAboveFine_AreLeftToAndroidsOwnHandler() {
        val written = mutableListOf<String>()
        val handler = TraceHandler(written::add)

        listOf(Level.FINE, Level.INFO, Level.WARNING).forEach { handler.publish(LogRecord(it, it.name)) }

        assertEquals(listOf(Level.FINE.name), written)
    }

    @Test
    fun ProtocolTrace_SeveralLines_AreSplitAtTheLineBreaks() {
        assertEquals(listOf("Received >battle-1", "|turn|1", "", "|upkeep"), logcatPieces("Received >battle-1\n|turn|1\n\n|upkeep"))
    }

    @Test
    fun ProtocolTrace_LongLine_IsSplitWithoutLosingText() {
        val line = (1..2_500).joinToString("") { ('a' + it % 26).toString() }

        val pieces = logcatPieces(line)

        assertEquals(listOf(1_000, 1_000, 500), pieces.map(String::length))
        assertEquals(line, pieces.joinToString(""))
    }

    @Test
    fun ProtocolTrace_EmojiAtTheSplit_StaysInOnePiece() {
        val line = "a".repeat(999) + "\uD83D\uDE00" + "b".repeat(1_500)

        val pieces = logcatPieces(line)

        assertEquals(line, pieces.joinToString(""))
        assertTrue(pieces.all { it.length <= 1_000 })
        assertEquals("a".repeat(999), pieces.first())
    }
}
