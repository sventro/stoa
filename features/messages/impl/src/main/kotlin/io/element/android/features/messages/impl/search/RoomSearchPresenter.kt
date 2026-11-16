/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.search

import timber.log.Timber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.search.ServerMessageSearch
import io.element.android.libraries.matrix.api.search.ServerSearchResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
data class RoomSearchState(
    val isVisible: Boolean = false,
    val query: String = "",
    /** True when results are limited to this room; false searches every room the user is in. */
    val onlyThisRoom: Boolean = true,
    val results: ImmutableList<ServerSearchResult> = persistentListOf(),
    val isLoading: Boolean = false,
    val endReached: Boolean = false,
    val eventSink: (RoomSearchEvent) -> Unit = {},
)

sealed interface RoomSearchEvent {
    data object Show : RoomSearchEvent
    data object Hide : RoomSearchEvent
    data class SetQuery(val query: String) : RoomSearchEvent
    data object ToggleScope : RoomSearchEvent
    data object LoadMore : RoomSearchEvent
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
) {
    @Composable
    fun present(): RoomSearchState {
        var isVisible by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf("") }
        var onlyThisRoom by remember { mutableStateOf(true) }
        var results by remember { mutableStateOf<ImmutableList<ServerSearchResult>>(persistentListOf()) }
        var isLoading by remember { mutableStateOf(false) }
        var nextBatch by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()

        fun runSearch(term: String, from: String?) {
            scope.launch {
                isLoading = true
                serverMessageSearch.search(
                    term = term,
                    roomId = roomId.takeIf { onlyThisRoom },
                    nextBatch = from,
                )
                    .onSuccess { page ->
                        results = (if (from == null) page.results else results + page.results).toImmutableList()
                        nextBatch = page.nextBatch
                        Timber.tag("StoaSearch").i("server search '$term' -> ${page.results.size} more=${page.nextBatch != null}")
                    }
                    .onFailure { Timber.tag("StoaSearch").e(it, "server search failed") }
                isLoading = false
            }
        }

        // One query per pause rather than one per keystroke.
        LaunchedEffect(query, onlyThisRoom, isVisible) {
            if (!isVisible) return@LaunchedEffect
            if (query.length < 2) {
                results = persistentListOf()
                nextBatch = null
                return@LaunchedEffect
            }
            delay(250)
            runSearch(query, from = null)
        }

        fun handleEvent(event: RoomSearchEvent) {
            when (event) {
                RoomSearchEvent.Show -> {
                    isVisible = true
                }
                RoomSearchEvent.Hide -> {
                    isVisible = false
                    query = ""
                    results = persistentListOf()
                    nextBatch = null
                }
                is RoomSearchEvent.SetQuery -> {
                    query = event.query
                }
                RoomSearchEvent.ToggleScope -> {
                    onlyThisRoom = !onlyThisRoom
                }
                RoomSearchEvent.LoadMore -> {
                    val term = query
                    val from = nextBatch
                    if (term.length >= 2 && from != null && !isLoading) {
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
            isLoading = isLoading,
            endReached = nextBatch == null,
            eventSink = ::handleEvent,
        )
    }
}
