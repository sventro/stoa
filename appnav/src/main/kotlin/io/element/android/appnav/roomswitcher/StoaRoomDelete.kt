/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.appnav.roomswitcher

import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.room.RoomMembershipState
import io.element.android.libraries.matrix.api.room.powerlevels.use
import io.element.android.libraries.matrix.api.room.roomMembers

/**
 * Whether the current user can "delete" this room, i.e. kick its other members. Matrix has no
 * server-side room deletion; the hold-menu's Delete action is the owner-intent equivalent — kick
 * the other member(s) (the bot, in cluster rooms), then leave. When the user cannot kick, the
 * action degrades to a plain leave.
 */
suspend fun JoinedRoom.canDeleteStoaRoom(): Boolean =
    roomPermissions().use(default = false) { perms -> perms.canOwnUserKick() }

/**
 * The Delete action's effect: kick every other joined member (if the user can kick), then leave.
 * Returns success when the leave completes; a kick failure is returned immediately (the room is
 * left untouched rather than half-deleted).
 */
suspend fun JoinedRoom.deleteOrLeaveStoaRoom(): Result<Unit> {
    if (canDeleteStoaRoom()) {
        val otherJoinedMembers = membersStateFlow.value.roomMembers()
            .orEmpty()
            .filter { it.membership == RoomMembershipState.JOIN && it.userId != sessionId }
            .map { it.userId }
        for (userId in otherJoinedMembers) {
            val kickResult = kickUser(userId)
            if (kickResult.isFailure) return kickResult
        }
    }
    return leave()
}
