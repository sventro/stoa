/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.element.android.features.home.api.RoomSummariesProvider
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.core.RoomId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.scan
import timber.log.Timber

class RoomSwitcherPresenter(
    private val roomSummariesProvider: RoomSummariesProvider,
    private val currentRoomIdFlow: Flow<RoomId?>,
) : Presenter<RoomSwitcherState> {
    @Composable
    override fun present(): RoomSwitcherState {
        // Hold the last good cluster across transient backstack states (a rail switch briefly has
        // no active Room element) so the rail never unmounts mid-switch: an empty cluster only
        // replaces the previous one once a settled, non-clustered state is observed.
        val state by remember(roomSummariesProvider, currentRoomIdFlow) {
            combine(roomSummariesProvider.roomSummaries, currentRoomIdFlow) { summaries, currentRoomId ->
                val currentRoom = summaries.firstOrNull { it.roomId == currentRoomId }
                Timber.d(
                    "StoaRail: summaries=${summaries.size} current=${currentRoom?.name} isDm=${currentRoom?.isDm} " +
                        "members=${currentRoom?.joinedMembersCount} heroes=${currentRoom?.heroes?.map { it.id }}"
                )
                RoomSwitcherState(
                    currentRoomId = currentRoomId,
                    rooms = clusterRooms(currentRoom, summaries),
                )
            }
                .scan(RoomSwitcherState(currentRoomId = null, rooms = persistentListOf())) { previous, next ->
                    if (next.rooms.isEmpty() && previous.rooms.isNotEmpty() && next.currentRoomId == null) {
                        // Transient: no current room (mid-switch) — keep the rail as it was.
                        previous
                    } else {
                        next
                    }
                }
        }.collectAsState(initial = RoomSwitcherState(currentRoomId = null, rooms = persistentListOf()))
        return state
    }
}

/**
 * The rail lists the two-member DMs that share the current room's hero set — the owner's "topics
 * with this bot". A room belongs to the cluster when it is a DM, has exactly two joined members,
 * and its heroes match the current room's. Named rooms report no heroes from the SDK (heroes are
 * only spec-guaranteed for unnamed rooms), so when the current room's hero set is empty the rail
 * falls back to clustering every two-member DM — on the owner's homeserver those are all rooms
 * with the same bot. If the current room is not itself a two-member DM there is no cluster to show
 * (the rail collapses to just the "All rooms" escape hatch).
 */
internal fun clusterRooms(
    currentRoom: RoomListRoomSummary?,
    summaries: List<RoomListRoomSummary>,
): ImmutableList<RoomListRoomSummary> {
    val current = currentRoom ?: return persistentListOf()
    if (!current.isDm || current.joinedMembersCount != 2L) return persistentListOf()
    val anchorHeroes = current.heroes.map { it.id }.toSet()
    return summaries
        .filter { room ->
            room.isDm &&
                room.joinedMembersCount == 2L &&
                (anchorHeroes.isEmpty() || room.heroes.map { it.id }.toSet() == anchorHeroes)
        }
        // Favourited (pinned) rooms cluster at the top, each keeping its own recency order;
        // unpinned rooms follow below in recency order. The "+" new-room tile is a separate
        // list item before these, so it stays at position 0. Rooms without a latest event sort last.
        .sortedWith(
            compareByDescending<RoomListRoomSummary> { it.isFavorite }
                .thenByDescending { it.latestEventTimestamp ?: Long.MIN_VALUE }
        )
        .toImmutableList()
}
