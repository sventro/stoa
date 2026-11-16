/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.search

import android.util.Log

import timber.log.Timber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.search.ServerMessageSearch
import io.element.android.libraries.matrix.api.search.ServerSearchResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What the result area is showing. Deliberately not a pair of booleans: a failed request used to
 * leave an empty list with `isLoading` false, which the view rendered as "No matches" — the reason
 * a wrong wire format looked like a search that simply found nothing.
 */
sealed interface RoomSearchStatus {
    /** Nothing searched yet: no query, or the query is too short. */
    data object Idle : RoomSearchStatus
    data object Loading : RoomSearchStatus
    data object Results : RoomSearchStatus
    data object Empty : RoomSearchStatus
    data class Error(val message: String?) : RoomSearchStatus
}

@Immutable
data class RoomSearchState(
    val isVisible: Boolean = false,
    val query: String = "",
    /** True when results are limited to this room; false searches every room the user is in. */
    val onlyThisRoom: Boolean = true,
    val results: ImmutableList<ServerSearchResult> = persistentListOf(),
    /** Display names resolved lazily for the senders in [results]; absent means "not resolved yet". */
    val senderNames: Map<UserId, String> = emptyMap(),
    /** Room display names, used to label each result when searching every room. */
    val roomNames: Map<RoomId, String> = emptyMap(),
    val status: RoomSearchStatus = RoomSearchStatus.Idle,
    val endReached: Boolean = false,
    val eventSink: (RoomSearchEvent) -> Unit = {},
) {
    /** Convenience for the paging affordances, which only care whether a request is in flight. */
    val isLoading: Boolean get() = status is RoomSearchStatus.Loading
}

sealed interface RoomSearchEvent {
    data object Show : RoomSearchEvent
    data object Hide : RoomSearchEvent
    data class SetQuery(val query: String) : RoomSearchEvent
    data object ToggleScope : RoomSearchEvent
    data object LoadMore : RoomSearchEvent
    /** Re-runs the current query after a failure. */
    data object Retry : RoomSearchEvent
}

/**
 * Message search against the homeserver rather than the local index.
 *
 * The SDK's index only knows what this device has received, so it cannot answer for history that
 * predates indexing — which is most of a long conversation, and the reason a "backfill" that only
 * reindexes local events finishes instantly and helps nobody. The homeserver holds everything, and
 * its search endpoint filters by room server-side, so restricting to this room is a real filter
 * rather than a trim of session-wide results.
 */
