package com.example.thorshowdown.showdown

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Where and how the client connects. Defaults point at the public Showdown server. */
public data class ShowdownConfig(
    val socketUrl: String = DEFAULT_SOCKET_URL,
    val loginUrl: String = DEFAULT_LOGIN_URL,
    val userAgent: String = DEFAULT_USER_AGENT,
    /** Longest [ShowdownClient.login] waits overall, including waiting for the challstr. */
    val loginTimeout: Duration = DEFAULT_TIMEOUT,
    /**
     * How often the socket is pinged. A socket that dies silently (Wi-Fi gone) fails once a pong is missed,
     * within about two intervals; short enough to reconnect inside the server's 60 s disconnect window.
     */
    val pingInterval: Duration = DEFAULT_PING_INTERVAL,
) {
    public companion object {
        public const val DEFAULT_SOCKET_URL: String = "wss://sim3.psim.us/showdown/websocket"
        public const val DEFAULT_LOGIN_URL: String = "https://play.pokemonshowdown.com/api/login"
        public const val DEFAULT_USER_AGENT: String = "ThorShowdown"
        public val DEFAULT_TIMEOUT: Duration = 20.seconds
        public val DEFAULT_PING_INTERVAL: Duration = 10.seconds
    }
}
