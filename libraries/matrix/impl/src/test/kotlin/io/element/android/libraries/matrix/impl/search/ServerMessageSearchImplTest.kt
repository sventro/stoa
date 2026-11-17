/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.impl.search

import com.google.common.truth.Truth.assertThat
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.tests.testutils.robolectric.RobolectricTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Test

/**
 * The outgoing `/_matrix/client/v3/search` body, captured on the wire.
 *
 * A real bug shipped here: the room filter was written as a Kotlin list, which `JSONObject.put`
 * serialises through `toString()` — the body carried `"rooms": "[\"!id:server\"]"` (a string), the
 * homeserver answered HTTP 400 `M_BAD_JSON … expected a sequence`, and in the UI that failure was
 * indistinguishable from "no matches". Every assertion below is therefore on the *parsed type* of
 * the captured body, never on its text: a string that happens to contain the right characters would
 * pass a text assertion and still be rejected by the homeserver.
 *
 * Robolectric is required, not incidental: the production code builds its body with `org.json`, which
 * on a plain unit-test classpath is the mockable android.jar stub whose methods return null, so the
 * request is never built at all. Under Robolectric the real implementation is used and the captured
 * body is the bytes the homeserver would actually receive.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerMessageSearchImplTest : RobolectricTest() {
    private val captured = mutableListOf<CapturedRequest>()

    private fun search(
        client: OkHttpClient = capturingClient(captured),
        token: () -> String = { ACCESS_TOKEN },
    ) = ServerMessageSearchImpl(
        homeserverUrl = HOMESERVER,
        accessTokenProvider = token,
        dispatcher = UnconfinedTestDispatcher(),
        httpClient = client,
    )

    @Test
    fun `a room scoped search sends the room filter as a JSON array`() = runTest {
        search().search(term = "latex", roomId = RoomId(ROOM_ID)).getOrThrow()

        assertThat(captured).hasSize(1)
        val roomEvents = captured.single().roomEvents()
        val rooms = roomEvents.roomsFilter()
        assertThat(rooms).hasSize(1)
        assertThat(rooms.single()).isInstanceOf(JsonPrimitive::class.java)
        assertThat((rooms.single() as JsonPrimitive).content).isEqualTo(ROOM_ID)
    }

    @Test
    fun `a search with no room omits the filter entirely`() = runTest {
        search().search(term = "latex", roomId = null).getOrThrow()

        assertThat(captured).hasSize(1)
        val roomEvents = captured.single().roomEvents()
        assertThat(roomEvents.containsKey("filter")).isFalse()
        assertThat(captured.single().body).doesNotContain("\"filter\"")
    }

    @Test
    fun `the request targets the search endpoint and carries the session token`() = runTest {
        search().search(term = "latex", roomId = RoomId(ROOM_ID)).getOrThrow()

        val request = captured.single()
        assertThat(request.url).isEqualTo("$HOMESERVER/_matrix/client/v3/search")
        assertThat(request.authorization).isEqualTo("Bearer $ACCESS_TOKEN")
        assertThat(request.method).isEqualTo("POST")
    }

    @Test
    fun `the search term travels in the room_events category`() = runTest {
        search().search(term = "design review notes", roomId = null).getOrThrow()

        val roomEvents = captured.single().roomEvents()
        assertThat(roomEvents["search_term"]!!.jsonPrimitive.content).isEqualTo("design review notes")
        assertThat(roomEvents["order_by"]!!.jsonPrimitive.content).isEqualTo("recent")
    }

    @Test
    fun `a successful response is parsed into results`() = runTest {
        // The bug's consequence: a rejected request and an empty result set looked identical.
        // This pins that a well-formed response actually yields hits, so an empty list means empty.
        val result = search(client = capturingClient(captured, ONE_RESULT)).search(term = "latex").getOrThrow()

        assertThat(result.results).hasSize(1)
        assertThat(result.results.single().eventId.value).isEqualTo("\$event1")
        assertThat(result.results.single().roomId.value).isEqualTo(ROOM_ID)
        assertThat(result.results.single().body).isEqualTo("the latex notes")
    }

    @Test
    fun `an HTTP error surfaces as a failure rather than an empty page`() = runTest {
        val result = search(client = errorClient(captured, code = 400, body = """{"errcode":"M_BAD_JSON"}"""))
            .search(term = "latex", roomId = RoomId(ROOM_ID))

        assertThat(result.isFailure).isTrue()
        // The message has to name the wire failure: runCatching also swallows a broken request, and
        // "it failed somehow" is what let a 400 look like an empty result set in the first place.
        assertThat(result.exceptionOrNull()?.message).contains("HTTP 400")
    }

    @Test
    fun `the rooms guard rejects the string encoded payload the homeserver refused`() {
        // Proves the guard is not vacuous: the exact shape that shipped must fail it.
        val buggy = Json.parseToJsonElement(
            """{"search_term":"latex","filter":{"rooms":"[\"!a:b\"]"}}"""
        ).jsonObject

        val failure = runCatching { buggy.roomsFilter() }.exceptionOrNull()

        assertThat(failure).isInstanceOf(AssertionError::class.java)
    }
    @Test
    fun `the token is read per request, so a refreshed session is picked up`() = runTest {
        // A token captured at construction would keep sending the old bearer after a refresh and
        // 401 every search until the client was rebuilt.
        var token = "old-token"
        val search = search(token = { token })

        search.search(term = "latex", roomId = null, nextBatch = null, limit = 30)
        token = "new-token"
        search.search(term = "latex", roomId = null, nextBatch = null, limit = 30)

        assertThat(captured.map { it.authorization }).isEqualTo(listOf("Bearer old-token", "Bearer new-token"))
    }

    @Test
    fun `the requested limit is sent, and paging passes the batch token`() = runTest {
        val search = search()

        search.search(term = "latex", roomId = null, nextBatch = "page-2", limit = 7)

        val body = org.json.JSONObject(captured.single().body)
        val roomEvents = body.getJSONObject("search_categories").getJSONObject("room_events")
        assertThat(roomEvents.optInt("limit")).isEqualTo(7)
        assertThat(body.optString("next_batch")).isEqualTo("page-2")
    }

private fun capturingClient(
    captured: MutableList<CapturedRequest>,
    responseJson: String = EMPTY_RESULTS,
) = OkHttpClient.Builder().addInterceptor { chain ->
    captured += chain.request().capture()
    Response.Builder()
        .request(chain.request())
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body(responseJson.toResponseBody("application/json".toMediaType()))
        .build()
}.build()

private fun errorClient(
    captured: MutableList<CapturedRequest>,
    code: Int,
    body: String,
) = OkHttpClient.Builder().addInterceptor { chain ->
    captured += chain.request().capture()
    Response.Builder()
        .request(chain.request())
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("Bad Request")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()
}.build()

private fun okhttp3.Request.capture(): CapturedRequest {
    val requestBody = body
    val text = if (requestBody == null) {
        ""
    } else {
        val buffer = Buffer()
        requestBody.writeTo(buffer)
        buffer.readUtf8()
    }
    return CapturedRequest(
        url = url.toString(),
        method = method,
        authorization = header("Authorization"),
        body = text,
    )
}


    /**
     * Backing out of the search overlay cancels the coroutine; the in-flight request must die with it.
     *
     * The harness is a bare [ServerSocket] that accepts the connection, reads the request and then
     * never answers. A blocking `execute()` sits there until OkHttp's read timeout no matter how
     * early the job is cancelled, so `join()` would take the full timeout; a call that is genuinely
     * cancelled has its socket closed and returns at once. That elapsed time is the only observable
     * difference between the two, which is why the assertion is on it.
     */
    @Test
    fun `cancelling the search cancels the in-flight request`() = runBlocking {
        val server = ServerSocket(0)
        val accepted = CompletableDeferred<Unit>()
        val serverThread = thread(isDaemon = true) {
            runCatching {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    var line = reader.readLine()
                    while (!line.isNullOrEmpty()) {
                        line = reader.readLine()
                    }
                    accepted.complete(Unit)
                    // Deliberately never answer: the client must give up by being cancelled.
                    Thread.sleep(30_000)
                }
            }
        }
        try {
            val impl = ServerMessageSearchImpl(
                homeserverUrl = "http://127.0.0.1:${server.localPort}",
                accessTokenProvider = { ACCESS_TOKEN },
                dispatcher = Dispatchers.IO,
                httpClient = OkHttpClient(),
            )
            val job = launch(Dispatchers.IO) {
                impl.search(term = "wobblecraft", roomId = null, nextBatch = null, limit = 10)
            }
            // Wait for the request to reach the socket, so the cancel lands mid-flight.
            withTimeout(5_000) { accepted.await() }

            val startedAt = System.nanoTime()
            job.cancel()
            withTimeout(5_000) { job.join() }
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000

            // A 30s server read plus OkHttp's own timeout would blow past this if cancel were ignored.
            assertThat(elapsedMs).isLessThan(4_000L)
        } finally {
            server.close()
            serverThread.interrupt()
        }
    }
}

