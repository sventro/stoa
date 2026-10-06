/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.datasource

import androidx.compose.runtime.Immutable
import io.element.android.features.home.api.model.RoomListRoomSummary
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.user.MatrixUser
import kotlinx.collections.immutable.ImmutableList

/**
 * A collapsed group of direct rooms the user shares with a single counterpart (a bot, or a human
 * with 2+ DM rooms). `memberRoomIds` is the m.direct read for that counterpart; the grouper only
 * collapses the members that are currently visible AND satisfy the 2-member DM predicate.
 *
 * @property dmRoomId the DM room the rail anchors the cluster on (kept read-only; the group entry's
 *   tap target is the most-recent visible member, per the owner's ruling, not necessarily this).
 * @property identity the counterpart's resolved profile (display name + avatar); null until resolved.
 */
@Immutable
data class AgentCluster(
    val userId: UserId,
    val dmRoomId: RoomId,
    val memberRoomIds: Set<RoomId>,
    val identity: MatrixUser?,
)

/**
 * The grouped display model plus the index mapping that reconciles the datasource's raw index space
 * with the display list (F-3). `displayToRawFirst[i]`/`displayToRawLast[i]` map display position i
 * to the raw (un-grouped) indices that row absorbs. A passthrough row maps to its own raw index; a
 * group entry maps to [first visible member .. last visible member]. Because cluster members can be
 * interleaved with unrelated rooms, a group entry's raw span may overshoot an interleaved row's raw
 * index — that only over-subscribes / paginates early, never under (safe direction).
 */
@Immutable
data class GroupedRoomList(
    val summaries: ImmutableList<RoomListRoomSummary>,
    val displayToRawFirst: IntArray,
    val displayToRawLast: IntArray,
) {
    /** Translate a display-space [displayRange] to the raw index space the datasource expects. */
    fun rawIndexRange(displayRange: IntRange): IntRange {
        if (displayRange.isEmpty() || summaries.isEmpty()) return IntRange.EMPTY
        // The LazyColumn reports a visible window that can extend past the display list's last index
        // (e.g. 0..10 over a 1-item list). Clamp to the valid display indices first, then map — never
        // bail to EMPTY on an out-of-range tail, or updateVisibleRange would drop the subscription.
        val lastDisplayIndex = summaries.size - 1
        val first = displayRange.first.coerceIn(0, lastDisplayIndex)
        val last = displayRange.last.coerceIn(0, lastDisplayIndex)
        if (first > last) return IntRange.EMPTY
        return displayToRawFirst[first]..displayToRawLast[last]
    }
}
