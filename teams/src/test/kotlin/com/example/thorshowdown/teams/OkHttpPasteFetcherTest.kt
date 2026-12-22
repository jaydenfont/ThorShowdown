package com.example.thorshowdown.teams

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException

class OkHttpPasteFetcherTest {
    private val pasteServer = MockWebServer()

    @Before
    fun startServer() {
        pasteServer.start()
    }

    @After
    fun stopServer() {
        pasteServer.close()
    }

    @Test
    fun OkHttpPasteFetcher_Paste_GetsItsJsonAndReturnsTheBody() =
        runTest {
            pasteServer.enqueue(MockResponse.Builder().body(PASTE_JSON).build())
            val fetcher = fetcher()

            val body = fetcher.fetch(PASTE_ID)

            val request = pasteServer.takeRequest()
            assertEquals(PASTE_JSON, body)
            assertEquals("GET", request.method)
            assertEquals("/$PASTE_ID/json", request.url.encodedPath)
            assertEquals(USER_AGENT, request.headers["User-Agent"])
        }

    @Test(expected = IOException::class)
    fun OkHttpPasteFetcher_HttpErrorStatus_ThrowsIOException() =
        runTest {
            pasteServer.enqueue(MockResponse.Builder().code(HTTP_NOT_FOUND).build())
            val fetcher = fetcher()

            fetcher.fetch(PASTE_ID)
        }

    private fun fetcher() = OkHttpPasteFetcher(pasteServer.url("/").toString().removeSuffix("/"), USER_AGENT)

    private companion object {
        const val PASTE_ID = "5c46f9ec443664cb"
        const val PASTE_JSON = """{"title":"Rain Team","paste":"Pelipper"}"""
        const val USER_AGENT = "ThorShowdownTest"
        const val HTTP_NOT_FOUND = 404
    }
}
