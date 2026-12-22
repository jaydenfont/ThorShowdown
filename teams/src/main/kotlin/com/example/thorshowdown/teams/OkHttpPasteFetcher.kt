package com.example.thorshowdown.teams

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** [PasteFetcher] that GETs `<baseUrl>/<id>/json` from PokePaste with OkHttp. */
public class OkHttpPasteFetcher(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val userAgent: String = DEFAULT_USER_AGENT,
    private val httpClient: OkHttpClient = OkHttpClient(),
) : PasteFetcher {
    override suspend fun fetch(pasteId: String): String = get(pasteRequest(pasteId))

    private fun pasteRequest(pasteId: String): Request =
        Request
            .Builder()
            .url("$baseUrl$PATH_SEPARATOR$pasteId$JSON_PATH")
            .header(HEADER_USER_AGENT, userAgent)
            .get()
            .build()

    /** Sends [request] and returns the body of a successful response. */
    private suspend fun get(request: Request): String =
        suspendCancellableCoroutine { continuation ->
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        continuation.resumeWithException(e)
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        response.use {
                            if (it.isSuccessful) {
                                continuation.resume(it.body.string())
                            } else {
                                continuation.resumeWithException(IOException("$HTTP_ERROR_MESSAGE ${it.code}"))
                            }
                        }
                    }
                },
            )
        }

    public companion object {
        public const val DEFAULT_BASE_URL: String = "https://pokepast.es"
        public const val DEFAULT_USER_AGENT: String = "ThorShowdown"
        private const val PATH_SEPARATOR = "/"
        private const val JSON_PATH = "/json"
        private const val HEADER_USER_AGENT = "User-Agent"
        private const val HTTP_ERROR_MESSAGE = "PokePaste returned HTTP"
    }
}
