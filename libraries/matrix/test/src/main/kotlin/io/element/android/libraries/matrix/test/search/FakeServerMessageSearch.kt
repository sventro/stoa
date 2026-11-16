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

/**
 * Fake for the homeserver-backed search: returns whatever [results] the caller supplies, or a
 * failure when [shouldFail] is set, and records the last query it was asked for.
 */
class FakeServerMessageSearch(
    private val results: List<ServerSearchResult> = emptyList(),
    private val shouldFail: Boolean = false,
) : ServerMessageSearch {
    var lastTerm: String? = null
        private set
    var lastRoomId: RoomId? = null
        private set
    var lastNextBatch: String? = null
        private set
    var callCount: Int = 0
        private set

    override suspend fun search(
        term: String,
        roomId: RoomId?,
        nextBatch: String?,
        limit: Int,
    ): Result<ServerSearchPage> {
        callCount += 1
        lastTerm = term
        lastRoomId = roomId
        lastNextBatch = nextBatch
        return if (shouldFail) {
            Result.failure(IllegalStateException(A_FAILURE_REASON))
        } else {
            Result.success(
                ServerSearchPage(
                    results = if (nextBatch == null) results else emptyList(),
                    nextBatch = null,
                )
            )
        }
    }
}
