/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.features.home.api.AgentClusterRefreshSignal
import io.element.android.features.home.api.RoomSummariesProvider
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.room.toMatrixUser
import io.element.android.libraries.matrix.api.user.MatrixUser
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val M_DIRECT_EVENT_TYPE = "m.direct"

/**
 * Session-scope, READ-ONLY index of the user's agent clusters, built from `m.direct` account data.
 *
 * Each `m.direct` key that maps to 2+ room ids becomes one [AgentCluster]. The counterpart identity
 * (display name + avatar) is resolved once per cluster from the direct-room member and cached in the
 * cluster value. m.direct is never written — this feature only reads it (the Stoa invite flow remains
 * the sole writer).
 *
 * Re-fetch triggers (two, non-overlapping):
 *
 * 1. [AgentClusterRefreshSignal] — the Stoa invite flow fires it after successfully writing m.direct,
 *    and the index re-reads. This is the re-keyed trigger for freshly-created Stoa rooms: the summary
 *    list trigger below is circular for them (a fresh room's `isDm` is false precisely because
 *    m.direct has not been read yet).
 *
 * 2. The summary-list trigger (F-2 2b) — the index re-reads m.direct when the visible summary list
 *    contains a 2-member DM whose roomId is not covered by the current snapshot. Observable from the
 *    summary list alone (unlike the spec's "uncovered room id" phrasing, which was a no-op because a
 *    member only exists *within* the snapshot). Deduplicated on the uncovered-id set so a human DM
 *    legitimately absent from m.direct does not cause an infinite re-read loop.
 */
@Inject
@SingleIn(SessionScope::class)
class AgentClusterIndex(
    private val matrixClient: MatrixClient,
    private val roomSummariesProvider: RoomSummariesProvider,
    private val refreshSignal: AgentClusterRefreshSignal,
    @SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
) {
    private val _clusters = MutableStateFlow<ImmutableList<AgentCluster>>(persistentListOf())
    val clusters: StateFlow<ImmutableList<AgentCluster>> = _clusters

    private var coveredRoomIds: Set<RoomId> = emptySet()
    private var lastUncoveredRoomIds: Set<RoomId> = emptySet()

    init {
        sessionCoroutineScope.launch {
            refresh()
            roomSummariesProvider.roomSummaries.collect { summaries ->
                maybeRefresh(summaries)
            }
        }
        sessionCoroutineScope.launch {
            refreshSignal.refreshes.collect {
                refresh()
            }
        }
    }

    internal suspend fun refresh() {
        val built = buildClusters()
        _clusters.value = built.toImmutableList()
        coveredRoomIds = built.flatMap { it.memberRoomIds }.toSet()
    }

    private suspend fun buildClusters(): List<AgentCluster> {
        val raw = matrixClient.getAccountData(M_DIRECT_EVENT_TYPE).getOrNull() ?: return emptyList()
        val root = runCatching { Json.parseToJsonElement(raw) }.getOrNull() as? JsonObject ?: return emptyList()
        return root.entries.mapNotNull { (userId, value) ->
            val roomIds = (value as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                ?.map(::RoomId)
                .orEmpty()
            if (roomIds.size < 2) return@mapNotNull null
            AgentCluster(
                userId = UserId(userId),
                dmRoomId = roomIds.first(),
                memberRoomIds = roomIds.toSet(),
                identity = resolveIdentity(roomIds),
            )
        }
    }

    /**
     * Resolve the counterpart profile from the first member room that yields a direct member.
     * Every cluster member is a 2-member DM with the same counterpart, so any of them answers; the
     * loop only exists because a cold-start `membersNoSync` cache may be empty for the first room
     * tried (F-2 2a). Returns null when no member is resolvable yet — the grouper falls back to the
     * room's own name/avatar.
     */
    private suspend fun resolveIdentity(roomIds: List<RoomId>): MatrixUser? {
        for (roomId in roomIds) {
            val member = matrixClient.getRoom(roomId)?.use { it.getDirectRoomMember() }
            if (member != null) return member.toMatrixUser()
        }
        return null
    }

    internal suspend fun maybeRefresh(summaries: List<RoomListRoomSummary>) {
        val uncovered = summaries
            .filter { it.displayType == RoomSummaryDisplayType.ROOM && it.isDm && it.joinedMembersCount == 2L }
            .map { it.roomId }
            .filter { it !in coveredRoomIds }
            .toSet()
        if (uncovered.isNotEmpty() && uncovered != lastUncoveredRoomIds) {
            lastUncoveredRoomIds = uncovered
            refresh()
        }
    }
}
