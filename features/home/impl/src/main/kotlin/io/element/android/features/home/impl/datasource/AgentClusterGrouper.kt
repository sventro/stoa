/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import io.element.android.features.home.api.model.LatestEvent
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.features.home.api.model.RoomSummaryDisplayType
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Collapses direct rooms shared with one counterpart into a single home-list entry. Pure and O(n).
 *
 * The collapsed entry replaces the most-recent visible cluster member's slot (the list is
 * activity-sorted, so the first visible member is the most recent). The entry's [RoomListRoomSummary.roomId]
 * (the tap target) and its subtitle are both derived from that SAME member object, so the tap target
 * and the subtitle room can never disagree within one emission (F-2 2a).
 *
 * The subtitle is "<room name>: <snippet>" where the snippet is the member's own latest-event preview.
 * ponytail: valid members are always 2-member DMs, whose preview is formatted sender-free by
 * RoomListRoomSummaryFactory (`dm = isDm || activeMembersCount <= 2`), so the snippet carries no
 * "You:"/"Alice:" prefix to misattribute under the entry's counterpart name (F-1). The room name is
 * kept on the line so a topic's message is never read as if the agent sent it.
 */
internal fun groupAgentClusters(
    summaries: List<RoomListRoomSummary>,
    clusters: List<AgentCluster>,
): GroupedRoomList {
    if (clusters.isEmpty()) {
        val identity = IntArray(summaries.size) { it }
        return GroupedRoomList(
            summaries = summaries.toImmutableList(),
            displayToRawFirst = identity,
            displayToRawLast = identity,
        )
    }

    val clusterByRoomId = HashMap<RoomId, AgentCluster>(clusters.size * 2)
    for (cluster in clusters) {
        for (roomId in cluster.memberRoomIds) clusterByRoomId[roomId] = cluster
    }

    // Visible valid members per cluster, in activity-sorted (ascending raw index) order.
    val memberIndices = HashMap<UserId, MutableList<Int>>()
    summaries.forEachIndexed { index, summary ->
        val cluster = clusterByRoomId[summary.roomId] ?: return@forEachIndexed
        if (isValidMember(summary)) {
            memberIndices.getOrPut(cluster.userId) { mutableListOf() }.add(index)
        }
    }
    // A cluster groups only when >=2 of its members are visible (F-2 2d: kills the ghost-member
    // 1-room cluster).
    val groupingUserIds = memberIndices.filterValues { it.size >= 2 }.keys

    val display = mutableListOf<RoomListRoomSummary>()
    val displayToRawFirst = mutableListOf<Int>()
    val displayToRawLast = mutableListOf<Int>()
    val emitted = HashSet<UserId>()

    summaries.forEachIndexed { index, summary ->
        val cluster = clusterByRoomId[summary.roomId]
        if (cluster != null && cluster.userId in groupingUserIds) {
            val indices = memberIndices.getValue(cluster.userId)
            if (cluster.userId in emitted) {
                // Already collapsed — drop this member.
                return@forEachIndexed
            }
            if (index == indices.first()) {
                val members = indices.map { summaries[it] }
                display += buildGroupEntry(cluster, members)
                displayToRawFirst += indices.first()
                displayToRawLast += indices.last()
                emitted += cluster.userId
            }
            // If index != indices.first() this member is absorbed into the entry emitted earlier;
            // nothing else to emit here.
        } else {
            display += summary
            displayToRawFirst += index
            displayToRawLast += index
        }
    }

    return GroupedRoomList(
        summaries = display.toImmutableList(),
        displayToRawFirst = displayToRawFirst.toIntArray(),
        displayToRawLast = displayToRawLast.toIntArray(),
    )
}

private fun isValidMember(summary: RoomListRoomSummary): Boolean =
    summary.displayType == RoomSummaryDisplayType.ROOM &&
        summary.isDm &&
        summary.joinedMembersCount == 2L

private fun buildGroupEntry(cluster: AgentCluster, members: List<RoomListRoomSummary>): RoomListRoomSummary {
    val latest = members.first() // most-recent visible member
    val identity = cluster.identity
    val name = identity?.displayName?.takeIf { it.isNotBlank() } ?: latest.name
    val avatarData = identity?.let {
        AvatarData(
            id = it.userId.value,
            name = it.displayName ?: it.userId.value,
            url = it.avatarUrl,
            size = AvatarSize.RoomListItem,
        )
    } ?: latest.avatarData

    val snippet = latest.latestEvent.content()?.toString()
    val subtitle = if (snippet.isNullOrBlank()) {
        latest.name ?: latest.roomId.value
    } else {
        "${latest.name ?: latest.roomId.value}: $snippet"
    }

    return latest.copy(
        id = "agent-group:${cluster.userId.value}",
        roomId = latest.roomId,
        name = name,
        displayType = RoomSummaryDisplayType.AGENT_GROUP,
        latestEvent = LatestEvent.Synced(subtitle),
        avatarData = avatarData,
        heroes = persistentListOf(),
        numberOfUnreadMessages = members.sumOf { it.numberOfUnreadMessages },
        numberOfUnreadMentions = members.sumOf { it.numberOfUnreadMentions },
        numberOfUnreadNotifications = members.sumOf { it.numberOfUnreadNotifications },
        isMarkedUnread = members.any { it.isMarkedUnread },
        userDefinedNotificationMode = null,
    )
}
