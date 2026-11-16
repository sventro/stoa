/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.api.search

import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId

/**
 * Message search performed by the homeserver over its stored history.
 *
 * The SDK's local index only covers events the client itself has received, so it cannot answer
 * questions about history that predates indexing. The homeserver holds everything, and
 * `/_matrix/client/v3/search` queries it directly — no index, no backfill, and it works on a fresh
 * login.
 */
interface ServerMessageSearch {
    /**
     * @param roomId when non-null, restrict results to that room; the filter is applied by the
     * homeserver rather than by trimming a session-wide result set.
     * @param nextBatch the token from a previous page, to continue from where that page ended.
     */
    suspend fun search(
        term: String,
        roomId: RoomId? = null,
        nextBatch: String? = null,
        limit: Int = 30,
    ): Result<ServerSearchPage>
}

data class ServerSearchPage(
    val results: List<ServerSearchResult>,
    val nextBatch: String?,
)

data class ServerSearchResult(
    val roomId: RoomId,
    val eventId: EventId,
    val senderId: UserId,
    val body: String,
    val timestamp: Long,
)
