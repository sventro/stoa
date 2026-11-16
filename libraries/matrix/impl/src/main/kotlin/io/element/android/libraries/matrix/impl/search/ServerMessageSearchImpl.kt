/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.impl.search

import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.search.ServerMessageSearch
import io.element.android.libraries.matrix.api.search.ServerSearchPage
import io.element.android.libraries.matrix.api.search.ServerSearchResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * `/_matrix/client/v3/search` over OkHttp.
 *
 * Deliberately hand-rolled rather than routed through the Rust SDK: the bindings expose the local
 * index only, and the session token is reachable from [org.matrix.rustcomponents.sdk.Session], so
 * one authenticated POST is all this needs.
 */
class ServerMessageSearchImpl(
    private val homeserverUrl: String,
    /**
     * Read per request, not captured once: a session that refreshes its token would otherwise leave
     * this instance holding a stale bearer that 401s every search until the client is rebuilt.
     */
    private val accessTokenProvider: () -> String,
    private val dispatcher: CoroutineDispatcher,
    /** The app's client, so proxy, user agent and the shared pool apply here too. */
    private val httpClient: OkHttpClient,
) : ServerMessageSearch {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun search(
        term: String,
        roomId: RoomId?,
        nextBatch: String?,
        limit: Int,
    ): Result<ServerSearchPage> = withContext(dispatcher) {
        runCatching {
            val roomEvents = JSONObject().apply {
                put("search_term", term)
                put("order_by", "recent")
                // Honoured by the homeserver where it supports paging; previously declared on the
                // interface and never sent, so page size was whatever the server felt like.
                put("limit", limit)
                if (roomId != null) {
                    // Must be a JSONArray: passing a Kotlin/Java list here serialises as its
                    // toString() (i.e. the string "[!room:server]"), which the homeserver rejects
                    // with M_BAD_JSON "expected a sequence".
                    put("filter", JSONObject().put("rooms", JSONArray().put(roomId.value)))
                }
                put("event_context", JSONObject().apply {
                    put("before_limit", 0)
                    put("after_limit", 0)
                })
            }
            val payload = JSONObject().apply {
                put("search_categories", JSONObject().put("room_events", roomEvents))
                if (nextBatch != null) {
                    put("next_batch", nextBatch)
                }
            }

            val request = Request.Builder()
                .url("${homeserverUrl.trimEnd('/')}/_matrix/client/v3/search")
                .header("Authorization", "Bearer ${accessTokenProvider()}")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Search failed: HTTP ${response.code} ${body.take(200)}")
                }
                parse(body)
            }
        }.onFailure { Timber.tag("StoaSearch").e(it, "Server search failed") }
    }

    private fun parse(body: String): ServerSearchPage {
        val root = JSONObject(body)
        val roomEvents = root.getJSONObject("search_categories").getJSONObject("room_events")
        val resultsArray = roomEvents.optJSONArray("results")
        val results = buildList {
            for (i in 0 until (resultsArray?.length() ?: 0)) {
                val result = resultsArray!!.optJSONObject(i)?.optJSONObject("result") ?: continue
                val eventId = result.optString("event_id").takeIf { it.isNotEmpty() } ?: continue
                val roomIdValue = result.optString("room_id").takeIf { it.isNotEmpty() } ?: continue
                val bodyValue = result.optJSONObject("content")?.optString("body").orEmpty()
                add(
                    ServerSearchResult(
                        roomId = RoomId(roomIdValue),
                        eventId = EventId(eventId),
                        senderId = UserId(result.optString("sender")),
                        body = bodyValue,
                        timestamp = result.optLong("origin_server_ts"),
                    )
                )
            }
        }
        return ServerSearchPage(
            results = results,
            nextBatch = roomEvents.optString("next_batch").takeIf { it.isNotEmpty() },
        )
    }
}
