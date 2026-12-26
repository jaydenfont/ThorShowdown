package com.example.thorshowdown.showdown

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandsRedactionTest {
    @Test
    fun Commands_TrnWithALineBreakInTheAssertion_IsRedactedToTheEnd() {
        val message = Commands.trn("Alice", "first\nsecond\r\nthird")

        assertEquals("|/trn Alice,0,<redacted>", Commands.redactedForLog(message))
    }

    @Test
    fun Commands_InboundChallstr_IsRedactedWithoutTouchingOtherLines() {
        val message = "|updateuser| Guest 1|0|1|{}\n|challstr|4|abc|def\n|formats|,1"

        assertEquals("|updateuser| Guest 1|0|1|{}\n|challstr|<redacted>\n|formats|,1", Commands.redactedInboundForLog(message))
    }

    @Test
    fun Commands_InboundWithoutChallstr_IsUnchanged() {
        val message = ">battle-1\n|move|p1a: Gengar|Shadow Ball|p2a: Pelipper"

        assertEquals(message, Commands.redactedInboundForLog(message))
    }
}