class RoomSearchPresenter(
    private val roomId: RoomId,
    private val serverMessageSearch: ServerMessageSearch,
    /** Resolves a user id to a display name; the server does not return profiles with results. */
    private val resolveDisplayName: suspend (UserId) -> String?,
    /** Resolves a room id to its display name, for labelling results from other rooms. */
    private val resolveRoomName: suspend (RoomId) -> String?,
    /** Quiet period before a keystroke becomes a request; zero in tests so virtual time is enough. */
    private val debounceMillis: Long = 250L,
) {
    @Composable
    fun present(): RoomSearchState {
        var isVisible by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf("") }
        var onlyThisRoom by remember { mutableStateOf(true) }
        var results by remember { mutableStateOf<ImmutableList<ServerSearchResult>>(persistentListOf()) }
        var status by remember { mutableStateOf<RoomSearchStatus>(RoomSearchStatus.Idle) }
        var nextBatch by remember { mutableStateOf<String?>(null) }
        // Every new search bumps the generation. A response that belongs to an older generation is
        // discarded, which is what stops a slow session-wide search from landing after the scope has
        // been narrowed and overwriting the room-scoped results with its own.
        var generation by remember { mutableStateOf(0) }
        val senderNames = remember { mutableStateMapOf<UserId, String>() }
        val roomNames = remember { mutableStateMapOf<RoomId, String>() }
        val scope = rememberCoroutineScope()

        fun runSearch(term: String, from: String?) {
            val requestGeneration = generation
            val scopedRoom = roomId.takeIf { onlyThisRoom }

            status = RoomSearchStatus.Loading
            scope.launch {
                serverMessageSearch.search(
                    term = term,
                    roomId = scopedRoom,
                    nextBatch = from,
                )
                    .onSuccess { page ->
                        if (requestGeneration != generation) return@launch
                        results = (if (from == null) page.results else results + page.results).toImmutableList()

                        nextBatch = page.nextBatch
                        status = if (results.isEmpty()) RoomSearchStatus.Empty else RoomSearchStatus.Results
                        // Names arrive one profile at a time and are cached for the session, so a
                        // repeated sender costs nothing after the first lookup.
                        page.results.map { it.senderId }.distinct().forEach { userId ->
                            if (senderNames[userId] == null) {
                                launch {
                                    resolveDisplayName(userId)?.let { senderNames[userId] = it }
                                }
                            }
                        }
                        // Resolve the room each result came from, so all-rooms results can be labelled.
                        page.results.map { it.roomId }.distinct().forEach { resultRoomId ->
                            if (roomNames[resultRoomId] == null) {
                                launch { resolveRoomName(resultRoomId)?.let { roomNames[resultRoomId] = it } }
                            }
                        }

                    }
                    .onFailure {
                        if (requestGeneration != generation) return@launch
                        // Surfaced, not just logged: a failure used to render as "No matches",
                        // and release builds write no logcat, so nobody could tell them apart.
                        Log.e(LOG_TAG, "search failed scope=${if (scopedRoom != null) "room:$scopedRoom" else "all"}", it)
                        // Keep whatever page is already on screen; the error row sits above it.
                        status = RoomSearchStatus.Error(it.message)
                    }
            }
        }

        // One query per pause rather than one per keystroke.
        LaunchedEffect(query, onlyThisRoom, isVisible) {
            if (!isVisible) return@LaunchedEffect
            // Bumped at the moment of intent, before the debounce: otherwise a response that
            // belongs to the scope or query you just left stays valid for the length of the
            // quiet period and can repopulate the list with it.
            generation += 1
            if (query.length < 2) {
                results = persistentListOf()
                nextBatch = null
                status = RoomSearchStatus.Idle
                return@LaunchedEffect
            }
            // Empty must not double as loading: this is what the screen shows while it waits.
            status = RoomSearchStatus.Loading
            delay(debounceMillis)
            runSearch(query, from = null)
        }

        fun handleEvent(event: RoomSearchEvent) {
            when (event) {
                RoomSearchEvent.Show -> {
                    isVisible = true
                }
                RoomSearchEvent.Retry -> {
                    val term = query
                    if (term.length >= 2) {
                        generation += 1
                        runSearch(term, from = null)
                    }
                }
                RoomSearchEvent.Hide -> {
                    generation += 1
                    isVisible = false
                    query = ""
                    results = persistentListOf()
                    nextBatch = null
                    status = RoomSearchStatus.Idle
                }
                is RoomSearchEvent.SetQuery -> {
                    query = event.query
                }
                RoomSearchEvent.ToggleScope -> {
                    // Invalidate first, then clear: the bump is what actually stops the old scope's
                    // page from landing during the debounce, and it must happen synchronously here.
                    generation += 1
                    onlyThisRoom = !onlyThisRoom
                    results = persistentListOf()
                    nextBatch = null
                    status = RoomSearchStatus.Loading
                }
                RoomSearchEvent.LoadMore -> {
                    val term = query
                    val from = nextBatch
                    if (term.length >= 2 && from != null && status !is RoomSearchStatus.Loading) {
                        runSearch(term, from)
                    }
                }
            }
        }

        return RoomSearchState(
            isVisible = isVisible,
            query = query,
            onlyThisRoom = onlyThisRoom,
            results = results,
            senderNames = senderNames.toMap(),
            roomNames = roomNames.toMap(),
            status = status,
            endReached = nextBatch == null,
            eventSink = ::handleEvent,
        )
    }
}

private const val LOG_TAG = "StoaSearch"
