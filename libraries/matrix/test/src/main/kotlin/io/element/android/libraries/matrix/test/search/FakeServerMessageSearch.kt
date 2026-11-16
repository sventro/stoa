/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.test.search

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.search.ServerMessageSearch
import io.element.android.libraries.matrix.api.search.ServerSearchPage
import io.element.android.libraries.matrix.api.search.ServerSearchResult
import io.element.android.libraries.matrix.test.A_FAILURE_REASON
import kotlinx.coroutines.CompletableDeferred

/**
 * Fake for the homeserver-backed search: returns whatever [results] the caller supplies, or a
 * failure when [shouldFail] is set, and records each query it was asked for.
 *
 * Two knobs exist because replacement and ordering cannot be observed otherwise: [resultsPerCall]
 * lets one page differ from the next, and [gated] holds each call open so a test can decide which
 * response lands last.
 */
class FakeServerMessageSearch(
    private val results: List<ServerSearchResult> = emptyList(),
    private val shouldFail: Boolean = false,
    /** Results for call *n*, 0-based. Falls back to [results] when the index is absent. */
    private val resultsPerCall: List<List<ServerSearchResult>> = emptyList(),
    /** When true, each call parks until the test completes the matching [gates] entry. */
    private val gated: Boolean = false,
) : ServerMessageSearch {
    var lastTerm: String? = null
        private set
    var lastRoomId: RoomId? = null
        private set
    var lastNextBatch: String? = null
        private set
    var callCount: Int = 0
        private set

    /** The room scope of every call, in arrival order: null means that call searched every room. */
    val roomIds: MutableList<RoomId?> = mutableListOf()

    /** One gate per call, in arrival order. Complete entry *n* to release call *n*. */
    val gates: MutableList<CompletableDeferred<Unit>> = mutableListOf()

    override suspend fun search(
        term: String,
        roomId: RoomId?,
        nextBatch: String?,
        limit: Int,
    ): Result<ServerSearchPage> {
        val callIndex = callCount
        callCount += 1
        lastTerm = term
        lastRoomId = roomId
        lastNextBatch = nextBatch
        roomIds += roomId
        if (gated) {
            val gate = CompletableDeferred<Unit>()
            // Registered before the suspension point, so a test that has advanced past this call
            // can always find its gate.
            gates += gate
            gate.await()
        }
        return if (shouldFail) {
            Result.failure(IllegalStateException(A_FAILURE_REASON))
        } else {
            Result.success(
                ServerSearchPage(
                    results = when {
                        callIndex < resultsPerCall.size -> resultsPerCall[callIndex]
                        nextBatch == null -> results
                        else -> emptyList()
                    },
                    nextBatch = null,
                )
            )
        }
    }
}
