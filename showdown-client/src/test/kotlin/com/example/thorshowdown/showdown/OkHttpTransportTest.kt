package com.example.thorshowdown.showdown

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class OkHttpTransportTest {
    @Test
    fun OkHttpTransport_Created_PingsAtTheConfiguredInterval() {
        val config = ShowdownConfig(pingInterval = 7.seconds)

        val transport = OkHttpTransport(config)

        assertEquals(7.seconds.inWholeMilliseconds, transport.pingIntervalMillis.toLong())
    }

    @Test
    fun ShowdownConfig_Default_PingsOftenEnoughToNoticeADropWithinTheDisconnectWindow() {
        val config = ShowdownConfig()

        assertEquals(10.seconds, config.pingInterval)
    }
}