private const val HOMESERVER = "https://matrix.example.org"
private const val ACCESS_TOKEN = "syt_an_access_token"
private const val ROOM_ID = "!a:b"

private const val EMPTY_RESULTS = """{"search_categories":{"room_events":{"results":[],"highlights":[]}}}"""

private const val ONE_RESULT = """
{
  "search_categories": {
    "room_events": {
      "results": [
        {
          "rank": 0.5,
          "result": {
            "event_id": "${'$'}event1",
            "room_id": "!a:b",
            "sender": "@alice:b",
            "origin_server_ts": 1700000000000,
            "content": { "body": "the latex notes" }
          }
        }
      ],
      "count": 1,
      "highlights": []
    }
  }
}
"""

private class CapturedRequest(
    val url: String,
    val method: String,
    val authorization: String?,
    val body: String,
) {
    /** The `search_categories.room_events` object of the parsed body. */
    fun roomEvents(): JsonObject = Json.parseToJsonElement(body)
        .jsonObject["search_categories"]!!
        .jsonObject["room_events"]!!
        .jsonObject
}

/**
 * `filter.rooms` must be a JSON array. Asserting the parsed type — not the characters — is the
 * point: `"rooms": "[\"!a:b\"]"` contains the right text and is still rejected with
 * `M_BAD_JSON … expected a sequence`.
 */
private fun JsonObject.roomsFilter(): JsonArray {
    val filter = this["filter"]
    assertThat(filter).isNotNull()
    val rooms = filter!!.jsonObject["rooms"]
    assertThat(rooms).isNotNull()
    assertThat(rooms).isInstanceOf(JsonArray::class.java)
    return rooms as JsonArray

}
